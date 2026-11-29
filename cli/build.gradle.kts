import build.tasks.FatJar
import java.io.File
import java.security.MessageDigest
import java.util.Properties

description = "Robocode API bridge command line: wraps Classic Robocode robot jars as Robocode Tank Royale bots"

val cliTitle = "Robocode API bridge"

base {
    archivesName = "robocode-api-bridge" // renames _all_ archive names
}

plugins {
    java
    `maven-publish`
}

val cliMainClass = "dev.robocode.tankroyale.bridge.cli.Main"
val resourcePackage = "dev/robocode/tankroyale/bridge/cli"
val fatJarName = "${base.archivesName.get()}-${project.version}.jar"

val tankRoyaleBotApiVersion = rootProject.extra["tankRoyaleBotApiVersion"] as String
val botApiOverridden = rootProject.extra["tankRoyaleBotApiOverridden"] as Boolean

// The libraries the command installs into every generated bot root. They travel inside the command's jar as
// unmodified jar resources, so none of their classes are on the command's own classpath.
val embeddedRuntime by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    implementation(libs.bcel)

    embeddedRuntime(project(":runtime"))
    embeddedRuntime(libs.tank.royale.bot.api) {
        version {
            require(tankRoyaleBotApiVersion)
        }
    }

    testImplementation(platform(testLibs.junit.bom))
    testImplementation(testLibs.bundles.junit)
}

val compatibility = Properties().apply { file("compatibility.properties").inputStream().use { load(it) } }

val gitRevision = providers.exec {
    commandLine("git", "rev-parse", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().ifEmpty { "unrecorded" } }

val gitDirty = providers.exec {
    commandLine("git", "status", "--porcelain", "--untracked-files=normal")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.isNotBlank() }

fun sha256(file: File): String =
    MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

tasks {
    // The Tank Royale Bot API's bundled dependencies are listed in THIRD-PARTY.md by hand. Refuse a release whose
    // Bot API no longer matches that inventory, so the notices cannot silently go stale.
    val checkNoticeInventory by registering {
        group = "verification"
        description = "Checks that the third-party notice inventory matches the embedded Bot API version"
        val inventoried = compatibility.getProperty("notices.botApiVersion")
        val overridden = botApiOverridden
        val actual = tankRoyaleBotApiVersion
        doLast {
            if (!overridden && inventoried != actual) {
                throw GradleException("Refresh META-INF/THIRD-PARTY.md and notices.botApiVersion for Bot API $actual")
            }
        }
    }

    // Writes the embedded libraries and the bridge's release metadata as resources of the command's jar.
    val generateBridgeResources by registering {
        dependsOn(checkNoticeInventory)
        val outputDir = layout.buildDirectory.dir("generated/bridge-resources")
        inputs.files(embeddedRuntime)
        inputs.file("compatibility.properties")
        inputs.property("version", project.version.toString())
        inputs.property("revision", gitRevision)
        inputs.property("dirty", gitDirty)
        inputs.property("botApiVersion", tankRoyaleBotApiVersion)
        inputs.property("botApiOverridden", botApiOverridden)
        outputs.dir(outputDir)
        doLast {
            val root = outputDir.get().asFile.resolve(resourcePackage)
            root.deleteRecursively()
            val runtimeDir = root.resolve("runtime").apply { mkdirs() }
            val metadata = sortedMapOf<String, String>()
            compatibility.stringPropertyNames().forEach { metadata[it] = compatibility.getProperty(it) }
            metadata["version"] = project.version.toString()
            metadata["revision"] = gitRevision.get()
            metadata["revision.dirty"] = gitDirty.get().toString()
            metadata["botApi.version"] = tankRoyaleBotApiVersion
            metadata["botApi.overridden"] = botApiOverridden.toString()
            val jars = embeddedRuntime.files.sortedBy { it.name }
            check(jars.size == 2) { "Expected the runtime and Bot API jars, found ${jars.map { it.name }}" }
            metadata["runtime.count"] = jars.size.toString()
            jars.forEachIndexed { index, jar ->
                jar.copyTo(runtimeDir.resolve(jar.name), overwrite = true)
                metadata["runtime.$index"] = jar.name
                metadata["sha256.${jar.name}"] = sha256(jar)
            }
            root.resolve("bridge.properties").writeText(
                metadata.entries.joinToString("\n", postfix = "\n") { (key, value) -> "$key=$value" },
                Charsets.ISO_8859_1
            )
        }
    }

    processResources {
        dependsOn(generateBridgeResources)
        from(generateBridgeResources)
    }

    // Collects each bundled library's own LICENSE and NOTICE files under META-INF/licenses/<library>/, because the
    // combined jar can hold only one file per name at the top of META-INF.
    val collectDependencyNotices by registering(Sync::class) {
        val runtimeJars = configurations.runtimeClasspath
        inputs.files(runtimeJars)
        into(layout.buildDirectory.dir("generated/dependency-notices"))
        runtimeJars.get().filter { it.name.endsWith(".jar") }.forEach { jar ->
            from(zipTree(jar)) {
                include("META-INF/LICENSE*", "META-INF/NOTICE*")
                eachFile { path = "META-INF/licenses/${jar.name}/${file.name}" }
                includeEmptyDirs = false
            }
        }
    }

    jar {
        archiveClassifier.set("plain") // the fat jar below is the command's main artifact
    }

    val fatJar by registering(FatJar::class) {
        dependsOn(classes, collectDependencyNotices)
        title.set(cliTitle)
        mainClass.set(cliMainClass)
        archiveFileName.set(fatJarName)
        from(collectDependencyNotices)
        // Our own LICENSE files take META-INF/LICENSE*; the bundled libraries' copies live under META-INF/licenses/.
        exclude("META-INF/LICENSE.txt", "META-INF/NOTICE.txt", "META-INF/maven/**", "module-info.class")
        manifest {
            attributes["Implementation-Version"] = project.version
            attributes["Package"] = project.group
        }
    }

    assemble {
        dependsOn(fatJar)
    }

    val smokeTest by registering(Exec::class) {
        dependsOn(fatJar)
        group = "verification"
        description = "Smoke test the distributable JAR with --version"
        val jarFile = fatJar.flatMap { it.archiveFile }
        commandLine("java", "-jar", jarFile.get().asFile.absolutePath, "--version")
    }

    test {
        dependsOn(fatJar, ":runtime:jar", "publishAllPublicationsToBuildRepository",
            ":runtime:publishAllPublicationsToBuildRepository")
        testLogging { events("failed", "skipped") }
        // The command under test runs on this JDK, which defaults to the bridge's minimum, while JUnit itself runs on 17.
        val productJava = project.extensions.getByType<JavaToolchainService>().launcherFor {
            languageVersion.set(JavaLanguageVersion.of(providers.gradleProperty("cliTestJavaVersion").orElse("11").get().toInt()))
        }
        systemProperty("cli.java.home", productJava.get().metadata.installationPath.asFile.absolutePath)
        systemProperty("cli.root", rootProject.projectDir.absolutePath)
        systemProperty("cli.jar", fatJar.get().archiveFile.get().asFile.absolutePath)
        systemProperty("cli.version", project.version.toString())
        systemProperty("cli.mavenRepo", rootProject.layout.buildDirectory.dir("maven-repo").get().asFile.absolutePath)
        systemProperty("cli.runtimeJar", project(":runtime").tasks.named<Jar>("jar").get().archiveFile.get().asFile.absolutePath)
        systemProperty("cli.botApiJar", embeddedRuntime.files.first { it.name.startsWith("robocode-tankroyale-bot-api-") }.absolutePath)
    }

    publishing {
        publications {
            named<MavenPublication>("maven") {
                artifact(fatJar)
                artifact(project.tasks.named("javadocJar"))
                artifact(project.tasks.named("sourcesJar"))
                pom.name.set(cliTitle)
            }
        }
    }
}
