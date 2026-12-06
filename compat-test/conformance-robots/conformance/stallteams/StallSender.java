package conformance.stallteams;

import robocode.TeamRobot;
import java.io.IOException;

/**
 * Sends one numbered message every turn from turn 30 to turn 79, then, on its first turn from 80 on, an end
 * marker with the count sent, so a sender that is itself late for turn 80 still ends the round's report.
 * It starts after the round's first turns, where a cold sender can be late, and Classic then loses or
 * repeats the late turn's messages; the probe measures a late receiver only.
 */
public class StallSender extends TeamRobot {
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
                    broadcastMessage("end:" + seq + "@" + time);
                    ended = true;
                }
            } catch (IOException exception) {
                out.println("StallError:" + exception);
            }
            turnLeft(1);
        }
    }
}
