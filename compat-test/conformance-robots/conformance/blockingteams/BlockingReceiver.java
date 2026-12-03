package conformance.blockingteams;

import robocode.Droid;
import robocode.MessageEvent;
import robocode.SkippedTurnEvent;
import robocode.TeamRobot;

public class BlockingReceiver extends TeamRobot implements Droid {
    private static final String[] ORDER = {
            "move", "handler-a", "handler-b", "body", "gun", "radar", "wait", "execute"
    };
    private int next;

    @Override
    public void run() {
        next = 0;
        while (true) execute();
    }

    @Override
    public void onMessageReceived(MessageEvent event) {
        String[] fields = String.valueOf(event.getMessage()).split("@");
        if (fields.length != 2 || next >= ORDER.length || !ORDER[next].equals(fields[0])) {
            out.println("BlockingMessageError:order:" + event.getMessage());
            return;
        }
        next++;
        long sent = Long.parseLong(fields[1]);
        boolean late = event.getTime() >= sent + 1 && getTime() >= event.getTime() && getTime() > sent + 1;
        if (late && isTeammate(event.getSender())) {
            // Late but otherwise correct: a skipped turn delays delivery on both engines alike.
            // The test accepts this only when the battle recorded a skipped turn.
            out.println("BlockingMessageLate:" + fields[0] + ":sent=" + sent + ":event=" + event.getTime());
            return;
        }
        if (getTime() != sent + 1 || event.getTime() != sent + 1 || !isTeammate(event.getSender())) {
            out.println("BlockingMessageError:delivery:" + event.getMessage()
                    + ":time=" + getTime() + ":event=" + event.getTime());
            return;
        }
        out.println("BlockingMessageOk:" + fields[0] + ":next-turn");
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent event) {
        out.println("BlockingSkipped:receiver:" + event.getSkippedTurn());
    }
}
