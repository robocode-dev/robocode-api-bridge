package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-023: the order of a turn's events when a robot has changed their priorities. */
class EventOrderConformanceTest extends ConformanceTestBase {

    private static final String ORDER_ROBOT = "conformance.probes.EventOrderProbe";
    private static final String LOOP_ROBOT = "conformance.probes.OwnEventLoopProbe";
    private static final String ENEMY = "sample.Crazy";
    private static final Pattern ORDER = Pattern.compile("Order:round=(\\d+):turns=(\\d+):([\\w ]+)");
    private static final Pattern LOOP = Pattern.compile("OwnLoop:turns=(\\d+):scans=(\\d+):inside=(\\d+)");

    /** What EventOrderProbe sets in the first round, which both engines keep for the rounds after it. */
    private static final Map<String, Integer> PRIORITIES = Map.ofEntries(
            Map.entry("status", 99), Map.entry("hitWall", 98), Map.entry("scan", 90), Map.entry("hitByBullet", 85),
            Map.entry("bulletHitBullet", 55), Map.entry("bulletHit", 13), Map.entry("bulletMissed", 0),
            Map.entry("own99", 99), Map.entry("own80", 80), Map.entry("own50", 50), Map.entry("own11", 11),
            Map.entry("own1", 1), Map.entry("own0", 0));

    @Test
    @DisplayName("EVT-023 positive: a turn's events come by priority, in every round")
    void testEVT023_IntegrationPositive_EventsComeByPriority() {
        assertOnBothEngines(ORDER_ROBOT, source("EventOrderProbe"), ENEMY, (outcome, engine) -> {
            Set<String> seen = new HashSet<>();
            Set<String> rounds = new HashSet<>();
            for (Matcher report : reports(ORDER, outcome, engine)) {
                rounds.add(report.group(1));
                List<String> events = List.of(report.group(3).trim().split(" "));
                seen.addAll(events);
                for (int i = 1; i < events.size(); i++) {
                    String before = events.get(i - 1);
                    String after = events.get(i);
                    int difference = PRIORITIES.get(before) - PRIORITIES.get(after);
                    assertTrue(difference > 0 || difference == 0 && !before.startsWith("own"),
                            () -> before + " came before " + after + " on " + engine + ": " + events);
                }
            }
            assertTrue(seen.containsAll(List.of("status", "scan", "bulletHit", "bulletMissed",
                    "own99", "own80", "own50", "own11", "own1", "own0")), () -> "too few events on " + engine + ": " + seen);
            assertTrue(rounds.size() > 1, () -> "only the rounds " + rounds + " on " + engine);
        });
    }

    @Test
    @DisplayName("EVT-023 negative: a custom event of priority 0 does not keep scans away while the robot acts in it")
    void testEVT023_IntegrationNegative_TheLowestPriorityDoesNotKeepScansAway() {
        assertOnBothEngines(LOOP_ROBOT, source("OwnEventLoopProbe"), ENEMY, (outcome, engine) -> {
            for (Matcher report : reports(LOOP, outcome, engine)) {
                int turns = Integer.parseInt(report.group(1));
                int scans = Integer.parseInt(report.group(2));
                int inside = Integer.parseInt(report.group(3));
                assertTrue(turns > 100, () -> "the robot acted in only " + turns + " turns on " + engine);
                // The radar goes round in 8 turns
                assertTrue(inside > turns / 20, () -> "only " + inside + " scans in " + turns + " turns on " + engine);
                assertTrue(inside > scans * 0.9, () -> "only " + inside + " of " + scans + " scans came inside on " + engine);
            }
        });
    }

    private static List<Matcher> reports(Pattern pattern, BattleOutcome outcome, Engine engine) {
        List<Matcher> reports = new ArrayList<>();
        for (String console : outcome.consoles()) {
            for (String line : console.split("\\R")) {
                Matcher matcher = pattern.matcher(line);
                if (matcher.find()) reports.add(matcher);
            }
        }
        assertFalse(reports.isEmpty(), () -> "the probe reported nothing on " + engine + " (" + outcome.summary() + ")");
        return reports;
    }

    private static Path source(String probe) {
        return ConformanceHarness.repoRoot().resolve(Path.of(
                "compat-test", "conformance-robots", "conformance", "probes", probe + ".java"));
    }
}
