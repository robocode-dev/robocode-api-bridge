package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class BlockingTeamMessageConformanceTest extends ConformanceTestBase {
    @Test
    void testTEAM002_IntegrationPositive_DeliversAtTheNextTurnDuringBlockingCalls() {
        Path source = ConformanceHarness.repoRoot().resolve(Path.of(
                "compat-test", "conformance-robots", "conformance", "blockingteams"));
        assertOnBothEnginesTeam("conformance.blockingteams.BlockingTeam", source, (outcome, engine) -> {
            assertFalse(outcome.anyConsoleContains("BlockingMessageError:"),
                    () -> "message order, sender or next-turn delivery differed on " + engine
                            + " (" + outcome.summary() + "): " + linesContaining(outcome, "BlockingMessageError:")
                            + " sender: " + linesContaining(outcome, "BlockingMoveEnd:")
                            + linesContaining(outcome, "BlockingHandlerSend:")
                            + " skipped: " + linesContaining(outcome, "BlockingSkipped:"));
            // A skipped turn delays a message on either engine, so a late delivery is accepted
            // only when the battle recorded one; otherwise lateness is a bridge fault.
            assertFalse(outcome.anyConsoleContains("BlockingMessageLate:")
                            && !outcome.anyConsoleContains("BlockingSkipped:"),
                    () -> "a message arrived late without a skipped turn on " + engine
                            + " (" + outcome.summary() + "): " + linesContaining(outcome, "BlockingMessageLate:"));
            for (String phase : new String[] {
                    "move", "handler-a", "handler-b", "body", "gun", "radar", "wait", "execute"}) {
                assertEquals(2 * configuredRounds(), outcome.countOf("BlockingMessageOk:" + phase + ":")
                                + outcome.countOf("BlockingMessageLate:" + phase + ":"),
                        () -> "missing delivery for " + phase + " on " + engine
                                + " (" + outcome.summary() + ")");
            }
        });
    }

    /** The probe's own marker lines, so a failure says which phase slipped and by how much. */
    private static List<String> linesContaining(BattleOutcome outcome, String marker) {
        List<String> lines = new ArrayList<>();
        for (String console : outcome.consoles()) {
            for (String line : console.split("\\R")) {
                if (line.contains(marker)) {
                    lines.add(line.trim());
                }
            }
        }
        return lines;
    }
}
