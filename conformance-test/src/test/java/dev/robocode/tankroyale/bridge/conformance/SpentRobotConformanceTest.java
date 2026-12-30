package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-026: what a robot is told when a round ends because no robot has energy left. */
class SpentRobotConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.SpentRobotProbe";
    private static final String ENEMY = "sample.SittingDuck";
    private static final Path SOURCE = ConformanceHarness.repoRoot()
            .resolve("compat-test/conformance-robots/conformance/probes/SpentRobotProbe.java");
    private static final Pattern TOLD = Pattern.compile("Spent:round=(\\d+):(?:t=\\d+:)?(\\w+)");

    @Test
    @DisplayName("EVT-026 positive: every robot dies when none has energy left, and plays the next round")
    void testEVT026_IntegrationPositive_EveryRobotDiesWhenAllAreSpent() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            int rounds = configuredRounds();
            assertTrue(rounds > 1, "one round does not show that the robot plays the next one");
            // Classic leaves out what the robot is told at the end of the first round
            for (int round = engine == Engine.CLASSIC ? 1 : 0; round < rounds; round++) {
                assertEquals(List.of("started", "roundEnded", "death"), told(outcome, round),
                        "round " + round + " on " + engine + " (" + outcome.summary() + ")");
            }
        });
    }

    @Test
    @DisplayName("EVT-026 negative: nobody wins when none has energy left, and a dead robot cannot turn")
    void testEVT026_IntegrationNegative_NobodyWinsWhenAllAreSpent() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            for (int round = 0; round < configuredRounds(); round++) {
                List<String> told = told(outcome, round);
                assertTrue(told.contains("started"), "the robot did not start round " + round + " on " + engine);
                assertTrue(!told.contains("win") && !told.contains("turnedAfterDeath"),
                        "round " + round + " on " + engine + ": " + told);
            }
        });
    }

    private static List<String> told(BattleOutcome outcome, int round) {
        List<String> told = new ArrayList<>();
        for (String console : outcome.consoles()) {
            Matcher matcher = TOLD.matcher(console);
            while (matcher.find()) {
                if (Integer.parseInt(matcher.group(1)) == round) told.add(matcher.group(2));
            }
        }
        return told;
    }
}
