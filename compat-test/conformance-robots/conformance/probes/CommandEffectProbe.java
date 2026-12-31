package conformance.probes;

import robocode.AdvancedRobot;
import robocode.Bullet;
import robocode.ScannedRobotEvent;
import robocode.util.Utils;

import java.awt.geom.Point2D;
import java.util.Locale;

/**
 * Gives commands Classic applies a rule to, and prints what each did to the robot itself. The printed values do not
 * depend on where the robots start, so both engines must print the same lines.
 */
public class CommandEffectProbe extends AdvancedRobot {

    private static final int BODY = 0;
    private static final int GUN = 1;
    private static final int RADAR = 2;

    // The opponent stands still until it is hit
    private Point2D enemy;

    @Override
    public void run() {
        // A robot that loads slowly can miss its first turns on Tank Royale
        for (int i = 0; i < 10; i++) {
            execute();
        }
        reportFreshRound();
        reportTurnRates();
        while (enemy == null) {
            turnRadarRight(45);
        }
        turnRight(Utils.normalRelativeAngleDegrees(freeDirection() - getHeading()));
        reportVelocity();
        reportRadarIndependence();
        reportShots();
        while (true) {
            execute();
        }
    }

    // A robot that sets limits and flags in one round starts the next without them
    private void reportFreshRound() {
        double[] turned = turnOnce(90);
        report("fresh turn", turned[BODY]);
        report("fresh gun follows body", turned[GUN]);
        report("fresh radar follows body", turned[RADAR]);
    }

    private void reportTurnRates() {
        for (double max : new double[] {4, -6, Double.NaN, 1000}) {
            setMaxTurnRate(max);
            report("turn with maximum " + max, turnOnce(90)[BODY]);
        }
        setTurnRight(0);
        execute();
    }

    private void reportVelocity() {
        reportVelocityReached("fresh velocity");
        for (double max : new double[] {2, -3, Double.NaN}) {
            setMaxVelocity(max);
            reportVelocityReached("velocity with maximum " + max);
        }
        setAhead(0);
        while (getVelocity() != 0) {
            execute();
        }
    }

    private void reportVelocityReached(String name) {
        setAhead(100);
        // Full velocity takes 8 turns; the rest are for turns a busy machine makes the robot miss
        for (int i = 0; i < 11; i++) {
            execute();
        }
        report(name, getVelocity());
    }

    private void reportRadarIndependence() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        report("radar follows body, gun flag set", turnOnce(8)[RADAR]);
        setAdjustRadarForRobotTurn(false);
        report("radar follows body, body flag off", turnOnce(8)[RADAR]);
        setAdjustRadarForGunTurn(true);
        report("radar follows body, gun flag set again", turnOnce(8)[RADAR]);
        // A radar that follows an independent gun turns against the body in Classic, and keeps what it lost
        setAdjustRadarForRobotTurn(true);
        setAdjustRadarForGunTurn(false);
        long time;
        double radarHeading;
        do { // again if the robot misses the turn on a busy machine
            setTurnRight(8);
            setTurnRadarRight(20);
            time = getTime();
            radarHeading = getRadarHeading();
            execute();
        } while (getTime() != time + 1);
        report("radar follows independent gun", Utils.normalRelativeAngleDegrees(getRadarHeading() - radarHeading));
        report("radar follows independent gun, what is left", getRadarTurnRemaining());
        setTurnRadarRight(0);
        execute();
        setAdjustRadarForRobotTurn(false);
        setAdjustRadarForGunTurn(true);
        // Left for the next round, where Classic has forgotten it as it has the flags and the maximum velocity
        setMaxTurnRate(5);
    }

    private void reportShots() {
        // Away from the other robot, so that no hit gives energy back
        double toEnemy = angleTo(enemy.getX(), enemy.getY());
        turnGunRight(Utils.normalRelativeAngleDegrees(toEnemy + 180 - getGunHeading()));
        reportShot(98);
        reportShot(Double.POSITIVE_INFINITY);
        reportShot(-5);
        reportShot(0.5);
        shootUntilEnergyIsBelow(50);
        // One weak hit, because Tank Royale drains the robots of a round where nothing has been hit for some time
        turnGunRight(180);
        coolDown();
        fire(0.1);
        turnGunRight(180);
        shootUntilEnergyIsBelow(3);
        reportLastShot();
    }

    private void reportLastShot() {
        coolDown();
        // Back along the way the robot came, so that the energy runs out while it drives
        setBack(100);
        for (int i = 0; i < 6; i++) {
            execute();
        }
        report("drives before the last shot", getVelocity());
        reportShot(3);
        report("energy is exactly zero after the last shot", getEnergy() == 0 ? 1 : 0);
        // Classic lets the robot roll to a stop, where Tank Royale stops it at once
        for (int i = 0; i < 5; i++) {
            execute();
        }
        report("distance left after the last shot", getDistanceRemaining());
        report("velocity after the last shot", getVelocity());
        report("turn after the last shot", turnOnce(90)[BODY]);
        back(100);
        report("velocity after a blocking move without energy", getVelocity());
        double heading = getHeading();
        turnRight(90);
        report("blocking turn after the last shot", Utils.normalRelativeAngleDegrees(getHeading() - heading));
        turnGunRight(90);
        turnRadarRight(90);
        report("blocking gun and radar turns have returned, energy", getEnergy());
    }

    private void shootUntilEnergyIsBelow(double energy) {
        while (getEnergy() >= energy) {
            coolDown();
            fire(3);
        }
    }

    private void reportShot(double power) {
        coolDown();
        double energy = getEnergy();
        Bullet bullet = setFireBullet(power);
        report("shot of " + power + " costs at once", energy - getEnergy());
        report("shot of " + power + " heats the gun at once to", getGunHeat());
        report("a second shot in the turn is refused", setFireBullet(3) == null ? 1 : 0);
        execute();
        report("shot of " + power + " costs", energy - getEnergy());
        report("shot of " + power + " has power", bullet == null ? -1 : bullet.getPower());
    }

    private void coolDown() {
        while (getGunHeat() > 0) {
            execute();
        }
    }

    // How far each part turned in one turn. A robot that missed a turn on a busy machine measures again.
    private double[] turnOnce(double angle) {
        while (true) {
            long time = getTime();
            double[] before = {getHeading(), getGunHeading(), getRadarHeading()};
            setTurnRight(angle);
            execute();
            if (getTime() == time + 1) {
                return new double[] {
                        Utils.normalRelativeAngleDegrees(getHeading() - before[BODY]),
                        Utils.normalRelativeAngleDegrees(getGunHeading() - before[GUN]),
                        Utils.normalRelativeAngleDegrees(getRadarHeading() - before[RADAR])};
            }
        }
    }

    // The direction whose next 150 units stay inside the walls and farthest from the other robot
    private double freeDirection() {
        double best = angleTo(getBattleFieldWidth() / 2, getBattleFieldHeight() / 2);
        double bestDistance = -1;
        for (double angle = 0; angle < 360; angle += 15) {
            double x = getX() + 150 * Math.sin(Math.toRadians(angle));
            double y = getY() + 150 * Math.cos(Math.toRadians(angle));
            boolean inside = x > 40 && y > 40 && x < getBattleFieldWidth() - 40 && y < getBattleFieldHeight() - 40;
            double distance = enemy.distance(x, y);
            if (inside && distance > bestDistance) {
                best = angle;
                bestDistance = distance;
            }
        }
        return best;
    }

    private double angleTo(double x, double y) {
        return Math.toDegrees(Math.atan2(x - getX(), y - getY()));
    }

    private void report(String name, double value) {
        double rounded = Math.round(value * 100) / 100.0 + 0.0;
        out.println(String.format(Locale.ROOT, "EFFECT round %d: %s = %.2f", getRoundNum() + 1, name, rounded));
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        double angle = Math.toRadians(getHeading() + event.getBearing());
        enemy = new Point2D.Double(
                getX() + event.getDistance() * Math.sin(angle), getY() + event.getDistance() * Math.cos(angle));
    }
}
