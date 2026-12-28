package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for ROUTE-019 — the gun is ready again after as many turns as on Classic. */
class GunCoolingConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.GunCoolingProbe";
    private static final String ENEMY = "sample.SittingDuck";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "GunCoolingProbe.java"));
    /** The turns from a shot of power 1, 2 and 3 to the next, on Classic with a cooling rate of 0.1. */
    private static final int[] TURNS = {13, 14, 16};

    @Test
    @DisplayName("ROUTE-019: the gun is ready after Classic's number of turns, or one more on a server up to 1.7.0")
    void testROUTE019_IntegrationPositive_TheGunIsReadyAfterClassicsTurns() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            int late = turnsLate(outcome, engine);
            for (int power = 1; power <= 3; power++) {
                String interval = "ShotInterval:" + power + "=" + (TURNS[power - 1] + late);
                assertTrue(outcome.anyConsoleContains(interval),
                        () -> interval + " is missing on " + engine + " (" + outcome.summary() + ")");
            }
        });
    }

    @Test
    @DisplayName("ROUTE-019 negative: the gun is never ready before that")
    void testROUTE019_IntegrationNegative_TheGunIsNotReadyEarlier() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            int late = turnsLate(outcome, engine);
            for (int power = 1; power <= 3; power++) {
                String interval = "ShotInterval:" + power + "=" + (TURNS[power - 1] + late - 1);
                assertFalse(outcome.anyConsoleContains(interval), () -> interval + " on " + engine);
            }
            assertEquals(0, outcome.errors().size(), () -> "errors on " + engine + ": " + outcome.errors());
        });
    }

    private static int turnsLate(BattleOutcome outcome, Engine engine) {
        return engine == Engine.BRIDGE && outcome.runnerAtMost(1, 7, 0) ? 1 : 0;
    }
}
