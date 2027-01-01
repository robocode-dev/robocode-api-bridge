package conformance.probes;

import robocode.AdvancedRobot;

/** Counts how many turns each blocking call takes from standstill. */
public class TurnCountProbe extends AdvancedRobot {

    @Override
    public void run() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setAdjustRadarForRobotTurn(true);
        for (double distance : new double[] {1, 3, 8, 13.5, 20, 36, 64, 100}) {
            long start = standStill();
            ahead(distance);
            report("ahead " + distance, start);
            start = standStill();
            back(distance);
            report("back " + distance, start);
        }
        for (double degrees : new double[] {10, 45, 90, 130, 180, -180, 270, 360}) {
            long start = standStill();
            turnRight(degrees);
            report("body " + degrees, start);
            start = standStill();
            turnGunRight(degrees);
            report("gun " + degrees, start);
            start = standStill();
            turnRadarRight(degrees);
            report("radar " + degrees, start);
        }
        setMaxTurnRate(4);
        long start = standStill();
        turnRight(40);
        report("body 40 at 4", start);
        out.println("TurnCount done;");
        while (true) {
            doNothing();
        }
    }

    private long standStill() {
        do {
            doNothing();
        } while (getVelocity() != 0);
        return getTime();
    }

    private void report(String call, long start) {
        out.println("TurnCount " + call + "=" + (getTime() - start) + ";");
    }
}
