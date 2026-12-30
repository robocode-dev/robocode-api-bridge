package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for EVT-027: a robot whose onRoundEnded makes a blocking call plays the next round. A robot that
 * is cut off from the server starts and ends no more rounds.
 */
class RoundEndTurnConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.RoundEndTurnProbe";
    private static final String ENEMY = "sample.SittingDuck";
    private static final Path SOURCE = ConformanceHarness.repoRoot()
            .resolve("compat-test/conformance-robots/conformance/probes/RoundEndTurnProbe.java");

    @Test
    @DisplayName("EVT-027 positive: a robot that turns in onRoundEnded plays every round")
    void testEVT027_IntegrationPositive_ABlockingCallInOnRoundEndedDoesNotEndTheBattle() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            assertTrue(configuredRounds() > 1, "one round does not show that the robot plays the next one");
            for (int round = 0; round < configuredRounds(); round++) {
                for (String line : new String[] {"RoundEndTurn:started=" + round + ";", "RoundEndTurn:ended=" + round + ";"}) {
                    assertTrue(outcome.anyConsoleContains(line),
                            () -> "no " + line + " on " + engine + " (" + outcome.summary() + ")");
                }
            }
        });
    }

    @Test
    @DisplayName("EVT-027 negative: no round starts or ends twice for a robot that turns in onRoundEnded")
    void testEVT027_IntegrationNegative_NoRoundIsReportedTwice() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            for (int round = 0; round < configuredRounds(); round++) {
                for (String line : new String[] {"RoundEndTurn:started=" + round + ";", "RoundEndTurn:ended=" + round + ";"}) {
                    int seen = outcome.countsOf(line).stream().mapToInt(Integer::intValue).sum();
                    assertTrue(seen <= 1, () -> line + " " + seen + " times on " + engine);
                }
            }
        });
    }
}
