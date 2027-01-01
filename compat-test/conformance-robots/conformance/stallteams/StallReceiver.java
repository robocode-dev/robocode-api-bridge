package conformance.stallteams;

import java.util.HashSet;
import java.util.Set;
import robocode.Droid;
import robocode.MessageEvent;
import robocode.SkippedTurnEvent;
import robocode.StatusEvent;
import robocode.TeamRobot;

/**
 * Stalls once at turn 40, long enough to skip several turns, and checks that no numbered message is missing.
 * A missing or repeated message is reported as StallSenderLate rather than StallLost when the sender was itself
 * late for a turn of the window, because Classic can then lose or repeat it on the sender's side (AN-726).
 */
public class StallReceiver extends TeamRobot implements Droid {
    // Long enough to skip several turns on both engines, short enough to stay below Classic's limit of 30.
    private static final long STALL_MILLIS = 60;
    private int expected;
    private int received;
    private int skipped;
    private boolean stalled;
    private String firstGap;
    private final Set<Integer> seen = new HashSet<>();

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
            int senderLate = Integer.parseInt(parts[3].substring("late=".length()));
            boolean complete = received == sent && firstGap == null;
            String verdict = complete ? "StallOk" : senderLate > 0 ? "StallSenderLate" : "StallLost";
            out.println(verdict + ":round=" + getRoundNum() + ":received=" + received + ":distinct=" + seen.size() + ":sent=" + sent
                    + ":skipped=" + skipped + ":senderLate=" + senderLate
                    + (firstGap == null ? "" : ":firstGap=" + firstGap));
            return;
        }
        int seq = Integer.parseInt(parts[1]);
        if (seq != expected && firstGap == null) {
            firstGap = "expected " + expected + " got " + text + " at " + getTime();
        }
        expected = seq + 1;
        received++;
        seen.add(seq);
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent event) {
        skipped++;
    }
}

