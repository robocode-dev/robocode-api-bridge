package dev.robocode.tankroyale.bridge.conformance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs one robot on one engine by driving the compatibility harness, and parses what comes
 * back.
 *
 * The beds deliberately do not stage battles themselves. Staging the bridge side means
 * running the bridge command's staging mode, patching the generated boot script so the bot's output
 * reaches a file, and duplicating the bot directory per participant so two instances
 * cannot interleave into one log. That already exists in the harness, and a second
 * implementation of it here is the duplication most likely to drift out of agreement --
 * at which point the two tiers would be measuring subtly different things while appearing
 * to agree.
 */
final class ConformanceHarness {

    private static final Path REPO_ROOT = locateRepoRoot();
    private static final Path HARNESS = REPO_ROOT.resolve("compat-test").resolve("compat_test.py");
    private static final Path WORK_ROOT = REPO_ROOT.resolve("compat-test").resolve("work");
    private static final Path WORK_DIR = WORK_ROOT.resolve(
            "gradle-worker-" + System.getProperty("org.gradle.test.worker", "1")
                    + "-" + ProcessHandle.current().pid());

    private final String python;
    private final Path robocodeHome;
    private final Path testRobotClasses;
    private final int rounds;

    private ConformanceHarness(String python, Path robocodeHome, Path testRobotClasses, int rounds) {
        this.python = python;
        this.robocodeHome = robocodeHome;
        this.testRobotClasses = testRobotClasses;
        this.rounds = rounds;
    }

    /** Repository root, for bridge-owned probe sources passed to the Python harness. */
    static Path repoRoot() {
        return REPO_ROOT;
    }

    /** Jar produced by a conformance-source run, ready for the normal parity-sweep path. */
    static Path conformanceRobotJar(String robotClass) {
        return WORK_DIR.resolve("conformance").resolve(robotClass + "_1.0.jar");
    }

    /** The number of rounds every battle this harness runs is configured for. */
    int rounds() {
        return rounds;
    }

    /** Resolves the environment, or returns null when this machine cannot run the tier. */
    static ConformanceHarness resolveOrNull() {
        if (!Files.isRegularFile(HARNESS)) {
            return null;
        }
        Path home = existingDirectory(System.getProperty("robocode.home", "C:/robocode"));
        Path source = existingDirectory(System.getProperty("robocode.source", "C:/Code/robocode"));
        if (home == null || source == null) {
            return null;
        }
        Path classes = source.resolve("robocode.tests.robots/build/classes/java/main");
        if (!Files.isDirectory(classes)) {
            return null;
        }
        String python = System.getProperty("conformance.python", "python");
        // Five rather than one. Tank Royale has no seed (AN-002), so a battle starts from a
        // random placement and an expectation about an event that needs a particular
        // situation -- hitting a wall, being scanned -- may simply not occur in one round.
        // Measured: at one round the marker is sometimes absent; at five it has always
        // appeared. This is the cost of the missing seed, paid in wall time.
        int rounds = Integer.getInteger("conformance.rounds", 5);
        return new ConformanceHarness(python, home, classes, rounds);
    }

    /** Why the tier cannot run here, for a skip message that tells the reader what to fix. */
    static String missingEnvironment() {
        if (!Files.isRegularFile(HARNESS)) {
            return "the compatibility harness was not found at " + HARNESS;
        }
        if (existingDirectory(System.getProperty("robocode.home", "C:/robocode")) == null) {
            return "no classic Robocode installation; set -Probocode.home=<install>";
        }
        Path source = existingDirectory(System.getProperty("robocode.source", "C:/Code/robocode"));
        if (source == null) {
            return "no classic Robocode source repository; set -Probocode.source=<checkout>";
        }
        return "classic's test robots are not built; run `gradlew :robocode.tests.robots:build` in "
                + source;
    }

    /**
     * Runs one of classic's test robots on one engine.
     *
     * @param robotClass fully qualified, e.g. {@code tested.robots.InteruptibleEvent}
     */
    BattleOutcome run(Engine engine, String robotClass, Path source) {
        return run(engine, robotClass, source, null);
    }

    /** Runs a robot against a named opponent fixture when the source test requires one. */
    BattleOutcome run(Engine engine, String robotClass, Path source, String enemyClass) {
        return run(engine, robotClass, source, enemyClass, null);
    }

    /** Runs a robot with an explicit participant count, such as the official melee setup. */
    BattleOutcome run(Engine engine, String robotClass, Path source, int participants) {
        return run(engine, robotClass, source, null, participants);
    }

    BattleOutcome run(Engine engine, String robotClass, Path source, boolean captureSkippedTurns) {
        return run(engine, robotClass, source, null, null, captureSkippedTurns, null);
    }

    BattleOutcome run(Engine engine, String robotClass, Path source, boolean captureSkippedTurns,
                      int timeoutSeconds) {
        return run(engine, robotClass, source, null, null, captureSkippedTurns, timeoutSeconds);
    }

    /** Runs the ordinary two-engine sweep for one fixture and isolates its durable output. */
    String runCompatibilityMeasurement(Path collectionDir, Path dataDir, Path workDir,
                                       String selectedRobot, boolean captureSkippedTurns,
                                       Integer turnTimeoutMicros) {
        return runCompatibilityMeasurement(collectionDir, dataDir, workDir, selectedRobot,
                captureSkippedTurns, turnTimeoutMicros, null);
    }

    String runCompatibilityMeasurement(Path collectionDir, Path dataDir, Path workDir,
                                       String selectedRobot, boolean captureSkippedTurns,
                                       Integer turnTimeoutMicros, String testTelemetryStatus) {
        List<String> command = new ArrayList<>(List.of(
                python,
                HARNESS.toString(),
                "--collections", "roborumble",
                "--collection-dir", collectionDir.toString(),
                "--only", selectedRobot,
                "--limit", "1",
                "--rounds", String.valueOf(rounds),
                "--timeout", "300",
                "--robocode-home", robocodeHome.toString()));
        addBridgeArtifacts(command);
        if (captureSkippedTurns) {
            command.add("--capture-skipped-turns");
        }
        if (turnTimeoutMicros != null) {
            command.add("--turn-timeout-micros");
            command.add(String.valueOf(turnTimeoutMicros));
        }
        if (testTelemetryStatus != null) {
            command.add("--test-skipped-turn-status");
            command.add(testTelemetryStatus);
        }

        try {
            ProcessBuilder builder = new ProcessBuilder(command)
                    .directory(HARNESS.getParent().toFile())
                    .redirectErrorStream(true);
            builder.environment().put("COMPAT_WORK_DIR", workDir.toString());
            builder.environment().put("COMPAT_DATA_DIR", dataDir.toString());
            Process process = builder.start();

            AtomicReference<String> output = new AtomicReference<>("");
            Thread pumpOutput = pump(process.getInputStream(), output);
            if (!process.waitFor(20, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                join(pumpOutput);
                return "the compatibility measurement did not finish within 20 minutes: "
                        + trim(output.get());
            }
            join(pumpOutput);
            return process.exitValue() == 0 ? null
                    : "the compatibility measurement exited " + process.exitValue() + ": "
                    + trim(output.get());
        } catch (IOException e) {
            return "could not start the compatibility measurement: " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "interrupted while waiting for the compatibility measurement";
        }
    }

    /** Runs a bridge-owned team fixture on one engine. */
    BattleOutcome runTeam(Engine engine, String teamClass, Path source) {
        return runTeam(engine, teamClass, source, null);
    }

    /** Runs a team fixture with Tank Royale's turn timeout overridden; Classic keeps its own. */
    BattleOutcome runTeam(Engine engine, String teamClass, Path source, Integer turnTimeoutMicros) {
        List<String> command = new ArrayList<>(List.of(
                python,
                HARNESS.toString(),
                "--conformance", testRobotClasses.toString(),
                "--conformance-team-source", source.toString(),
                "--team-class", teamClass,
                "--engine", engine.harnessName(),
                "--rounds", String.valueOf(rounds),
                "--robocode-home", robocodeHome.toString()));
        addBridgeArtifacts(command);
        if (turnTimeoutMicros != null) {
            command.add("--turn-timeout-micros");
            command.add(String.valueOf(turnTimeoutMicros));
        }

        try {
            Process process = startHarness(command);

            AtomicReference<String> out = new AtomicReference<>("");
            AtomicReference<String> err = new AtomicReference<>("");
            Thread pumpOut = pump(process.getInputStream(), out);
            Thread pumpErr = pump(process.getErrorStream(), err);

            if (!process.waitFor(20, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                join(pumpOut);
                join(pumpErr);
                return failed("the team harness did not finish within 20 minutes. stderr: "
                        + trim(err.get()));
            }
            join(pumpOut);
            join(pumpErr);
            String stdout = out.get();
            String stderr = err.get();
            String json = lastJsonLine(stdout);
            if (json == null) {
                return failed("the team harness printed no result. stderr: " + trim(stderr));
            }
            return parse(json);
        } catch (IOException e) {
            return failed("could not start the team harness: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failed("interrupted while waiting for the team harness");
        }
    }

    private BattleOutcome run(Engine engine, String robotClass, Path source, String enemyClass,
                              Integer participants) {
        return run(engine, robotClass, source, enemyClass, participants, false, null);
    }

    /**
     * Runs a probe against an opponent with a stated Classic seed, so repeats are different battles.
     * Named apart from {@code run}: as an overload, an int participant count widened to its long seed.
     */
    BattleOutcome runSeeded(Engine engine, String robotClass, Path source, String enemyClass, long seed) {
        return run(engine, robotClass, source, enemyClass, null, false, null, seed, null);
    }

    /**
     * Runs a probe against an opponent, both placed in every round. {@code startPositions} is "x,y,heading;x,y,heading"
     * with Classic's heading. A Tank Royale runner up to 1.7.0 cannot place bots, so there they start at random.
     */
    BattleOutcome runPlaced(Engine engine, String robotClass, Path source, String enemyClass, String startPositions) {
        return run(engine, robotClass, source, enemyClass, null, false, null, null, startPositions);
    }

    private BattleOutcome run(Engine engine, String robotClass, Path source, String enemyClass,
                              Integer participants, boolean captureSkippedTurns,
                              Integer timeoutSeconds) {
        return run(engine, robotClass, source, enemyClass, participants, captureSkippedTurns,
                timeoutSeconds, null, null);
    }

    private BattleOutcome run(Engine engine, String robotClass, Path source, String enemyClass,
                              Integer participants, boolean captureSkippedTurns,
                              Integer timeoutSeconds, Long seed, String startPositions) {
        List<String> command = new ArrayList<>(List.of(
                python,
                HARNESS.toString(),
                "--conformance", testRobotClasses.toString(),
                "--robot-class", robotClass,
                "--engine", engine.harnessName(),
                "--rounds", String.valueOf(rounds),
                "--robocode-home", robocodeHome.toString()));
        addBridgeArtifacts(command);
        if (source != null) {
            command.add("--conformance-source");
            command.add(source.toString());
        }
        if (enemyClass != null) {
            command.add("--enemy-class");
            command.add(enemyClass);
        }
        if (participants != null) {
            command.add("--participants");
            command.add(String.valueOf(participants));
        }
        if (captureSkippedTurns) {
            command.add("--capture-skipped-turns");
        }
        if (timeoutSeconds != null) {
            command.add("--timeout");
            command.add(String.valueOf(timeoutSeconds));
        }
        if (seed != null) {
            command.add("--seed");
            command.add(String.valueOf(seed));
        }
        if (startPositions != null) {
            command.add("--start-positions");
            command.add(startPositions);
        }

        try {
            Process process = startHarness(command);

            // Both pipes are drained concurrently, and the wait comes before either is
            // read. Draining one to EOF first deadlocks as soon as the harness writes more
            // to the other than the OS pipe buffer holds -- a bot's stack trace is enough --
            // and a wait placed after the reads can never bound a hang it is already stuck
            // behind.
            AtomicReference<String> out = new AtomicReference<>("");
            AtomicReference<String> err = new AtomicReference<>("");
            Thread pumpOut = pump(process.getInputStream(), out);
            Thread pumpErr = pump(process.getErrorStream(), err);

            if (!process.waitFor(20, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                join(pumpOut);
                join(pumpErr);
                return failed("the harness did not finish within 20 minutes. stderr: "
                        + trim(err.get()));
            }
            join(pumpOut);
            join(pumpErr);
            String stdout = out.get();
            String stderr = err.get();
            String json = lastJsonLine(stdout);
            if (json == null) {
                return failed("the harness printed no result. stderr: " + trim(stderr));
            }
            return parse(json);
        } catch (IOException e) {
            return failed("could not start the harness: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failed("interrupted while waiting for the harness");
        }
    }

    private static BattleOutcome failed(String detail) {
        return new BattleOutcome(false, List.of(), List.of(), null, detail, null);
    }

    /** Starts a harness process with workspace isolation for this Gradle test worker. */
    private static Process startHarness(List<String> command) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(HARNESS.getParent().toFile())
                .redirectErrorStream(false);
        builder.environment().put("COMPAT_WORK_DIR", WORK_DIR.toString());
        return builder.start();
    }

    /**
     * The harness prints its result as a single JSON object on the last non-blank line;
     * anything before it is progress output.
     */
    private static String lastJsonLine(String stdout) {
        String[] lines = stdout.split("\\R");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (line.startsWith("{") && line.endsWith("}")) {
                return line;
            }
        }
        return null;
    }

    /**
     * Reads the handful of fields the beds care about.
     *
     * A dependency-free reader rather than a JSON library: the shape is fixed, it is
     * produced by a script in this same repository, and the tier is meant to add no
     * dependency that could collide with an engine's own classpath.
     */
    private static BattleOutcome parse(String json) {
        boolean completed = Boolean.parseBoolean(Json.scalar(json, "ok"));
        String scoreText = Json.scalar(json, "score");
        Double score = null;
        try {
            score = (scoreText == null || "null".equals(scoreText)) ? null : Double.valueOf(scoreText);
        } catch (NumberFormatException ignored) {
            // Leave the score absent; the assertion the test makes is about the console.
        }
        return new BattleOutcome(completed,
                Json.stringArray(json, "consoles"),
                Json.stringArray(json, "errors"),
                score,
                Json.scalar(json, "fatal"),
                Json.object(json, "skipped_turn_telemetry"),
                Json.scalar(json, "runner_version"),
                Json.stringArray(json, "battle_log"));
    }

    /** Starts a daemon thread that drains a pipe to EOF into {@code sink}. */
    private static Thread pump(java.io.InputStream stream, AtomicReference<String> sink) {
        Thread thread = new Thread(() -> {
            try (java.io.InputStream open = stream) {
                sink.set(new String(open.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                // The process was killed, or the pipe broke. Whatever arrived before that
                // is still the most useful thing to report, so leave the sink alone.
            }
        });
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    /** Waits briefly for a pump to finish; its result is read only after this returns. */
    private static void join(Thread pump) throws InterruptedException {
        pump.join(TimeUnit.SECONDS.toMillis(30));
    }

    private static String trim(String text) {
        String collapsed = text == null ? "" : text.strip();
        return collapsed.length() > 600 ? collapsed.substring(collapsed.length() - 600) : collapsed;
    }

    private static void addBridgeArtifacts(List<String> command) {
        addArgumentIfSet(command, "--bridge-api-jar", System.getProperty("conformance.bridgeApiJar"));
        addArgumentIfSet(command, "--wrapper-jar", System.getProperty("conformance.wrapperJar"));
    }

    private static void addArgumentIfSet(List<String> command, String option, String value) {
        if (value != null && !value.isBlank()) {
            command.add(option);
            command.add(value);
        }
    }

    private static Path existingDirectory(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        Path resolved = Paths.get(path);
        return Files.isDirectory(resolved) ? resolved : null;
    }

    private static Path locateRepoRoot() {
        Path here = Paths.get("").toAbsolutePath();
        for (Path candidate = here; candidate != null; candidate = candidate.getParent()) {
            if (Files.isRegularFile(candidate.resolve("settings.gradle.kts"))) {
                return candidate;
            }
        }
        return here;
    }
}
