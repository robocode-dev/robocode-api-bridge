package conformance.probes;

import java.util.Locale;

import robocode.AdvancedRobot;
import robocode.BulletHitEvent;
import robocode.HitByBulletEvent;
import robocode.HitWallEvent;
import robocode.ScannedRobotEvent;
import robocode.StatusEvent;
import robocode.util.Utils;

/**
 * Drives from wall to wall with blocking calls while an enemy shoots at it, and tells how far the bearings it is given
 * are from Classic's rule and how many turns late it hears of its own hits.
 */
public class HitInformationProbe extends AdvancedRobot {
    private static final int MOST_REPORTS = 60;

    private double heading;
    private double headingBefore;
    private long statusTime = -1;
    private boolean headingBeforeKnown;
    private int reports;

    @Override
    public void run() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setTurnRadarRight(Double.POSITIVE_INFINITY);
        double next = 90 * (getRoundNum() % 4) + 20;
        for (int leg = 1; ; leg++) {
            if (leg % 4 == 0) driveAlongTheTopIntoACorner(leg % 8 == 0 ? 90 : 270);
            turnRight(Utils.normalRelativeAngleDegrees(next - getHeading()));
            setTurnRight(25); // so that it also turns while it is hit
            ahead(900);
            back(60);
            next += 110;
        }
    }

    private void driveAlongTheTopIntoACorner(double along) {
        turnRight(Utils.normalRelativeAngleDegrees(-getHeading()));
        ahead(900);
        turnRight(Utils.normalRelativeAngleDegrees(along - getHeading()));
        ahead(900);
        back(60);
    }

    @Override
    public void onStatus(StatusEvent event) {
        long time = event.getTime();
        headingBefore = heading;
        heading = event.getStatus().getHeading();
        headingBeforeKnown = time == statusTime + 1;
        statusTime = time;
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        if (getGunHeat() > 0) return;
        turnGunRight(Utils.normalRelativeAngleDegrees(getHeading() + event.getBearing() - getGunHeading()));
        fireBullet(1);
    }

    @Override
    public void onHitByBullet(HitByBulletEvent event) {
        if (!headingBeforeKnown || event.getTime() != statusTime) return;
        double cameFrom = event.getBullet().getHeading() + 180;
        report("bullet turned=" + number(heading - headingBefore) + " error="
                + number(event.getBearing() - (cameFrom - headingBefore)));
    }

    @Override
    public void onHitWall(HitWallEvent event) {
        if (event.getTime() != getTime()) return;
        boolean atSide = Math.min(getX(), getBattleFieldWidth() - getX()) < 18.01;
        boolean atEnd = Math.min(getY(), getBattleFieldHeight() - getY()) < 18.01;
        double alongTop = getX() < 100 ? 270 : 90;
        if (atSide && getY() > getBattleFieldHeight() - 18.01
                && Math.abs(Utils.normalRelativeAngleDegrees(getHeading() - alongTop)) < 1e-6) {
            report("wall=corner error=" + number(event.getBearing() - (alongTop - getHeading())));
            return;
        }
        boolean nearCorner = Math.min(getX(), getBattleFieldWidth() - getX()) < 40
                && Math.min(getY(), getBattleFieldHeight() - getY()) < 40;
        if (nearCorner || atSide == atEnd) return; // at a slant Classic can have hit both walls in the turn
        String wall = atSide ? getX() < 100 ? "left" : "right" : getY() < 100 ? "bottom" : "top";
        double direction = atSide ? getX() < 100 ? 270 : 90 : getY() < 100 ? 180 : 0;
        report("wall=" + wall + " error=" + number(event.getBearing() - (direction - getHeading())));
    }

    @Override
    public void onBulletHit(BulletHitEvent event) {
        report("ownhit late=" + (getTime() - event.getTime()));
    }

    private void report(String text) {
        if (reports++ < MOST_REPORTS) out.println("HitInformation " + text + ";");
    }

    private static String number(double degrees) {
        return String.format(Locale.US, "%.3f", Utils.normalRelativeAngleDegrees(degrees));
    }
}
