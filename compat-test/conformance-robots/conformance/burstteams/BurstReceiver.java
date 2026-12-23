package conformance.burstteams;

import robocode.Droid;
import robocode.MessageEvent;
import robocode.SkippedTurnEvent;
import robocode.TeamRobot;

/** Reports what the first message's handler sees and does to the two sent in the same turn. */
public class BurstReceiver extends TeamRobot implements Droid {
    private final StringBuilder log = new StringBuilder();

    @Override
    public void run() {
        log.setLength(0);
        while (true) {
            execute();
            if (log.length() > 0) {
                // The burst is over when a turn has brought nothing more
                int length = log.length();
                execute();
                if (log.length() == length) {
                    out.println("Burst:" + log);
                    log.setLength(0);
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
            int turns = message.startsWith("short") ? 1 : 3;
            long start = getTime();
            for (int i = 0; i < turns; i++) execute();
            log.append(" took ").append(getTime() - start);
        }
        log.append('.');
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent event) {
        out.println("BurstSkipped:receiver:" + event.getSkippedTurn());
    }
}
