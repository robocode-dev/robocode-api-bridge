package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Base for a conformance test: state one expectation, have it checked against both engines.
 *
 * The shape matters. A test that asserted separately per engine would let the two drift
 * apart one edit at a time, which is the failure this tier exists to prevent -- so an
 * expectation is written once and {@link #assertOnBothEngines} runs it twice.
 *
 * Classic is the specification (G-001), so its result is checked first: an expectation that
 * classic itself does not meet is a broken test rather than a bridge defect, and saying so
 * separately keeps the two apart in the failure message.
 *
 * A case runs as many times as {@code conformance.repeats} states, and {@link RepeatedRuns}
 * reports each difference as deterministic or intermittent (HARN-010).
 */
@ExtendWith(RepeatedRuns.class)
abstract class ConformanceTestBase implements RepeatedRuns.FreshRun {

    private static ConformanceHarness harness;
    private final Map<String, BattleOutcome> ran = new HashMap<>();

    @BeforeAll
    static void resolveEnvironment() {
        harness = ConformanceHarness.resolveOrNull();
        // Skipping rather than failing: this tier needs two engine installations and the
        // classic source repository's compiled test robots, none of which exist on a CI
        // runner, and a clean checkout must still build (ARCH-003).
        assumeTrue(harness != null,
                () -> "conformance tier not runnable here -- " + ConformanceHarness.missingEnvironment());
    }

    @Override
    public void forgetOutcomes() {
        ran.clear();
    }

    /** What a battle with this robot must show, on whichever engine ran it. */
    interface Expectation {
        void check(BattleOutcome outcome, Engine engine);
    }

    /**
     * Runs the robot on both engines and applies the same expectation to each.
     */
    void assertOnBothEngines(String robotClass, Expectation expectation) {
        assertOnBothEngines(robotClass, (Path) null, expectation);
    }

    /** Runs a locally held probe source on both engines after compiling it against classic. */
    void assertOnBothEngines(String robotClass, Path source, Expectation expectation) {
        assertOnBothEngines(robotClass, source, null, expectation);
    }

    /** Runs a locally held probe with an explicit participant count on both engines. */
    void assertOnBothEngines(String robotClass, Path source, int participants,
                             Expectation expectation) {
        assertOnBothEnginesFixture(robotClass, source, null, participants, expectation);
    }

    /** Runs a robot against the same named opponent fixture on both engines. */
    void assertOnBothEngines(String robotClass, String enemyClass, Expectation expectation) {
        assertOnBothEngines(robotClass, null, enemyClass, expectation);
    }

    /** Runs a locally held probe against the same named opponent fixture on both engines. */
    void assertOnBothEngines(String robotClass, Path source, String enemyClass,
                             Expectation expectation) {
        assertOnBothEnginesFixture(robotClass, source, enemyClass, null, expectation);
    }

    /**
     * Runs a probe against an opponent with both robots placed, so that neither meets a wall or the other by chance.
     * {@code startPositions} is as in {@link ConformanceHarness#runPlaced}.
     */
    void assertOnBothEnginesPlaced(String robotClass, Path source, String enemyClass, String startPositions,
                                   Expectation expectation) {
        for (Engine engine : Engine.values()) {
            String key = engine.name() + " " + robotClass + " vs " + enemyClass + " at " + startPositions;
            BattleOutcome outcome = ran.computeIfAbsent(key,
                    ignored -> harness.runPlaced(engine, robotClass, source, enemyClass, startPositions));
            assertTrue(outcome.completed(),
                    () -> "the battle did not complete on " + engine + " (" + outcome.summary() + ")");
            expectation.check(outcome, engine);
        }
    }

    /** Runs a bridge-owned team fixture on both engines with one shared expectation. */
    void assertOnBothEnginesTeam(String teamClass, Path source, Expectation expectation) {
        assertOnBothEnginesTeam(teamClass, source, null, expectation);
    }

    /** Runs a team fixture on both engines, with Tank Royale's turn timeout overridden when given. */
    void assertOnBothEnginesTeam(String teamClass, Path source, Integer turnTimeoutMicros,
                                 Expectation expectation) {
        for (Engine engine : Engine.values()) {
            BattleOutcome outcome = outcomeForTeam(engine, teamClass, source, turnTimeoutMicros);
            assertTrue(outcome.completed(),
                    () -> "the team battle did not complete on " + engine + " ("
                            + outcome.summary() + ")");
            expectation.check(outcome, engine);
        }
    }

    private void assertOnBothEnginesFixture(String robotClass, Path source, String enemyClass,
                                            Expectation expectation) {
        assertOnBothEnginesFixture(robotClass, source, enemyClass, null, expectation);
    }

    private void assertOnBothEnginesFixture(String robotClass, Path source, String enemyClass,
                                            Integer participants, Expectation expectation) {
        for (Engine engine : Engine.values()) {
            BattleOutcome outcome = outcomeForFixture(engine, robotClass, source, enemyClass,
                    participants);
            assertTrue(outcome.completed(),
                    () -> "the battle did not complete on " + engine + " (" + outcome.summary() + ")");
            expectation.check(outcome, engine);
        }
    }

    /**
     * Runs a robot on one engine, reusing the result within a single test.
     *
     * Keyed by engine and robot together: a test that touches two robots would otherwise
     * get the first robot's battle back for the second assertion, and pass or fail for a
     * reason that has nothing to do with what it claims to check.
     */
    BattleOutcome outcomeFor(Engine engine, String robotClass) {
        return outcomeForFixture(engine, robotClass, null, null);
    }

    private BattleOutcome outcomeFor(Engine engine, String robotClass, Path source) {
        return outcomeForFixture(engine, robotClass, source, null);
    }

    /** Runs a robot against an opponent fixture, reusing that exact battle within this test. */
    BattleOutcome outcomeFor(Engine engine, String robotClass, String enemyClass) {
        return outcomeForFixture(engine, robotClass, null, enemyClass);
    }

    /** Runs a probe against an opponent fixture, reusing that exact battle within this test. */
    BattleOutcome outcomeFor(Engine engine, String robotClass, Path source, String enemyClass) {
        return outcomeForFixture(engine, robotClass, source, enemyClass, null);
    }

    private BattleOutcome outcomeForTeam(Engine engine, String teamClass, Path source,
                                         Integer turnTimeoutMicros) {
        String key = engine.name() + " team " + teamClass + " timeout " + turnTimeoutMicros;
        return ran.computeIfAbsent(key,
                ignored -> harness.runTeam(engine, teamClass, source, turnTimeoutMicros));
    }

    /** Runs a probe with an explicit participant count, reusing the result within this test. */
    BattleOutcome outcomeFor(Engine engine, String robotClass, Path source, int participants) {
        return outcomeForFixture(engine, robotClass, source, null, participants);
    }

    /** Runs one compatibility-harness battle with the opt-in telemetry setting under test. */
    BattleOutcome telemetryOutcome(Engine engine, String robotClass, Path source,
                                   boolean captureSkippedTurns) {
        return harness.run(engine, robotClass, source, captureSkippedTurns);
    }

    /** Runs a telemetry battle with a short per-engine timeout for the incomplete path. */
    BattleOutcome telemetryOutcome(Engine engine, String robotClass, Path source,
                                   boolean captureSkippedTurns, int timeoutSeconds) {
        return harness.run(engine, robotClass, source, captureSkippedTurns, timeoutSeconds);
    }

    /** Runs one standard parity measurement with isolated checkpoint and registry files. */
    String runRecordedMeasurement(Path collectionDir, Path dataDir, Path workDir,
                                  String selectedRobot, boolean captureSkippedTurns,
                                  Integer turnTimeoutMicros) {
        return runRecordedMeasurement(collectionDir, dataDir, workDir, selectedRobot,
                captureSkippedTurns, turnTimeoutMicros, null);
    }

    /** Injects a non-captured test status after the ordinary runner result and before persistence. */
    String runRecordedMeasurement(Path collectionDir, Path dataDir, Path workDir,
                                  String selectedRobot, boolean captureSkippedTurns,
                                  Integer turnTimeoutMicros, String testTelemetryStatus) {
        return harness.runCompatibilityMeasurement(collectionDir, dataDir, workDir,
                selectedRobot, captureSkippedTurns, turnTimeoutMicros, testTelemetryStatus);
    }

    private BattleOutcome outcomeForFixture(Engine engine, String robotClass, Path source,
                                            String enemyClass) {
        return outcomeForFixture(engine, robotClass, source, enemyClass, null);
    }

    private BattleOutcome outcomeForFixture(Engine engine, String robotClass, Path source,
                                            String enemyClass, Integer participants) {
        String key = engine.name() + " " + robotClass + " vs " + enemyClass;
        if (participants != null) {
            key += " with " + participants + " participants";
        }
        Integer requestedParticipants = participants;
        return ran.computeIfAbsent(key, ignored -> requestedParticipants == null
                ? harness.run(engine, robotClass, source, enemyClass)
                : harness.run(engine, robotClass, source, requestedParticipants));
    }

    /** Runs a probe against an opponent with a stated Classic seed, reusing that battle within this run. */
    BattleOutcome seededOutcomeFor(Engine engine, String robotClass, Path source, String enemyClass, long seed) {
        String key = engine.name() + " " + robotClass + " vs " + enemyClass + " seed " + seed;
        return ran.computeIfAbsent(key, ignored -> harness.runSeeded(engine, robotClass, source, enemyClass, seed));
    }

    /** The number of rounds every battle in this run is configured for. */
    static int configuredRounds() {
        return harness.rounds();
    }
}
