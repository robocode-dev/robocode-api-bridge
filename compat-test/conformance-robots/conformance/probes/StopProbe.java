package conformance.probes;

import robocode.AdvancedRobot;
import robocode.HitRobotEvent;
import robocode.HitWallEvent;
import robocode.util.Utils;

/**
 * Stops, moves and turns while it is stopped, and resumes. It reports how far each step took it, in whole units. After it
 * has hit something it only reports that, also in later rounds, as a round can go on with what an earlier one saved.
 */
public class StopProbe extends AdvancedRobot {

    private static boolean disturbed;

    @Override
    public void run() {
        // A robot that loads slowly can miss its first turns on Tank Royale
        wait(10);
        turnRight(Utils.normalRelativeAngleDegrees(Math.toDegrees(Math.atan2(
                getBattleFieldWidth() / 2 - getX(), getBattleFieldHeight() / 2 - getY())) - getHeading()));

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
