package conformance.stallteams;

import robocode.SkippedTurnEvent;
import robocode.TeamRobot;
import java.io.IOException;

/**
 * Sends one numbered message every turn from turn 30 to turn 79, then, on its first turn from 80 on, an end
 * marker with the count sent, so a sender that is itself late for turn 80 still ends the round's report.
 * It starts after the round's first turns, where a cold sender can be late, and Classic then loses or
 * repeats the late turn's messages; the probe measures a late receiver only. Because Classic can still do so
 * later in a round (AN-726), the end marker also carries how many of the window's turns the sender was late for.
 * A late turn that carries the end marker or follows it could lose the marker itself on Tank Royale 1.5.0 and
 * older (AN-739), and the marker cannot count it, so the sender then prints StallSenderLateAfterEnd for the round.
 */
public class StallSender extends TeamRobot {
    private int lateInWindow;
    /** The Tank Royale turn whose intent carries the end marker, or -1 before it is sent. */
    private long endTurn = -1;
    private boolean reportedLateAfterEnd;

    @Override
    public void run() {
        int seq = 0;
        boolean ended = false;
        while (true) {
            long time = getTime();
            try {
                if (time >= 30 && time < 80) {
                    broadcastMessage("seq:" + seq++ + "@" + time);
                } else if (time >= 80 && !ended) {
                    broadcastMessage("end:" + seq + "@" + time + "@late=" + lateInWindow);
                    ended = true;
                    endTurn = time + 1;
                }
            } catch (IOException exception) {
                out.println("StallError:" + exception);
            }
            turnLeft(1);
        }
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent event) {
        long turn = event.getSkippedTurn();
        if (turn >= 30 && turn <= 80) lateInWindow++;
        if (endTurn >= 0 && turn >= endTurn && turn <= endTurn + 2 && !reportedLateAfterEnd) {
            reportedLateAfterEnd = true;
            out.println("StallSenderLateAfterEnd:round=" + getRoundNum() + ":turn=" + turn);
        }
    }
}
