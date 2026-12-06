package conformance.stallteams;

import robocode.TeamRobot;
import java.io.IOException;

/**
 * Sends one numbered message every turn from turn 30 to turn 79, then an end marker with the count sent.
 * It starts after the round's first turns, where a cold sender can be late, and Classic then loses or
 * repeats the late turn's messages; the probe measures a late receiver only.
 */
public class StallSender extends TeamRobot {
    @Override
    public void run() {
        int seq = 0;
        while (true) {
            long time = getTime();
            try {
                if (time >= 30 && time < 80) {
                    broadcastMessage("seq:" + seq++ + "@" + time);
                } else if (time == 80) {
                    broadcastMessage("end:" + seq + "@" + time);
                }
            } catch (IOException exception) {
                out.println("StallError:" + exception);
            }
            turnLeft(1);
        }
    }
}
