package conformance.stallteams;

import robocode.Droid;
import robocode.MessageEvent;
import robocode.SkippedTurnEvent;
import robocode.StatusEvent;
import robocode.TeamRobot;

/** Stalls once at turn 40, long enough to skip several turns, and checks that no numbered message is missing. */
public class StallReceiver extends TeamRobot implements Droid {
    // Long enough to skip several turns on both engines, short enough to stay below Classic's limit of 30.
    private static final long STALL_MILLIS = 60;
    private int expected;
    private int received;
    private int skipped;
    private boolean stalled;

    @Override
    public void run() {
        while (true) execute();
    }

    @Override
    public void onStatus(StatusEvent event) {
        if (!stalled && getTime() >= 40) {
            stalled = true;
            try {
                Thread.sleep(STALL_MILLIS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void onMessageReceived(MessageEvent event) {
        String text = String.valueOf(event.getMessage());
        String[] parts = text.split("[:@]");
        if (parts[0].equals("end")) {
            int sent = Integer.parseInt(parts[1]);
            out.println((received == sent ? "StallOk" : "StallLost") + ":round=" + getRoundNum()
                    + ":received=" + received + ":sent=" + sent + ":skipped=" + skipped);
            return;
        }
        int seq = Integer.parseInt(parts[1]);
        if (seq != expected) {
            out.println("StallGap:round=" + getRoundNum() + ":expected=" + expected + ":got=" + text
                    + ":at=" + getTime());
        }
        expected = seq + 1;
        received++;
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent event) {
        skipped++;
    }
}

