package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;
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
        Map<Engine, Map<String, Integer>> turns = new EnumMap<>(Engine.class);
        assertOnBothEnginesPlaced("conformance.probes.TurnCountProbe", source("TurnCountProbe"), "sample.SittingDuck",
                "400,300,0;60,60,0", (outcome, engine) -> {
            String console = String.join("\n", outcome.consoles());
            assertTrue(console.contains("TurnCount done;"), "the probe did not finish on " + engine + ": " + outcome.summary());
            // A robot that misses a turn takes one more, so the fewest turns of the rounds count.
            Map<String, Integer> fewest = turns.computeIfAbsent(engine, key -> new TreeMap<>());
            for (Matcher call = CALL.matcher(console); call.find(); ) {
                fewest.merge(call.group(1), Integer.parseInt(call.group(2)), Math::min);
            }
        });
        assertEquals(turns.get(Engine.CLASSIC), turns.get(Engine.BRIDGE));
    }

    @Test
    @DisplayName("EVT-038 negative: no handler takes its turn for nothing, and no scan is two turns old, on either engine")
    void testEVT038_IntegrationNegative_NoTurnIsLostAndNoScanIsTwoTurnsOld() {
        assertOnBothEnginesPlaced("conformance.probes.HandlerTurnProbe", source("HandlerTurnProbe"), "sample.SittingDuck",
                "400,300,0;600,300,0", (outcome, engine) -> {
            Matcher report = HANDLERS.matcher(String.join("\n", outcome.consoles()));
            assertTrue(report.find(), "no report on " + engine + ": " + outcome.summary());
            do {
                assertTrue(Integer.parseInt(report.group(1)) > 50, "too few scans on " + engine + ": " + report.group());
                assertEquals("0", report.group(2), "handlers that began in the turn the one before gave up on " + engine);
                assertEquals("1", report.group(3), "the age of the oldest scan on " + engine);
            } while (report.find());
        });
    }
}
