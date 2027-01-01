package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-021 — a newer scan ends an interruptible scan handler at its blocking call. */
class InterruptedScanConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.InterruptedScanProbe";
    private static final String ENEMY = "sample.SittingDuck";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "InterruptedScanProbe.java"));
    /** A scan can be missed, so that a handler comes to its end undisturbed, or is cut short by the end of the round. */
    private static final double ALLOWED = 0.1;

    @Test
    @DisplayName("EVT-021: a newer scan interrupts a handler that called setInterruptible(true) or scan()")
    void testEVT021_IntegrationPositive_ANewerScanInterruptsTheHandler() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            for (String kind : new String[] {"Interruptible", "Rescan"}) {
                double share = interruptedShare(outcome, kind);
                assertTrue(share >= 1 - ALLOWED, () -> kind + " handlers interrupted on " + engine + ": " + share
                        + " (" + outcome.summary() + ")");
            }
        });
    }

    @Test
    @DisplayName("EVT-021 negative: a handler that did neither comes to its end")
    void testEVT021_IntegrationNegative_AnOrdinaryHandlerIsNotInterrupted() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            double share = interruptedShare(outcome, "Ordinary");
            assertTrue(share <= ALLOWED, () -> "ordinary handlers interrupted on " + engine + ": " + share
                    + " (" + outcome.summary() + ")");
        });
    }

    private static double interruptedShare(BattleOutcome outcome, String kind) {
        var report = Pattern.compile("Interrupted" + kind + ":(\\d+)/(\\d+)");
        int interrupted = 0;
        int begun = 0;
        for (String console : outcome.consoles()) {
            var match = report.matcher(console);
            while (match.find()) {
                interrupted += Integer.parseInt(match.group(1));
                begun += Integer.parseInt(match.group(2));
            }
        }
        assertTrue(begun > 0, () -> "the probe reported no " + kind + " handler (" + outcome.summary() + ")");
        return (double) interrupted / begun;
    }
}
