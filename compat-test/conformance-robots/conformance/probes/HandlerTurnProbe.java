package conformance.probes;

import robocode.AdvancedRobot;
import robocode.ScannedRobotEvent;
import robocode.util.Utils;

/**
 * Keeps its radar on the enemy, so that nearly every turn brings a scan, and takes turns in its scan handler. It tells
 * when a handler begins in the turn in which the one before asked for a turn, and how old the scans are.
 */
public class HandlerTurnProbe extends AdvancedRobot {
    private static final int REPORT_TURN = 300;

    private long askedForTurnAt = -1;
    private int handlers;
    private int withoutTurn;
    private long oldest;
    private boolean reported;
    private double enemy;

    @Override
    public void run() {
        setAdjustRadarForGunTurn(true);
        while (true) {
            if (getRadarTurnRemaining() == 0) setTurnRadarRight(360);
            execute();
        }
    }

    /** Turns the radar across the enemy, so that the next turn gives a scan. */
    private void sweep() {
        double turn = Utils.normalRelativeAngleDegrees(enemy - getRadarHeading());
        setTurnRadarRight(turn + (turn < 0 ? -10 : 10));
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        handlers++;
        if (getTime() == askedForTurnAt) withoutTurn++;
        oldest = Math.max(oldest, getTime() - event.getTime());
        if (!reported && getTime() >= REPORT_TURN) {
            reported = true;
            out.println("HandlerTurn handlers=" + handlers + " withoutTurn=" + withoutTurn + " oldest=" + oldest + ";");
        }
        enemy = getHeading() + event.getBearing();
        sweep();
        switch (handlers % 3) {
            case 0: // leaves scans behind that wait for the next handler
                for (int i = 0; i < 4; i++) {
                    execute();
                    sweep();
                }
                break;
            case 1:
                askedForTurnAt = getTime();
                scan();
                break;
            default:
                askedForTurnAt = getTime();
                setInterruptible(true);
                execute();
        }
    }
}
