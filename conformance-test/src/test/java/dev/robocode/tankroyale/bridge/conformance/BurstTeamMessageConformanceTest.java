package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** One teammate sends three messages in a turn. The handler of the first lists, clears or outlives the others. */
class BurstTeamMessageConformanceTest extends ConformanceTestBase {

    /** The receiver's account of each burst: the messages in order, {@code +} for a pending one, and the turns a blocking handler took. */
    private static final List<String> BURSTS = List.of(
            " list1+list2+list3. list2 list3",
            " clear1.",
            " short1 took 1. short2 short3",
            " long1 took 3.");

    @Test
    void testTEAM002_IntegrationPositive_EachMessageOfOneTurnIsQueuedOnItsOwn() {
        Path source = ConformanceHarness.repoRoot().resolve(Path.of(
                "compat-test", "conformance-robots", "conformance", "burstteams"));
        assertOnBothEnginesTeam("conformance.burstteams.BurstTeam", source, (outcome, engine) -> {
            assertFalse(outcome.anyConsoleContains("BurstError:"), () -> "a message could not be sent on " + engine);
            assumeFalse(outcome.anyConsoleContains("BurstSkipped:"),
                    "a skipped turn changes what is pending on either engine");
            for (String burst : BURSTS) {
                assertEquals(2 * configuredRounds(), outcome.consoles().stream()
                                .flatMap(String::lines).filter(line -> line.trim().equals("Burst:" + burst)).count(),
                        () -> "expected '" + burst + "' on " + engine + " (" + outcome.summary() + "): "
                                + outcome.consoles().stream().flatMap(String::lines)
                                .filter(line -> line.contains("Burst")).collect(Collectors.toList()));
            }
        });
    }
}
