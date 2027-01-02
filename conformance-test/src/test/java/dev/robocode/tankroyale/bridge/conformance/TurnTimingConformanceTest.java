package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for ROUTE-026 and EVT-038: calls take as many turns on both engines, also in a handler. */
class TurnTimingConformanceTest extends ConformanceTestBase {

    private static final Pattern CALL = Pattern.compile("TurnCount (\\S[^=;]*)=(\\d+);");
    private static final Pattern HANDLERS =
            Pattern.compile("HandlerTurn handlers=(\\d+) withoutTurn=(\\d+) oldest=(\\d+);");

    private static Path source(String probe) {
        return ConformanceHarness.repoRoot().resolve(Path.of(
                "compat-test", "conformance-robots", "conformance", "probes", probe + ".java"));
    }

    @Test
    @DisplayName("ROUTE-026 positive: every blocking call takes as many turns on both engines")
    void testROUTE026_IntegrationPositive_BlockingCallsTakeAsManyTurns() {
        Map<Engine, Map<String, Integer>> turns = turnsOfTheCalls();
        assertEquals(turns.get(Engine.CLASSIC), turns.get(Engine.BRIDGE));
    }

    @Test
    @DisplayName("ROUTE-026 negative: a move and a turn that fit in one turn take no second one, on either engine")
    void testROUTE026_IntegrationNegative_AShortCallTakesOneTurn() {
        turnsOfTheCalls().forEach((engine, calls) -> {
            for (String call : List.of("ahead 1.0", "back 1.0", "body 10.0", "gun 10.0", "radar 45.0")) {
                assertEquals(1, calls.get(call), call + " on " + engine);
            }
        });
    }

    /**
     * The median of the rounds. A robot that is late for a turn can count a turn too many, or, when it is held up after
     * it has read the time, one or more too few.
     */
    private Map<Engine, Map<String, Integer>> turnsOfTheCalls() {
        Map<Engine, Map<String, Integer>> turns = new EnumMap<>(Engine.class);
        assertOnBothEnginesPlaced("conformance.probes.TurnCountProbe", source("TurnCountProbe"), "sample.SittingDuck",
                "400,300,0;60,60,0", (outcome, engine) -> {
            String console = String.join("\n", outcome.consoles());
            assertTrue(console.contains("TurnCount done;"), "the probe did not finish on " + engine + ": " + outcome.summary());
            Map<String, List<Integer>> rounds = new TreeMap<>();
            for (Matcher call = CALL.matcher(console); call.find(); ) {
                rounds.computeIfAbsent(call.group(1), name -> new ArrayList<>()).add(Integer.parseInt(call.group(2)));
            }
            Map<String, Integer> medians = new TreeMap<>();
            rounds.forEach((name, counts) -> {
                counts.sort(null);
                medians.put(name, counts.get(counts.size() / 2));
            });
            turns.put(engine, medians);
        });
        return turns;
    }

    @Test
    @DisplayName("EVT-038 positive: a handler that asks for a turn gets it before the next one begins, on both engines")
    void testEVT038_IntegrationPositive_AHandlerGetsItsTurn() {
        assertOfTheHandlers((report, engine) ->
                assertEquals("0", report.group(2), "handlers that began in the turn the one before gave up on " + engine));
    }

    @Test
    @DisplayName("EVT-038 negative: no scan the robot gets is two turns old, on either engine")
    void testEVT038_IntegrationNegative_NoScanIsTwoTurnsOld() {
        assertOfTheHandlers((report, engine) ->
                assertEquals("1", report.group(3), "the age of the oldest scan on " + engine));
    }

    private void assertOfTheHandlers(BiConsumer<Matcher, Engine> assertion) {
        assertOnBothEnginesPlaced("conformance.probes.HandlerTurnProbe", source("HandlerTurnProbe"), "sample.SittingDuck",
                "400,300,0;600,300,0", (outcome, engine) -> {
            Matcher report = HANDLERS.matcher(String.join("\n", outcome.consoles()));
            assertTrue(report.find(), "no report on " + engine + ": " + outcome.summary());
            do {
                assertTrue(Integer.parseInt(report.group(1)) > 50, "too few scans on " + engine + ": " + report.group());
                assertion.accept(report, engine);
            } while (report.find());
        });
    }
}
