package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-032: a robot's onRoundEnded and onBattleEnded run when its other code has stopped. */
class RoundEndOverlapConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.RoundEndOverlapProbe";
    private static final String ENEMY = "sample.SittingDuck";
    private static final Path SOURCE = ConformanceHarness.repoRoot()
            .resolve("compat-test/conformance-robots/conformance/probes/RoundEndOverlapProbe.java");

    @Test
    @DisplayName("EVT-032 positive: a robot that calculates in its last turn has finished when the round and the battle end")
    void testEVT032_IntegrationPositive_TheRobotHasStoppedWhenTheRoundEnds() {
        assertTrue(configuredRounds() > 1, "the robot does not calculate in the last round");
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            for (int round = 0; round < configuredRounds(); round++) {
                String line = "RoundEndOverlap:round=" + round + ":working=false;";
                assertTrue(outcome.anyConsoleContains(line), () -> "no " + line + " on " + engine + " (" + outcome.summary() + ")");
            }
            for (int round = 0; round < configuredRounds() - 1; round++) {
                String work = "RoundEndOverlap:worked=" + round + ";";
                assertTrue(outcome.anyConsoleContains(work), () -> "no " + work + " on " + engine + " (" + outcome.summary() + ")");
            }
            assertTrue(outcome.anyConsoleContains("RoundEndOverlap:battle:working=false;"),
                    () -> "the robot was not told that the battle ended on " + engine + " (" + outcome.summary() + ")");
        });
    }

    @Test
    @DisplayName("EVT-032 negative: neither handler runs while the robot is still calculating")
    void testEVT032_IntegrationNegative_NoHandlerRunsBesideTheRobotsOtherCode() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) ->
                assertFalse(outcome.anyConsoleContains(":working=true;"),
                        () -> "two threads ran the robot's code on " + engine + " (" + outcome.summary() + ")"));
    }
}
