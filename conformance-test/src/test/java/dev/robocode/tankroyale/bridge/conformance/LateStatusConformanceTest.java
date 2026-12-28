package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-020: the time and the statuses while a newer scan waits for a blocking scan handler. */
class LateStatusConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.LateStatusProbe";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "LateStatusProbe.java"));
    private static final Pattern REPORT = Pattern.compile(
            "LateStatus calls=(\\d+) stoodStill=(\\d+) time=(\\d+) statuses=(\\d+) skipped=(\\d+)");

    @Test
    @DisplayName("EVT-020 positive: every turn gives a status, also when an older scan waits before it")
    void testEVT020_IntegrationPositive_EveryTurnGivesAStatus() {
        assertOnBothEngines(ROBOT, SOURCE, (outcome, engine) -> {
            for (int[] report : reports(outcome, engine)) {
                // Turns 0 to the present one, of which the queue can hold back the last two
                int missing = report[2] + 1 - report[3];
                assertTrue(missing <= 2 + report[4],
                        () -> missing + " turns gave no status on " + engine + " (" + outcome.summary() + ")");
            }
        });
    }

    @Test
    @DisplayName("EVT-020 negative: the time does not stand still over a blocking call in a handler")
    void testEVT020_IntegrationNegative_TheTimeDoesNotStandStill() {
        assertOnBothEngines(ROBOT, SOURCE, (outcome, engine) -> {
            for (int[] report : reports(outcome, engine)) {
                assertTrue(report[0] > 50, () -> "too few blocking calls to tell on " + engine);
                assertEquals(0, report[1], () -> "calls without the time moving on " + engine);
            }
        });
    }

    private static List<int[]> reports(BattleOutcome outcome, Engine engine) {
        List<int[]> reports = new ArrayList<>();
        for (String console : outcome.consoles()) {
            var matcher = REPORT.matcher(console);
            while (matcher.find()) {
                int[] report = new int[matcher.groupCount()];
                for (int i = 0; i < report.length; i++) report[i] = Integer.parseInt(matcher.group(i + 1));
                reports.add(report);
            }
        }
        assertFalse(reports.isEmpty(), () -> "the probe reported nothing on " + engine + " (" + outcome.summary() + ")");
        return reports;
    }
}
