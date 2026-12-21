package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A team robot that stalls for several turns still receives every message its teammate sent
 * meanwhile, as Classic Robocode delivers them (AN-725). Tank Royale's Bot API discards events
 * more than two turns old, so without the bridge holding its team messages the receiver misses
 * the messages of the first stalled turns.
 *
 * <p>Classic itself can lose or repeat a message when the sender is late for a turn (AN-726). The receiver
 * reports such a round as StallSenderLate when the sender could count its late turn, but the sender cannot
 * count one that falls just after its end marker, and Classic has also, once, left a receiver without any
 * report for a round, for a reason not determined. Classic is the reference here rather than the subject, so
 * on Classic the test requires only that at least one round was complete; on the bridge every round must be
 * reported complete, with no loss, repeat or late-sender round, by a receiver that fell at least three turns
 * behind.
 *
 * <p>One exception on the bridge is a known Tank Royale fault: servers 1.5.0 and older drop the messages of a
 * sender that is late for a turn (AN-723, the deviation register's {@code tank-royale-team-message-lost-on-late-turn}),
 * which a loaded machine triggers (AN-738). With such a runner a late-sender round that only lost messages is
 * tolerated, as long as at least one round was complete. A late-sender round that repeated a message, or received
 * every message but out of order, is still a failure, and with a newer or unknown runner every late-sender round is.
 * The same fault can take the sender's end marker, so the receiver never reports the round (AN-739). With such a
 * runner a missing report is tolerated in a round for which a sender reported being late after its end marker.
 */
class StalledReceiverTeamMessageConformanceTest extends ConformanceTestBase {

    /** Short enough that the receiver's 60 ms stall spans many Tank Royale turns. */
    private static final int TANK_ROYALE_TURN_TIMEOUT_MICROS = 5_000;
    private static final Pattern SKIPPED = Pattern.compile("StallOk:round=\\d+:received=\\d+:sent=\\d+:skipped=(\\d+)");
    private static final Pattern LATE_AFTER_END = Pattern.compile("StallSenderLateAfterEnd:round=(\\d+)");
    private static final Pattern REPORT_ROUND = Pattern.compile("Stall(?:Ok|SenderLate|Lost):round=(\\d+)");
    private static final Pattern SENDER_LATE = Pattern.compile("StallSenderLate:round=\\d+:received=(\\d+):sent=(\\d+)");

    @Test
    void testTEAM002_IntegrationPositive_StalledReceiverGetsEveryMessage() {
        Path source = ConformanceHarness.repoRoot().resolve(Path.of(
                "compat-test", "conformance-robots", "conformance", "stallteams"));
        assertOnBothEnginesTeam("conformance.stallteams.StallTeam", source, TANK_ROYALE_TURN_TIMEOUT_MICROS,
                (outcome, engine) -> {
                    int complete = outcome.countOf("StallOk:");
                    int senderLate = outcome.countOf("StallSenderLate:");
                    if (engine == Engine.BRIDGE) {
                        assertFalse(outcome.anyConsoleContains("StallLost:"),
                                () -> "a stalled receiver missed team messages on " + engine + " ("
                                        + outcome.summary() + "): " + markers(outcome, "Stall"));
                        int knownServerLoss = knownServerLossRounds(outcome);
                        assertEquals(knownServerLoss, senderLate,
                                () -> "a late sender's message was lost, repeated or reordered on Tank Royale "
                                        + outcome.runnerVersion() + ": " + markers(outcome, "Stall"));
                        assertTrue(complete > 0,
                                () -> "no round was complete on " + engine + ", so the probe proved nothing: "
                                        + markers(outcome, "Stall"));
                        // Both teams hold a receiver, and each reports once per round.
                        int lostEndMarkers = knownLostEndMarkers(outcome);
                        assertEquals(2 * configuredRounds(), complete + knownServerLoss + lostEndMarkers,
                                () -> "a receiver did not report on " + engine + ": " + markers(outcome, "Stall"));
                    } else {
                        assertTrue(complete > 0,
                                () -> "Classic was never complete, so the reference proved nothing: "
                                        + markers(outcome, "Stall"));
                    }
                    // On Tank Royale the probe proves nothing unless the receiver fell further behind than the
                    // Bot API's two turns. Classic, the reference, skips a varying number of turns for the same stall.
                    if (engine == Engine.BRIDGE) {
                        for (String line : markers(outcome, "StallOk:")) {
                            Matcher matcher = SKIPPED.matcher(line);
                            assertTrue(matcher.find() && Integer.parseInt(matcher.group(1)) >= 3,
                                    () -> "the receiver skipped fewer than three turns on " + engine + ": " + line);
                        }
                    }
                });
    }

    /**
     * The late-sender rounds explained by Tank Royale 1.5.0 and older dropping a late sender's messages: only
     * with such a runner, and only rounds that received fewer messages than were sent.
     */
    private static int knownServerLossRounds(BattleOutcome outcome) {
        if (!outcome.runnerAtMost(1, 5, 0)) return 0;
        int rounds = 0;
        for (String line : markers(outcome, "StallSenderLate:")) {
            Matcher matcher = SENDER_LATE.matcher(line);
            if (matcher.find() && Integer.parseInt(matcher.group(1)) < Integer.parseInt(matcher.group(2))) rounds++;
        }
        return rounds;
    }

    /**
     * The missing receiver reports explained by Tank Royale 1.5.0 and older dropping a late sender's end marker:
     * only with such a runner, and in each round no more than the senders that reported being late after it.
     */
    private static int knownLostEndMarkers(BattleOutcome outcome) {
        if (!outcome.runnerAtMost(1, 5, 0)) return 0;
        int[] reports = new int[configuredRounds()];
        int[] lateAfterEnd = new int[configuredRounds()];
        countPerRound(markers(outcome, "StallSenderLateAfterEnd:"), LATE_AFTER_END, lateAfterEnd);
        countPerRound(markers(outcome, "Stall"), REPORT_ROUND, reports);
        int explained = 0;
        for (int round = 0; round < reports.length; round++) {
            explained += Math.min(Math.max(0, 2 - reports[round]), lateAfterEnd[round]);
        }
        return explained;
    }

    private static void countPerRound(List<String> lines, Pattern pattern, int[] counts) {
        for (String line : lines) {
            Matcher matcher = pattern.matcher(line);
            if (matcher.find()) {
                int round = Integer.parseInt(matcher.group(1));
                if (round < counts.length) counts[round]++;
            }
        }
    }

    private static List<String> markers(BattleOutcome outcome, String marker) {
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
