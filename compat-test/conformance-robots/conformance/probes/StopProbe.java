package conformance.probes;

import robocode.AdvancedRobot;
import robocode.HitRobotEvent;
import robocode.HitWallEvent;
import robocode.ScannedRobotEvent;
import robocode.util.Utils;

/**
 * Stops, moves and turns while it is stopped, and resumes. It reports how far each step took it, in whole units. After it
 * has hit something it only reports that, also in later rounds, as a round can go on with what an earlier one saved.
 */
public class StopProbe extends AdvancedRobot {

    /** More than the robot drives, also when it does not stop. */
    private static final int ROOM = 300;

    private static boolean disturbed;
    private double enemyX = Double.NaN;
    private double enemyY = Double.NaN;

    @Override
    public void run() {
        // A robot that loads slowly can miss its first turns on Tank Royale
        wait(10);
        turnRadarRight(360);
        turnRight(Utils.normalRelativeAngleDegrees(freeHeading() - getHeading()));
        ahead(100); // the robot goes back further than it has come, so it must not begin at a wall

        // The first stop of a round saves nothing, so it goes on with what the round before saved last, if anything
        double first = moved(() -> stopOnTheWay(60));

        stop(true);
        double heading = getHeading();
        turnRight(90);
        double turned = Utils.normalRelativeAngleDegrees(getHeading() - heading);
        turnLeft(90);
        double whileStopped = moved(() -> back(50));
        resume();

        double resumed = moved(() -> stopOnTheWay(60));

        if (disturbed) {
            out.println("StopProbe disturbed");
        } else {
            out.println("StopProbe round=" + getRoundNum() + " first=" + Math.round(first) + " turned=" + Math.round(turned)
                    + " whileStopped=" + Math.round(whileStopped) + " resumed=" + Math.round(resumed));
        }
        while (true) {
            execute();
        }
    }

    @Override
    public void onHitRobot(HitRobotEvent event) {
        disturbed = true;
    }

    @Override
    public void onHitWall(HitWallEvent event) {
        disturbed = true;
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        double bearing = getHeadingRadians() + event.getBearingRadians();
        enemyX = getX() + Math.sin(bearing) * event.getDistance();
        enemyY = getY() + Math.cos(bearing) * event.getDistance();
    }

    /** A heading with no wall and no robot in the way, also from a start at a wall. The enemy stands still. */
    private double freeHeading() {
        for (int heading = 0; heading < 360; heading += 10) {
            boolean free = true;
            for (int distance = 0; distance <= ROOM; distance += 10) {
                double x = getX() + Math.sin(Math.toRadians(heading)) * distance;
                double y = getY() + Math.cos(Math.toRadians(heading)) * distance;
                boolean inside = distance < 40 || x > 30 && y > 30
                        && x < getBattleFieldWidth() - 30 && y < getBattleFieldHeight() - 30;
                free &= inside && !(distance > 0 && Math.hypot(enemyX - x, enemyY - y) < 60);
            }
            if (free) {
                return heading;
            }
        }
        return getHeading();
    }

    private void stopOnTheWay(double distance) {
        setAhead(distance);
        wait(3);
        setStop();
        wait(8);
        setResume();
        wait(25);
    }

    private double moved(Runnable step) {
        double x = getX();
        double y = getY();
        step.run();
        return Math.hypot(getX() - x, getY() - y);
    }

    private void wait(int turns) {
        for (int i = 0; i < turns; i++) {
            execute();
        }
    }
}
