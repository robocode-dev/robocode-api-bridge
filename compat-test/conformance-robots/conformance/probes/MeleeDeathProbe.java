package conformance.probes;

import robocode.AdvancedRobot;
import robocode.Bullet;
import robocode.BulletHitBulletEvent;
import robocode.BulletHitEvent;
import robocode.BulletMissedEvent;
import robocode.DeathEvent;
import robocode.Event;
import robocode.HitByBulletEvent;
import robocode.ScannedRobotEvent;
import robocode.StatusEvent;
import robocode.util.Utils;

import java.util.ArrayList;
import java.util.List;

/**
 * Stands still and shoots at the other robots, copies of itself, so that some of its bullets are in the air when it is
 * destroyed. When it dies, it writes the events of that turn in the order it gets them and the number of those bullets.
 * It also writes any event that comes after its death.
 */
public class MeleeDeathProbe extends AdvancedRobot {

    private final StringBuilder events = new StringBuilder();
    private final List<Bullet> bullets = new ArrayList<>();
    private long turn = -1;
    private boolean dead;

    @Override
    public void run() {
        setAdjustRadarForGunTurn(true);
        setTurnRadarRight(Double.POSITIVE_INFINITY);
        while (true) {
            execute();
        }
    }

    @Override
    public void onStatus(StatusEvent e) {
        note("status", e);
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent e) {
        note("scan", e);
        setTurnGunRight(Utils.normalRelativeAngleDegrees(getHeading() + e.getBearing() - getGunHeading()));
        Bullet bullet = setFireBullet(1);
        if (bullet != null) bullets.add(bullet);
    }

    @Override
    public void onHitByBullet(HitByBulletEvent e) {
        note("hit", e);
    }

    @Override
    public void onBulletHit(BulletHitEvent e) {
        note("bulletHit", e);
    }

    @Override
    public void onBulletMissed(BulletMissedEvent e) {
        note("bulletMissed", e);
    }

    @Override
    public void onBulletHitBullet(BulletHitBulletEvent e) {
        note("bulletHitBullet", e);
    }

    @Override
    public void onDeath(DeathEvent e) {
        note("death", e);
        dead = true;
        int inTheAir = 0;
        for (Bullet bullet : bullets) {
            if (bullet.isActive()) inTheAir++;
        }
        out.println("MeleeDeath:round=" + getRoundNum() + ":" + events + ":" + inTheAir + ";");
    }

    private void note(String name, Event e) {
        if (dead) out.println("MeleeDeath:round=" + getRoundNum() + ":" + name + " after the death:0;");
        if (e.getTime() != turn) {
            turn = e.getTime();
            events.setLength(0);
        }
        events.append(events.length() == 0 ? "" : ",").append(name);
    }
}
