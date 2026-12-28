package conformance.probes;

import robocode.AdvancedRobot;
import robocode.ScannedRobotEvent;
import robocode.SkippedTurnEvent;
import robocode.StatusEvent;

/**
 * Scans in every turn and makes two blocking calls in its scan handler, so a newer scan always waits in the queue.
 * Reports how often the time stood still over a call, and the time beside the number of statuses it got.
 */
public class LateStatusProbe extends AdvancedRobot {

    private static final int TURNS = 150;

    private int calls;
    private int stoodStill;
    private int statuses;
    private int skipped;
    private boolean reported;

    @Override
    public void run() {
        setAdjustRadarForGunTurn(true);
        while (true) {
            turnRadarRight(20);
        }
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        call(event);
        call(event);
        if (!reported && getTime() > TURNS) {
            reported = true;
            out.println("LateStatus calls=" + calls + " stoodStill=" + stoodStill + " time=" + getTime()
                    + " statuses=" + statuses + " skipped=" + skipped);
        }
    }

    private void call(ScannedRobotEvent event) {
        long before = getTime();
        // Keeps the radar on the robot
        double turn = robocode.util.Utils.normalRelativeAngleDegrees(getHeading() + event.getBearing() - getRadarHeading());
        setTurnRadarRight(turn + (turn < 0 ? -10 : 10));
        setTurnGunRight(1);
        execute();
        calls++;
        if (getTime() <= before) stoodStill++;
    }

    @Override
    public void onStatus(StatusEvent event) {
        statuses++;
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent event) {
        skipped++;
    }
}
