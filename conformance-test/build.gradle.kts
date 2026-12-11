import java.time.Duration

plugins {
    java
}

dependencies {
    testImplementation(platform(testLibs.junit.bom))
    testImplementation(testLibs.bundles.junit)
    // Runs fixture cases through the JUnit Platform to prove the repeat verdicts (HARN-010).
    testImplementation(testLibs.junit.platform.testkit)
}

// Tier 2 of the evidence strategy (PDR-001). These tests drive both engines through the
// compatibility harness, so they need a classic Robocode installation, the classic source
// repository's compiled test robots, and the Tank Royale runner jar. None of those exist on
// a CI runner, so the tier skips rather than fails when the environment is absent -- a
// clean checkout must still build.
//
// Note the module deliberately declares no engine dependency. The bridge reproduces the
// `robocode.*` package that classic's own jars define, so the two cannot share a classpath;
// each engine runs in its own process (ARCH-003).
tasks {
    test {
        // The harness consumes these files directly rather than resolving them as Gradle dependencies.
        dependsOn(":runtime:jar", ":cli:fatJar")
        val bridgeApiJar = project(":runtime").tasks.named<Jar>("jar")
            .flatMap { it.archiveFile }
        val wrapperJar = project(":cli").tasks.named<Jar>("fatJar")
            .flatMap { it.archiveFile }
        systemProperty("conformance.bridgeApiJar", bridgeApiJar.get().asFile.absolutePath)
        systemProperty("conformance.wrapperJar", wrapperJar.get().asFile.absolutePath)

        // The harness also consumes engine jars and paths supplied outside Gradle's input model.
        // Always execute so an updated local engine or environment-selected artifact is not hidden
        // behind a stale UP-TO-DATE result.
        outputs.upToDateWhen { false }

        testLogging {
            events("failed", "skipped")
        }

        // Passed through to the test beds. Override with -P on the command line.
        for (property in listOf(
                "robocode.home",        // a working classic Robocode installation
                "robocode.source",      // the classic source repository, for its test robots
                "conformance.python",   // python interpreter running the harness
                "conformance.rounds",   // rounds per battle
                "conformance.repeats")) { // runs per case, for a deterministic or intermittent verdict (HARN-010)
            (project.findProperty(property) as String?)?.let { systemProperty(property, it) }
        }

        // The beds start engines, so a battle takes seconds rather than milliseconds, and every
        // repeat of a case runs its battles again.
        val repeats = (project.findProperty("conformance.repeats") as String?)?.trim()?.toLongOrNull() ?: 1L
        timeout.set(Duration.ofMinutes(30 * repeats.coerceAtLeast(1L)))
    }
}
