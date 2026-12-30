package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for EVT-027 (single-direction): a robot whose onRoundEnded makes a blocking call plays the next
 * round. A robot that is cut off from the server starts and ends no more rounds, so the missing line is the fault.
 */
class RoundEndTurnConformanceTest extends ConformanceTestBase {

    private static final Path SOURCE = ConformanceHarness.repoRoot()
            .resolve("compat-test/conformance-robots/conformance/probes/RoundEndTurnProbe.java");

    @Test
    @DisplayName("EVT-027 positive: a robot that turns in onRoundEnded plays every round")
    void testEVT027_IntegrationPositive_ABlockingCallInOnRoundEndedDoesNotEndTheBattle() {
        assertOnBothEngines("conformance.probes.RoundEndTurnProbe", SOURCE, "sample.SittingDuck", (outcome, engine) -> {
            assertTrue(configuredRounds() > 1, "one round does not show that the robot plays the next one");
            for (int round = 0; round < configuredRounds(); round++) {
                for (String line : new String[] {"RoundEndTurn:started=" + round, "RoundEndTurn:ended=" + round}) {
                    assertTrue(outcome.anyConsoleContains(line),
                            () -> "no " + line + " on " + engine + " (" + outcome.summary() + ")");
                }
            }
        });
    }
}
