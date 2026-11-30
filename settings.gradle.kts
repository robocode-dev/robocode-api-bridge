rootProject.name = "robocode-api-bridge"

// Runtime library loaded by generated bots: the Classic robocode.* API on the Tank Royale Bot API
include("runtime")

// Executable command line that wraps Classic robot jars as Tank Royale bots
include("cli")

// Two-engine conformance tests (tier 2); never published
include("conformance-test")

// Check dependencies with this command: gradlew dependencyUpdates
dependencyResolutionManagement {
    versionCatalogs {
        create("testLibs") {
            from(files("gradle/test-libs.versions.toml"))
        }
    }
}
