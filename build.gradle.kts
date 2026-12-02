import build.release.createRelease
import build.release.generateReleaseNotes
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.publish.maven.tasks.PublishToMavenLocal
import org.gradle.api.publish.maven.tasks.PublishToMavenRepository

description = "Robocode API bridge: runs Classic Robocode robots on Robocode Tank Royale"

group = "dev.robocode.tankroyale"
version = file("VERSION").readText().trim()

allprojects {
    group = rootProject.group
    version = rootProject.version
}

val ossrhUsername = findProperty("ossrhUsername") as String?
val ossrhPassword = findProperty("ossrhPassword") as String?

// The Tank Royale Bot API the runtime is built against and the command line installs. Conformance runs may select a
// locally built Bot API matched to their runner (PDR-002) with -PtankRoyaleBotApiVersion; release builds may not.
val botApiOverride = providers.gradleProperty("tankRoyaleBotApiVersion")
val tankRoyaleBotApiVersion: String = botApiOverride.orElse(libs.versions.tank.royale.bot.api).get()
extra["tankRoyaleBotApiVersion"] = tankRoyaleBotApiVersion
extra["tankRoyaleBotApiOverridden"] = botApiOverride.isPresent

// The source revision every release jar records, and whether the checkout had uncommitted changes when it was built.
val gitRevision = providers.exec {
    commandLine("git", "rev-parse", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().ifEmpty { "unrecorded" } }
val gitDirty = providers.exec {
    commandLine("git", "status", "--porcelain", "--untracked-files=normal")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.isNotBlank() }
extra["gitRevision"] = gitRevision
extra["gitDirty"] = gitDirty

// Validate JDK version for building
val javaVersion = JavaVersion.current()
val minJdkVersion = JavaVersion.VERSION_17
val maxJdkVersion = JavaVersion.VERSION_21

if (javaVersion < minJdkVersion) {
    throw GradleException(
        """
        ================================================================================
        ERROR: JDK ${javaVersion} is too old for building the Robocode API bridge.

        Required: JDK 17-21
        Current:  JDK ${javaVersion.majorVersion}

        Please install JDK 17 or 21:
        - Eclipse Temurin JDK 17: https://adoptium.net/temurin/releases/?version=17
        - Eclipse Temurin JDK 21: https://adoptium.net/temurin/releases/?version=21

        Note: End users only need a JDK 11+ to run the bridge, but developers need
        JDK 17-21 to build it.
        ================================================================================
        """.trimIndent()
    )
} else if (javaVersion > maxJdkVersion) {
    logger.warn(
        """
        ================================================================================
        WARNING: JDK ${javaVersion} may cause issues with the build.

        Recommended: JDK 17-21
        Current:     JDK ${javaVersion.majorVersion}
        ================================================================================
        """.trimIndent()
    )
}

plugins {
    alias(libs.plugins.nexus.publish)

    // Dependency management providing task: dependencyUpdates
    alias(libs.plugins.benmanes.versions)
}

val testForks = providers.gradleProperty("test.maxParallelForks")
    .map(String::toInt)
    .orElse(Runtime.getRuntime().availableProcessors().coerceAtMost(8).coerceAtLeast(1))

allprojects {
    repositories {
        // A locally built Bot API is resolved from Maven Local only when explicitly selected, so a default build
        // never picks up a different local artifact with the same version.
        if (botApiOverride.isPresent) mavenLocal()
        mavenCentral()
    }
}

subprojects {
    // Apply common Java configuration to all subprojects with a Java plugin
    plugins.withId("java") {
        val javaToolchains = the<JavaToolchainService>()
        configure<JavaPluginExtension> {
            toolchain {
                languageVersion.set(JavaLanguageVersion.of(11)) // Java 11
            }
            // required for publishing:
            withJavadocJar()
            withSourcesJar()
        }

        // Test classpaths, JVMs, and Java compilation use Java 17 so JUnit 6 (requires Java 17+) can resolve,
        // compile against, and run. Main source compilation stays at Java 11, the bridge's minimum runtime.
        configurations.configureEach {
            if (name == "testCompileClasspath" || name == "testRuntimeClasspath") {
                attributes {
                    attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 17)
                }
            }
        }
        tasks.withType<Test>().configureEach {
            javaLauncher.set(javaToolchains.launcherFor {
                languageVersion.set(JavaLanguageVersion.of(17))
            })
            useJUnitPlatform()
            // Test forks are isolated JVMs. Harness-backed tests assign each fork its own work dir.
            maxParallelForks = testForks.get()
        }
        tasks.withType<JavaCompile>().configureEach {
            if (name.startsWith("compileTest")) {
                javaCompiler.set(javaToolchains.compilerFor {
                    languageVersion.set(JavaLanguageVersion.of(17))
                })
            }
        }
    }

    // Set Java compile encoding to UTF-8 for all subprojects
    tasks.withType<JavaCompile>().configureEach {
        if (!name.startsWith("compileTest")) {
            options.release.set(11) // Java 11
        }
        options.encoding = "UTF-8"
    }

    tasks.withType<Javadoc>().configureEach {
        options.encoding = "UTF-8"
        // The reproduced Classic API keeps Classic's Javadoc text unchanged; strict doclint would reject it.
        (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:none", "-quiet")
    }

    tasks.withType<AbstractArchiveTask>().configureEach {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }

    // Every published jar carries the bridge's Apache-2.0 license and the EPL-1.0 that covers the Classic-derived API,
    // and records the source revision it was built from.
    tasks.withType<Jar>().configureEach {
        from(rootProject.file("LICENSE")) { into("META-INF") }
        from(rootProject.file("runtime/LICENSE-EPL-1.0.txt")) { into("META-INF") }
        inputs.property("sourceRevision", gitRevision)
        inputs.property("sourceDirty", gitDirty)
        manifest {
            attributes["Source-Revision"] = gitRevision.get()
            attributes["Source-Uncommitted-Changes"] = gitDirty.get().toString()
        }
    }

    // Common publishing configuration for all subprojects with maven-publish plugin
    plugins.withId("maven-publish") {
        apply(plugin = "signing")
        configure<PublishingExtension> {
            publications {
                create<MavenPublication>("maven") {
                    groupId = "dev.robocode.tankroyale"
                    // Initial artifactId; we will re-apply after project is evaluated, see afterEvaluate below
                    artifactId = project.extensions.findByType<BasePluginExtension>()?.archivesName?.get() ?: project.name
                    version = project.version.toString()

                    pom {
                        name.set(project.name)
                        description.set(providers.provider {
                            val d = project.description?.trim()
                            if (!d.isNullOrEmpty()) d else "Robocode API bridge - ${project.name}"
                        })
                        url.set("https://github.com/robocode-dev/robocode-api-bridge")

                        licenses {
                            license {
                                name.set("The Apache License, Version 2.0")
                                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                            }
                            license {
                                name.set("Eclipse Public License - v 1.0")
                                url.set("https://www.eclipse.org/legal/epl-v10.html")
                                comments.set("Covers the robocode.* API derived from Classic Robocode")
                            }
                        }

                        developers {
                            developer {
                                id.set("fnl")
                                name.set("Flemming Nørnberg Larsen")
                                url.set("https://github.com/flemming-n-larsen")
                                organization.set("robocode.dev")
                                organizationUrl.set("https://robocode-dev.github.io/tank-royale/")
                            }
                        }

                        scm {
                            connection.set("scm:git:git://github.com/robocode-dev/robocode-api-bridge.git")
                            developerConnection.set("scm:git:ssh://github.com:robocode-dev/robocode-api-bridge.git")
                            url.set("https://github.com/robocode-dev/robocode-api-bridge/tree/main")
                        }
                    }
                }
            }
            repositories {
                // A repository inside the build directory, used by tests to inspect the complete publications.
                maven {
                    name = "build"
                    url = uri(rootProject.layout.buildDirectory.dir("maven-repo"))
                }
            }
        }
        // Ensure coordinates are correct after all project configuration has been evaluated
        afterEvaluate {
            extensions.configure<PublishingExtension> {
                publications.withType<MavenPublication> {
                    groupId = "dev.robocode.tankroyale"
                    artifactId = project.extensions.findByType<BasePluginExtension>()?.archivesName?.get() ?: project.name
                }
            }
        }
    }

    // Configure signing for all subprojects with signing plugin
    plugins.withId("signing") {
        configure<SigningExtension> {
            val signingKey = project.findProperty("signingKey") as String?
            val signingPassword = project.findProperty("signingPassword") as String?

            if (signingKey.isNullOrBlank()) {
                logger.info("Signing key is missing. Publications are not signed.")
            } else {
                useInMemoryPgpKeys(signingKey, signingPassword)
            }

            // Make signing required only when a key is provided
            isRequired = !signingKey.isNullOrBlank()

            if (isRequired) {
                sign(the<PublishingExtension>().publications)
            }
        }
    }
}

nexusPublishing {
    repositories.apply {
        sonatype {
            // Publishing By Using the Portal OSSRH Staging API:
            // https://central.sonatype.com/publish/publish-portal-ossrh-staging-api/
            nexusUrl.set(uri("https://ossrh-staging-api.central.sonatype.com/service/local/"))
            snapshotRepositoryUrl.set(uri("https://central.sonatype.com/repository/maven-snapshots/"))

            username.set(ossrhUsername)
            password.set(ossrhPassword)
        }
    }
}

val initializeSonatypeStagingRepository = tasks.named("initializeSonatypeStagingRepository")
subprojects {
    initializeSonatypeStagingRepository.configure {
        shouldRunAfter(tasks.withType<Sign>())
    }
}

// A release must embed the published Bot API, never a locally built one selected for conformance runs (PKG-006).
// Building the release and publishing are refused; publishing to the repository inside the build directory stays
// allowed, because only tests inspect it, and so do the ordinary jar tasks that conformance runs need.
gradle.taskGraph.whenReady {
    if (botApiOverride.isPresent) {
        val releaseTasks = allTasks.filter {
            it.path == ":build-release" ||
                it is PublishToMavenLocal ||
                (it is PublishToMavenRepository && it.repository.name != "build") ||
                it.name.contains("Sonatype")
        }
        if (releaseTasks.isNotEmpty()) {
            throw GradleException(
                "Release artifacts cannot be built with a locally overridden Bot API " +
                    "(-PtankRoyaleBotApiVersion=${botApiOverride.get()}). Remove the override to publish. " +
                    "Refused tasks: ${releaseTasks.joinToString { it.path }}"
            )
        }
    }
}

tasks {
    register("build-release") {
        description = "Builds the release artifacts (without publishing them)"
        dependsOn(
            "runtime:assemble",     // Runtime library loaded by generated bots
            "cli:assemble",         // Executable command line
        )
    }

    register("smokeTestRelease") {
        description = "Smoke tests the executable release jar with --version"
        dependsOn("cli:smokeTest")
    }

    register("releaseNotes") {
        description = "Prints the GitHub release notes generated from the changelog's dated entry for this version"
        doLast {
            println(generateReleaseNotes(projectDir, project.version.toString()))
        }
    }

    // Creates the draft GitHub release and attaches the jar published to Maven Central, unchanged (ADR-003).
    // -PreleaseJar names that jar; -PreleaseSha256 is the SHA-256 the maintainer recorded when publishing.
    register("create-release") {
        description = "Creates the draft GitHub release v<version> with the given published jar and its SHA-256"
        doLast {
            val token = findProperty("tankRoyaleGitHubToken") as String?
            check(!token.isNullOrBlank()) { "Set -PtankRoyaleGitHubToken to a GitHub token that can create releases" }
            // Both are required: only the jar published to Maven Central, identified by its SHA-256, may be attached.
            val jar = (findProperty("releaseJar") as String?)?.let { file(it) }
                ?: throw GradleException("Set -PreleaseJar to the robocode-api-bridge jar downloaded from Maven Central")
            val sha256 = findProperty("releaseSha256") as String?
            if (sha256.isNullOrBlank()) throw GradleException("Set -PreleaseSha256 to the SHA-256 recorded when publishing")
            createRelease(projectDir, project.version.toString(), token, jar, sha256)
        }
    }
}

// Configure the dependencyUpdates task to exclude pre-release versions from reports
pluginManager.withPlugin("com.github.ben-manes.versions") {
    tasks.named<com.github.benmanes.gradle.versions.updates.DependencyUpdatesTask>("dependencyUpdates") {
        rejectVersionIf {
            val stableKeyword = listOf("RELEASE", "FINAL", "GA").any { candidate.version.uppercase().contains(it) }
            val regex = "^[0-9,.v-]+(-SNAPSHOT)?$".toRegex()
            val isStable = stableKeyword || regex.matches(candidate.version)
            !isStable
        }
    }
}
