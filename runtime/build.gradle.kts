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
}

tasks {
    test {
        testLogging {
            events("failed")
        }
        inputs.files(classicApiReference)
        systemProperty("classic.api.jar", classicApiReference.singleFile.absolutePath)
        systemProperty("runtime.classes", sourceSets.main.get().output.classesDirs.asPath)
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
