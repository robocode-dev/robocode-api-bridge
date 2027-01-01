package conformance.stallteams;

import robocode.SkippedTurnEvent;
import robocode.TeamRobot;
import java.io.IOException;

/**
 * Sends one numbered message every turn from turn 30 to turn 79, then, on its first turn from 84 on, an end
 * marker with the count sent. The turns between keep the marker from overtaking the last message when the sender is
 * late (AN-753), and a sender that is late for turn 84 still ends the round's report.
 * It starts after the round's first turns, where a cold sender can be late, and Classic then loses or
 * repeats the late turn's messages; the probe measures a late receiver only. Because Classic can still do so
 * later in a round (AN-726), the end marker also carries how many of the window's turns the sender was late for.
 */
public class StallSender extends TeamRobot {
    private int lateInWindow;

    @Override
    public void run() {
        int seq = 0;
        boolean ended = false;
        while (true) {
            long time = getTime();
            try {
                if (time >= 30 && time < 80) {
                    broadcastMessage("seq:" + seq++ + "@" + time);
                } else if (time >= 84 && !ended) {
                    broadcastMessage("end:" + seq + "@" + time + "@late=" + lateInWindow);
                    ended = true;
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
        if (turn >= 30 && turn <= 84) lateInWindow++;
    }
}
