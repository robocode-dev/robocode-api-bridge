package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for ROUTE-022: a robot that stops, moves while stopped and resumes goes as far on both engines. */
class StopConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.StopProbe";
    private static final String ENEMY = "sample.SittingDuck";
    private static final String START_POSITIONS = "300,150,0;650,450,0";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "StopProbe.java"));
    private static final Pattern REPORT = Pattern.compile(
            "StopProbe round=(\\d+) first=(\\d+) turned=(-?\\d+) whileStopped=(\\d+) resumed=(\\d+)");
    /** Tank Royale up to 1.7.0 brakes a little differently, so a move can end some units off. */
    private static final int TOLERANCE = 8;

    @Test
    @DisplayName("ROUTE-022 positive: a stopped robot moves and turns, and goes on with what a later stop saved")
    void testROUTE022_IntegrationPositive_AStoppedRobotMovesAndResumes() {
        assertReports((round, first, turned, whileStopped, resumed, message) -> {
            assertEquals(90, turned, message);
            assertEquals(50, whileStopped, TOLERANCE, message);
            assertEquals(60, resumed, TOLERANCE, message);
        });
    }

    @Test
    @DisplayName("ROUTE-022 negative: the first stop of a round saves nothing, so only an earlier round's order comes back")
    void testROUTE022_IntegrationNegative_TheFirstStopOfARoundSavesNothing() {
        assertReports((round, first, turned, whileStopped, resumed, message) -> {
            if (round == 0) {
                assertTrue(first < 20, message);
            } else {
                assertEquals(60, first, TOLERANCE, message);
            }
        });
    }

    private void assertReports(Check check) {
        assertOnBothEnginesPlaced(ROBOT, SOURCE, ENEMY, START_POSITIONS, (outcome, engine) -> {
            Matcher report = REPORT.matcher(String.join("\n", outcome.consoles()));
            boolean firstRound = false;
            boolean laterRound = false;
            while (report.find()) {
                firstRound |= number(report, 1) == 0;
                laterRound |= number(report, 1) > 0;
                check.accept(number(report, 1), number(report, 2), number(report, 3), number(report, 4),
                        number(report, 5), report.group() + " on " + engine);
            }
            assertTrue(firstRound && laterRound, "no undisturbed first and later round on " + engine + " (" + outcome.summary() + "): "
                    + outcome.consoles());
        });
    }

    private static int number(Matcher report, int group) {
        return Integer.parseInt(report.group(group));
    }

    private interface Check {
        void accept(int round, int first, int turned, int whileStopped, int resumed, String message);
    }
}
