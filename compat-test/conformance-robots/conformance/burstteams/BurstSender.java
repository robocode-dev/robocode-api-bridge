package conformance.burstteams;

import robocode.SkippedTurnEvent;
import robocode.TeamRobot;
import java.io.IOException;

/** Sends three messages in one turn, one burst at a time, far enough apart for the receiver to finish each. */
public class BurstSender extends TeamRobot {
    @Override
    public void run() {
        // Let every member subscribe before measuring delivery, as in TeamLeader.
        turnRadarRight(360);
        for (String burst : new String[] { "list", "clear", "short", "two", "long" }) {
            try {
                for (int i = 1; i <= 3; i++) broadcastMessage(burst + i);
            } catch (IOException exception) {
                out.println("BurstError:" + exception);
            }
            for (int i = 0; i < 10; i++) execute();
        }
        out.println("BurstsSent");
        while (true) execute();
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent event) {
        out.println("BurstSkipped:sender:" + event.getSkippedTurn());
    }
}
