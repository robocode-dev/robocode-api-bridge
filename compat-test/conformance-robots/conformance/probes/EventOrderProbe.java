package conformance.probes;

import robocode.AdvancedRobot;
import robocode.BulletHitBulletEvent;
import robocode.BulletHitEvent;
import robocode.BulletMissedEvent;
import robocode.Condition;
import robocode.CustomEvent;
import robocode.HitByBulletEvent;
import robocode.HitWallEvent;
import robocode.RoundEndedEvent;
import robocode.ScannedRobotEvent;
import robocode.StatusEvent;

import java.util.Map;
import java.util.TreeMap;

/**
 * Prints the order in which the events of a turn reach the robot, once for each order it sees, with the number of turns.
 * In the first round it changes the priorities the way the LiteRumble robots do most often, and in later rounds it leaves
 * them alone, because both engines keep them. Its own events choose priorities before, between and after
 * the engine's events, and are added in another order than that.
 */
public class EventOrderProbe extends AdvancedRobot {
    private final Map<String, Integer> orders = new TreeMap<String, Integer>();
    private StringBuilder order = new StringBuilder();
    private long time = -1;

    @Override
    public void run() {
        if (getRoundNum() == 0) {
            setEventPriority("ScannedRobotEvent", 90);
            setEventPriority("HitByBulletEvent", 85);
            setEventPriority("BulletHitEvent", 13);
            setEventPriority("BulletMissedEvent", 0);
            setEventPriority("HitWallEvent", 98);
        }
        add("own1", 1);
        add("own99", 99);
        add("own0", 0);
        add("own50", 50);
        addCustomEvent(new Condition("own80") {
            @Override
            public boolean test() {
                return true;
            }
        });
        add("own11", 11);
        setAdjustRadarForRobotTurn(true);
        setTurnRadarRight(Double.POSITIVE_INFINITY);
        while (true) {
            setTurnRight(20);
            setAhead(200);
            setFire(0.5);
            execute();
        }
    }

    private void add(String name, int priority) {
        addCustomEvent(new Condition(name, priority) {
            @Override
            public boolean test() {
                return true;
            }
        });
    }

    private void saw(String event) {
        if (getTime() != time) {
            time = getTime();
            count();
        }
        if (order.indexOf(event + " ") < 0) order.append(event).append(' ');
    }

    private void count() {
        if (order.length() > 0) {
            Integer seen = orders.get(order.toString());
            orders.put(order.toString(), seen == null ? 1 : seen + 1);
        }
        order = new StringBuilder();
    }

    @Override
    public void onRoundEnded(RoundEndedEvent event) {
        for (Map.Entry<String, Integer> entry : orders.entrySet()) {
            out.println("Order:round=" + getRoundNum() + ":turns=" + entry.getValue() + ":" + entry.getKey().trim());
        }
    }

    @Override
    public void onStatus(StatusEvent event) {
        saw("status");
    }

    @Override
    public void onCustomEvent(CustomEvent event) {
        saw(event.getCondition().getName());
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        saw("scan");
    }

    @Override
    public void onHitByBullet(HitByBulletEvent event) {
        saw("hitByBullet");
    }

    @Override
    public void onBulletHit(BulletHitEvent event) {
        saw("bulletHit");
    }

    @Override
    public void onBulletMissed(BulletMissedEvent event) {
        saw("bulletMissed");
    }

    @Override
    public void onBulletHitBullet(BulletHitBulletEvent event) {
        saw("bulletHitBullet");
    }

    @Override
    public void onHitWall(HitWallEvent event) {
        saw("hitWall");
    }
}
