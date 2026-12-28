package conformance.probes;

import robocode.AdvancedRobot;
import robocode.ScannedRobotEvent;

/**
 * Keeps its radar on the opponent, so that nearly every turn brings a scan, and handles scans in three ways in turn:
 * blocking turns after setInterruptible(true), blocking turns without it, and a call to scan(). It reports how many
 * handlers of each kind began and how many of them came to their end.
 */
public class InterruptedScanProbe extends AdvancedRobot {

    private static final int BLOCKING_TURNS = 6;
    private static final int REPORT_TURN = 400;

    private final int[] begun = new int[3];
    private final int[] ended = new int[3];
    private int next;

    @Override
    public void run() {
        boolean reported = false;
        while (true) {
            if (getRadarTurnRemaining() == 0) {
                setTurnRadarRight(360);
            }
            execute();
            if (!reported && getTime() >= REPORT_TURN) {
                reported = true;
                report("Interruptible", 0);
                report("Ordinary", 1);
                report("Rescan", 2);
            }
        }
    }

    private void report(String kind, int index) {
        out.println("Interrupted" + kind + ":" + (begun[index] - ended[index]) + "/" + begun[index]);
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        int kind = next++ % 3;
        begun[kind]++;
        double bearing = getHeading() + event.getBearing() - getRadarHeading();
        double turn = robocode.util.Utils.normalRelativeAngleDegrees(bearing);
        setTurnRadarRight(turn + (turn < 0 ? -10 : 10));
        if (kind == 2) {
            scan();
        } else {
            if (kind == 0) {
                setInterruptible(true);
            }
            for (int i = 0; i < BLOCKING_TURNS; i++) {
                execute();
            }
        }
        ended[kind]++;
    }
}
