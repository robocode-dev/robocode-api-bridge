package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for ROUTE-028: the first shot of a round comes in the same turn on both engines. */
class FirstShotConformanceTest extends ConformanceTestBase {

    /** The gun starts with a heat of 3 and cools by 0.1 in each turn. */
    private static final int READY = 30;

    private static final Pattern HEAT = Pattern.compile("FirstShot heat (\\d+)=([\\d.E-]+);");
    private static final Pattern SHOT = Pattern.compile("FirstShot (waited|asked)=(\\d+);");

    @Test
    @DisplayName("ROUTE-028 positive: a robot reads a heat of 3 at first, and can fire when 30 turns have passed")
    void testROUTE028_IntegrationPositive_TheFirstShotComesWhenTheGunHasCooled() {
        onBothEngines((console, engine) -> {
            Matcher heat = HEAT.matcher(console);
            int reports = 0;
            for (; heat.find(); reports++) {
                assertEquals(Math.max(0, 3 - .1 * Integer.parseInt(heat.group(1))), Double.parseDouble(heat.group(2)), 1e-6,
                        heat.group() + " on " + engine);
            }
            assertTrue(reports >= READY, "too few reports on " + engine);
            assertTrue(console.contains("FirstShot heat 0=3.0;"), "no report of the first turn on " + engine);
            for (String way : List.of("waited", "asked")) {
                assertTrue(console.contains("FirstShot " + way + "=" + READY + ";"), way + " on " + engine);
            }
        });
    }

    @Test
    @DisplayName("ROUTE-028 negative: no round has a shot before that")
    void testROUTE028_IntegrationNegative_NoShotComesEarlier() {
        onBothEngines((console, engine) -> {
            Matcher shot = SHOT.matcher(console);
            assertTrue(shot.find(), "no shot on " + engine);
            do {
                assertTrue(Integer.parseInt(shot.group(2)) >= READY, shot.group() + " on " + engine);
            } while (shot.find());
        });
    }

    private void onBothEngines(BiConsumer<String, Engine> assertion) {
        assertOnBothEngines("conformance.probes.FirstShotProbe", ConformanceHarness.repoRoot().resolve(Path.of(
                "compat-test", "conformance-robots", "conformance", "probes", "FirstShotProbe.java")), "sample.SittingDuck",
                (outcome, engine) -> assertion.accept(String.join("\n", outcome.consoles()), engine));
    }
}
