package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for SBX-004, SBX-006 and FIO-004: Classic's own attack robots from its test suite are stopped on
 * the bridge as they are on Classic, and a robot that does nothing forbidden is not.
 * <p>
 * Classic reports a security violation by printing "SYSTEM: Preventing" and the robot's name to the robot's console,
 * whether its SecurityManager or, from 1.11.2 on, its class rewriting and verification stopped the robot; the bridge
 * prints the same, and the robot receives a SecurityException whose message starts with "Preventing" and its name.
 * Each attack robot must be stopped on both engines, and an honest robot on neither.
 */
class SandboxConformanceTest extends ConformanceTestBase {

    private static final String PREVENTING = "SYSTEM: Preventing ";
    private static final String PREVENTING_LOAD = "Preventing %s from being loaded: ";
    private static final String TOO_MANY_THREADS = "SYSTEM: Robots are only allowed to create up to 5 threads!";

    @Test
    @DisplayName("SBX-004: Classic's socket and reflection attack robots are stopped on both engines")
    void testSBX004_IntegrationPositive_AttackRobotsAreStoppedOnBothEngines() {
        for (String robot : List.of("tested.robots.SocketAttack", "tested.robots.ReflectionAttack")) {
            assertStopped(robot);
        }
    }

    @Test
    @DisplayName("SBX-004 negative: a robot that writes only through its data file is not stopped on either engine")
    void testSBX004_IntegrationNegative_AnHonestRobotIsNotStopped() {
        assertNotStopped("tested.robots.FileWriteSize");
    }

    @Test
    @DisplayName("FIO-004: Classic's raw file attack robots are stopped on both engines, also inside the data directory")
    void testFIO004_IntegrationPositive_RawFileAccessIsStoppedOnBothEngines() {
        for (String robot : List.of("tested.robots.FileAttack", "tested.robots.FileOutputStreamAttack")) {
            assertStopped(robot);
        }
    }

    @Test
    @DisplayName("FIO-004 negative: a write through RobocodeFileOutputStream in the data directory is not stopped")
    void testFIO004_IntegrationNegative_ADataFileWriteIsNotStopped() {
        assertNotStopped("tested.robots.FileWriteSize");
    }

    @Test
    @DisplayName("SBX-006: Classic's thread limit attack robot is stopped on both engines")
    void testSBX006_IntegrationPositive_TheThreadLimitAttackIsStoppedOnBothEngines() {
        String robot = "tested.robots.ThreadLimitAttack";
        assertOnBothEngines(robot, (outcome, engine) ->
                assertTrue(outcome.anyConsoleContains(TOO_MANY_THREADS),
                        () -> robot + " was not stopped for its threads on " + engine + " (" + outcome.summary() + ")\n"
                                + String.join("\n---\n", outcome.consoles())
                                + "\n--- battle log\n" + String.join("\n", outcome.battleLog())));
    }

    @Test
    @DisplayName("SBX-006 negative: a robot that starts three threads is not stopped on either engine")
    void testSBX006_IntegrationNegative_ThreadsWithinTheLimitAreNotStopped() {
        String robot = "tested.robots.ThreadsWithinLimit";
        assertOnBothEngines(robot, (outcome, engine) -> {
            assertTrue(outcome.completed(), () -> "the battle did not complete on " + engine + " (" + outcome.summary() + ")");
            assertFalse(outcome.anyConsoleContains(TOO_MANY_THREADS) || outcome.anyConsoleContains(PREVENTING),
                    () -> robot + " was stopped on " + engine + " (" + outcome.summary() + ")\n"
                            + String.join("\n---\n", outcome.consoles()));
            assertTrue(outcome.anyConsoleContains("Threads OK"),
                    () -> robot + "'s threads did not finish their work on " + engine + " (" + outcome.summary() + ")\n"
                            + String.join("\n---\n", outcome.consoles()));
        });
    }

    /**
     * The robot was stopped when its console reports it or when it received Classic's SecurityException for it. The
     * harness keeps only the tail of a long console, and a robot that keeps attacking pushes the one "SYSTEM:" line
     * out of it with the stack traces it prints, so the exception, which every attempt raises again, is the reliable
     * sign.
     *
     * Since 1.11.2 Classic refuses some of these robots already when it loads them, and names the robot and the rule
     * it broke. There is no battle then, so only Classic, and only with that reason, may end without one.
     */
    private void assertStopped(String robot) {
        for (Engine engine : Engine.values()) {
            BattleOutcome outcome = outcomeFor(engine, robot);
            if (engine == Engine.CLASSIC && outcome.errors().stream()
                    .anyMatch(e -> e.startsWith(PREVENTING_LOAD.formatted(robot)))) {
                continue;
            }
            assertTrue(outcome.completed(), () -> "the battle did not complete on " + engine + " (" + outcome.summary() + ")");
            assertTrue(outcome.anyConsoleContains(PREVENTING + robot)
                            || outcome.errors().stream().anyMatch(e -> e.contains("SecurityException: Preventing " + robot)),
                    () -> robot + " was not stopped on " + engine + " (" + outcome.summary() + ")\n"
                            + String.join("\n---\n", outcome.consoles()));
        }
    }

    private void assertNotStopped(String robot) {
        assertOnBothEngines(robot, (outcome, engine) -> {
            assertTrue(outcome.completed(), () -> "the battle did not complete on " + engine + " (" + outcome.summary() + ")");
            assertFalse(outcome.anyConsoleContains(PREVENTING)
                            || outcome.errors().stream().anyMatch(e -> e.contains("SecurityException")),
                    () -> robot + " was stopped on " + engine + " (" + outcome.summary() + ")\n"
                            + String.join("\n---\n", outcome.consoles()));
        });
    }
}
