description = "Robocode API bridge runtime: the Classic Robocode robocode.* API running on the Tank Royale Bot API"

val title = "Robocode API bridge runtime"

base {
    archivesName = "robocode-api-bridge-runtime" // renames _all_ archive names
}

plugins {
    `java-library`
    `maven-publish`
}

val tankRoyaleBotApiVersion = rootProject.extra["tankRoyaleBotApiVersion"] as String

// Classic's published robot API, resolved only as the reference for the API coverage test (API-009). It defines the
// same robocode.* packages as this runtime, so it never joins a compile or runtime classpath.
val classicApiReference by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    implementation(libs.tank.royale.bot.api) {
        version {
            require(tankRoyaleBotApiVersion)
        }
    }

    classicApiReference(libs.robocode.classic.api)

    // Tier 1 of the evidence strategy (PDR-001): unit tests over the adapter's value conversions and call routing.
    // No engine, so this is the tier that runs in CI.
    testImplementation(platform(testLibs.junit.bom))
    testImplementation(testLibs.bundles.junit)
    // Reads the parity registry for the deviation register's check (HARN-009).
    testImplementation(libs.json)
}

tasks {
    test {
        testLogging {
            events("failed")
        }
        inputs.files(classicApiReference)
        systemProperty("classic.api.jar", classicApiReference.singleFile.absolutePath)
        // The observable-surface map (API-010) and the repository's test sources whose test names its cells cite.
        val observableSurfaceMap = rootProject.file("docs/parity/observable-surface-map.md")
        inputs.file(observableSurfaceMap)
        inputs.files(fileTree(rootDir) { include("*/src/test/java/**/*.java") })
        systemProperty("observable.surface.map", observableSurfaceMap.absolutePath)
        systemProperty("repository.root", rootDir.absolutePath)
        // The deviation register (HARN-009) and the sources it is checked against.
        inputs.files(
            rootProject.file("docs/parity/deviation-register.md"),
            rootProject.file("compat-test/parity-registry.json"),
            rootProject.file("guide/README.md"),
            rootProject.file("CHANGELOG.md"),
            rootProject.file(".clue/id-ledger.yaml"),
            // The minimum Tank Royale version, which the runtime states too (ROUTE-025).
            rootProject.file("cli/compatibility.properties"),
        )
        inputs.files(fileTree(rootDir) { include("docs/analysis/AN-*.md", "docs/decisions/*.md") })
        // Robot data directories resolve against the working directory, as they do in a generated bot directory.
        // Keep the ones tests create inside the build directory rather than in the module's source tree.
        val workDir = layout.buildDirectory.dir("test-work").get().asFile
        workingDir = workDir
        doFirst { workDir.mkdirs() }
    }

    jar {
        manifest {
            attributes["Implementation-Title"] = title
            attributes["Implementation-Version"] = project.version
            attributes["Implementation-Vendor"] = "robocode.dev"
            attributes["Package"] = project.group
        }
    }

    publishing {
        publications {
            named<MavenPublication>("maven") {
                from(project.components["java"])
                pom.name.set(title)
            }
        }
    }
}
