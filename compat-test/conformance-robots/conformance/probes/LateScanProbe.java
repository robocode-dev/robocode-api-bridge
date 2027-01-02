package conformance.probes;

import java.util.Locale;

import robocode.AdvancedRobot;
import robocode.Condition;
import robocode.CustomEvent;
import robocode.ScannedRobotEvent;
import robocode.StatusEvent;

/**
 * Drives in a circle near an enemy that stands still, and fires with fire() from a custom event, which comes before the
 * scans. The scan of that turn is therefore handled a turn late. Tells where each scan says the enemy is, seen from
 * where the robot was in the turn of the scan.
 */
public class LateScanProbe extends AdvancedRobot {
    private static final int MOST_REPORTS = 60;

    private final double[] x = new double[10000];
    private final double[] y = new double[10000];
    private final double[] heading = new double[10000];
    private int onTime;
    private int late;

    @Override
    public void run() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        addCustomEvent(new Condition("gun is ready") {
            @Override
            public boolean test() {
                return getGunHeat() == 0;
            }
        });
        while (true) {
            setTurnRadarRight(45);
            setTurnRight(10);
            setAhead(40);
            execute();
        }
    }

    @Override
    public void onStatus(StatusEvent event) {
        int time = (int) event.getTime();
        x[time] = event.getStatus().getX();
        y[time] = event.getStatus().getY();
        heading[time] = event.getStatus().getHeadingRadians();
    }

    @Override
    public void onCustomEvent(CustomEvent event) {
        fire(0.1);
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        int time = (int) event.getTime();
        long turnsLate = getTime() - time;
        if ((turnsLate == 0 ? onTime++ : late++) >= MOST_REPORTS) return;
        double direction = heading[time] + event.getBearingRadians();
        out.println(String.format(Locale.US, "LateScan late=%d enemy=%.2f,%.2f;", turnsLate,
                x[time] + event.getDistance() * Math.sin(direction), y[time] + event.getDistance() * Math.cos(direction)));
    }
}
