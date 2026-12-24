package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One teammate sends three messages in a turn. The handler of the first lists, clears or outlives the others. */
class BurstTeamMessageConformanceTest extends ConformanceTestBase {

    /** The receiver's account of each burst: the messages in order, {@code +} for a pending one, and the turns a blocking handler took. */
    private static final List<String> BURSTS = List.of(
            " list1+list2+list3. list2 list3",
            " clear1.",
            " short1 took 1. short2 short3",
            " two1 took 2.",
            " long1 took 3.");

    @Test
    void testTEAM002_IntegrationPositive_EachMessageOfOneTurnIsQueuedOnItsOwn() {
        Path source = ConformanceHarness.repoRoot().resolve(Path.of(
                "compat-test", "conformance-robots", "conformance", "burstteams"));
        assertOnBothEnginesTeam("conformance.burstteams.BurstTeam", source, (outcome, engine) -> {
            assertFalse(outcome.anyConsoleContains("BurstError:"), () -> "a message could not be sent on " + engine);
            List<String> accounts = outcome.consoles().stream().flatMap(String::lines).map(String::strip)
                    .filter(line -> line.startsWith("Burst")).collect(Collectors.toList());
            assertEquals(List.of(), accounts.stream().filter(line -> line.startsWith("Burst:"))
                            .filter(line -> !BURSTS.contains(line.substring("Burst:".length()))).collect(Collectors.toList()),
                    () -> "accounts Classic does not give on " + engine + " (" + outcome.summary() + ")");
            // A skipped turn can disturb a burst or, when the sender is late, lose it on the way
            boolean skipped = outcome.anyConsoleContains("BurstSkipped:");
            for (String burst : BURSTS) {
                long count = accounts.stream().filter(("Burst:" + burst)::equals).count();
                long sent = 2L * configuredRounds();
                assertTrue(count == sent || skipped && count > 0 && count < sent,
                        () -> "'" + burst + "' came " + count + " times on " + engine + " (" + outcome.summary() + "): " + accounts);
            }
        });
    }
}
