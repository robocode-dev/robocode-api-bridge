package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.stream.Collectors.toList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-020: the time and the statuses while a newer scan waits for a blocking scan handler. */
class LateStatusConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.LateStatusProbe";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "LateStatusProbe.java"));
    private static final Pattern REPORT = Pattern.compile(
            "LateStatus calls=(\\d+) stoodStill=(\\d+) time=(\\d+) skipped=(\\d+) without=\\{([^}]*)}");

    /**
     * Bot API versions up to 1.7.0 can answer a turn twice after blocking calls in a handler. The second answer ends the
     * next turn before the robot has acted in it, so the robot never executes into that turn (AN-744). A few in a battle
     * are allowed for; before EVT-019 the bridge dropped the statuses of most turns.
     */
    private static final int TURNS_ENDED_EARLY = 5;

    @Test
    @DisplayName("EVT-020 positive: every turn gives a status, also when an older scan waits before it")
    void testEVT020_IntegrationPositive_EveryTurnGivesAStatus() {
        assertOnBothEngines(ROBOT, SOURCE, (outcome, engine) -> {
            for (Report report : reports(outcome, engine)) {
                // The queue can hold back the statuses of the last two turns, and a skip costs up to two
                List<Integer> lost = report.without.stream().filter(time -> time < report.time - 1).collect(toList());
                int allowed = 2 * report.skipped + (engine == Engine.BRIDGE ? TURNS_ENDED_EARLY : 0);
                assertTrue(lost.size() <= allowed, () -> "the turns " + lost + " gave no status on " + engine
                        + ", with " + report.skipped + " skipped turns (" + outcome.summary() + ")");
            }
        });
    }

    @Test
    @DisplayName("EVT-020 negative: the time does not stand still over a blocking call in a handler")
    void testEVT020_IntegrationNegative_TheTimeDoesNotStandStill() {
        assertOnBothEngines(ROBOT, SOURCE, (outcome, engine) -> {
            for (Report report : reports(outcome, engine)) {
                assertTrue(report.calls > 50, () -> "too few blocking calls to tell on " + engine);
                assertEquals(0, report.stoodStill, () -> "calls without the time moving on " + engine);
            }
        });
    }

    private static List<Report> reports(BattleOutcome outcome, Engine engine) {
        List<Report> reports = new ArrayList<>();
        for (String console : outcome.consoles()) {
            Matcher matcher = REPORT.matcher(console);
            while (matcher.find()) reports.add(new Report(matcher));
        }
        assertFalse(reports.isEmpty(), () -> "the probe reported nothing on " + engine + " (" + outcome.summary() + ")");
        return reports;
    }

    /** One robot's report from one round. */
    private static final class Report {
        final int calls;
        final int stoodStill;
        final int time;
        final int skipped;
        final List<Integer> without;

        Report(Matcher matcher) {
            calls = Integer.parseInt(matcher.group(1));
            stoodStill = Integer.parseInt(matcher.group(2));
            time = Integer.parseInt(matcher.group(3));
            skipped = Integer.parseInt(matcher.group(4));
            without = Pattern.compile("\\d+").matcher(matcher.group(5)).results()
                    .map(turn -> Integer.valueOf(turn.group())).collect(toList());
        }
    }
}
