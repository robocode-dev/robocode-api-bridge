package conformance.probes;

import robocode.AdvancedRobot;
import robocode.DeathEvent;
import robocode.Event;
import robocode.HitByBulletEvent;
import robocode.ScannedRobotEvent;
import robocode.StatusEvent;

/**
 * Stands still until it is shot down, and writes the events of the turn it dies in, in the order it gets them. In every
 * other round it turns when it is hit in that turn, which a destroyed robot cannot do. It also writes any event that
 * comes after its death.
 */
public class LastTurnProbe extends AdvancedRobot {

    private final StringBuilder events = new StringBuilder();
    private long turn = -1;
    private boolean dead;

    @Override
    public void run() {
        setAdjustRadarForGunTurn(true);
        while (true) {
            setTurnRadarRight(360);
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
    }

    @Override
    public void onHitByBullet(HitByBulletEvent e) {
        note("hit", e);
        if (getEnergy() == 0 && getRoundNum() % 2 == 1) {
            turnLeft(5);
            note("turned", e);
        }
    }

    @Override
    public void onDeath(DeathEvent e) {
        note("death", e);
        dead = true;
        out.println("LastTurn:round=" + getRoundNum() + ":" + events + ";");
    }

    private void note(String name, Event e) {
        if (dead) out.println("LastTurn:round=" + getRoundNum() + ":" + name + " after the death;");
        if (e.getTime() != turn) {
            turn = e.getTime();
            events.setLength(0);
        }
        events.append(events.length() == 0 ? "" : ",").append(name);
    }
}
