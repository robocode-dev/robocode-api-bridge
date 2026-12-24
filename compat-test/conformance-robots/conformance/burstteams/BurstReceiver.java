package conformance.burstteams;

import robocode.Droid;
import robocode.MessageEvent;
import robocode.SkippedTurnEvent;
import robocode.TeamRobot;

/** Reports what the first message's handler sees and does to the two sent in the same turn. */
public class BurstReceiver extends TeamRobot implements Droid {
    private final StringBuilder log = new StringBuilder();
    private boolean disturbed;

    @Override
    public void run() {
        log.setLength(0);
        disturbed = false;
        while (true) {
            execute();
            if (log.length() > 0) {
                // The burst is over when a turn has brought nothing more
                int length = log.length();
                execute();
                if (log.length() == length) {
                    // A skipped turn changes what is pending on either engine, so such a burst proves nothing
                    out.println((disturbed ? "BurstDisturbed:" : "Burst:") + log);
                    log.setLength(0);
                    disturbed = false;
                }
            }
        }
    }

    @Override
    public void onMessageReceived(MessageEvent event) {
        String message = String.valueOf(event.getMessage());
        log.append(' ').append(message);
        if (!message.endsWith("1")) return;
        if (message.startsWith("list")) {
            for (MessageEvent pending : getMessageEvents()) {
                log.append('+').append(pending.getMessage());
                if (pending.getTime() != event.getTime()) log.append("@other-time");
            }
        } else if (message.startsWith("clear")) {
            clearAllEvents();
        } else {
            // Classic keeps a queued message for one more turn and discards it at the second
            int turns = message.startsWith("short") ? 1 : message.startsWith("two") ? 2 : 3;
            long start = getTime();
            for (int i = 0; i < turns; i++) execute();
            log.append(" took ").append(getTime() - start);
        }
        log.append('.');
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent event) {
        disturbed = true;
        out.println("BurstSkipped:receiver:" + event.getSkippedTurn());
    }
}
