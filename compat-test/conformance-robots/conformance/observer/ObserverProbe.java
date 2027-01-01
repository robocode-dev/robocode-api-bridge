package conformance.observer;

import robocode.*;

import java.util.HashMap;
import java.util.Map;

/**
 * The differential observer's probe (HARN-011, HARN-012). Records, per turn, the events it
 * handles in order with each event's handling delay, the start of each round, and violations of
 * invariants that hold on Classic whatever the positions are. AN-731 measured it on two sample
 * robots before the comparison was built.
 *
 * The record is synchronized because the bridge calls the round-end handlers from the Bot API's
 * network thread, and an unsynchronized buffer once printed one turn twice, which the comparison
 * read as reversed event orders. The bridge now stops the robot's own thread first.
 *
 * Line formats, all prefixed with "OBS ":
 *   r=R t=T start others=N        run() started in round R at time T
 *   r=R t=T ev=Name:lag,...       events handled at time T, in order (lag = getTime() - e.getTime())
 *   r=R t=T viol=ID detail        invariant ID failed
 */
public class ObserverProbe extends AdvancedRobot {

    private static final int MAX_VIOLATIONS_PER_ID_PER_ROUND = 5;

    private final Object lock = new Object();
    private long bufferTime = Long.MIN_VALUE;
    private final StringBuilder buffer = new StringBuilder();
    private boolean bufferHasNonStatus;

    // Since the last check in the run loop.
    private int skippedSinceCheck;
    private boolean bulletHitSinceCheck;
    private int robotDeathsSinceCheck;

    private final Map<String, Integer> violations = new HashMap<>();

    @Override
    public void run() {
        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        out.println("OBS r=" + getRoundNum() + " t=" + getTime() + " start others=" + getOthers());

        addCustomEvent(new Condition("every50") {
            @Override
            public boolean test() {
                return getTime() > 0 && getTime() % 50 == 0;
            }
        });

        setTurnRadarRightRadians(Double.POSITIVE_INFINITY);

        long lastTime = getTime();
        double lastEnergy = getEnergy();
        int lastOthers = getOthers();
        if (lastOthers != 1) {
            violation("I5-start", "others=" + lastOthers);
        }
        int direction = 1;
        int step = 0;
        while (true) {
            if (step % 25 == 0) {
                direction = -direction;
                setAhead(150 * direction);
                setTurnRight(40 * direction);
            }
            step++;
            execute();
            flush();

            long now = getTime();
            if (now != lastTime + 1 + skippedSinceCheck) {
                violation("I1", "last=" + lastTime + " now=" + now + " skipped=" + skippedSinceCheck);
            }
            double energy = getEnergy();
            // Classic drops events while a robot skips turns, so a bullet hit can be missing then.
            if (energy > lastEnergy + 1e-9 && !bulletHitSinceCheck && skippedSinceCheck == 0) {
                violation("I4", "from=" + lastEnergy + " to=" + energy);
            }
            int others = getOthers();
            if (others < 0 || (others < lastOthers && robotDeathsSinceCheck == 0) || others > lastOthers) {
                violation("I5", "from=" + lastOthers + " to=" + others + " deaths=" + robotDeathsSinceCheck);
            }
            double v = getVelocity();
            if (Math.abs(v) > 8 + 1e-9) {
                violation("I6-velocity", "v=" + v);
            }
            checkHeading("I6-heading", getHeading());
            checkHeading("I6-gun", getGunHeading());
            checkHeading("I6-radar", getRadarHeading());

            lastTime = now;
            lastEnergy = energy;
            lastOthers = others;
            skippedSinceCheck = 0;
            bulletHitSinceCheck = false;
            robotDeathsSinceCheck = 0;
        }
    }

    private void checkHeading(String id, double heading) {
        // Classic itself reports exactly 360 at times, so only values outside [0, 360] count.
        if (heading < 0 || heading > 360) {
            violation(id, "h=" + heading);
        }
    }

    private void violation(String id, String detail) {
        int count = violations.merge(id + "@" + getRoundNum(), 1, Integer::sum);
        if (count <= MAX_VIOLATIONS_PER_ID_PER_ROUND) {
            out.println("OBS r=" + getRoundNum() + " t=" + getTime() + " viol=" + id + " " + detail);
        }
    }

    private void record(String name, long eventTime) {
        synchronized (lock) {
            recordLocked(name, eventTime);
        }
    }

    private void recordLocked(String name, long eventTime) {
        long now = getTime();
        if (now != bufferTime) {
            flushLocked();
            bufferTime = now;
        }
        if (buffer.length() > 0) {
            buffer.append(',');
        }
        buffer.append(name).append(':').append(now - eventTime);
        if (!"St".equals(name)) {
            bufferHasNonStatus = true;
        }
    }

    private void flush() {
        synchronized (lock) {
            flushLocked();
        }
    }

    private void flushLocked() {
        if (buffer.length() > 0 && bufferHasNonStatus) {
            out.println("OBS r=" + getRoundNum() + " t=" + bufferTime + " ev=" + buffer);
        }
        buffer.setLength(0);
        bufferHasNonStatus = false;
        bufferTime = Long.MIN_VALUE;
    }

    @Override
    public void onStatus(StatusEvent e) {
        record("St", e.getTime());
        RobotStatus s = e.getStatus();
        if (s.getTime() != getTime()) {
            violation("I2", "status=" + s.getTime() + " now=" + getTime());
        }
        if (Math.abs(s.getX() - getX()) > 1e-9 || Math.abs(s.getY() - getY()) > 1e-9
                || Math.abs(s.getEnergy() - getEnergy()) > 1e-9
                || Math.abs(s.getHeading() - getHeading()) > 1e-9) {
            violation("I3", "status=(" + s.getX() + "," + s.getY() + "," + s.getEnergy() + "," + s.getHeading()
                    + ") getters=(" + getX() + "," + getY() + "," + getEnergy() + "," + getHeading() + ")");
        }
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent e) {
        record("Sc", e.getTime());
        double gunTurn = robocode.util.Utils.normalRelativeAngleDegrees(getHeading() + e.getBearing() - getGunHeading());
        setTurnGunRight(gunTurn);
        if (getGunHeat() == 0) {
            setFire(1.5);
        }
    }

    @Override
    public void onHitWall(HitWallEvent e) {
        record("HW", e.getTime());
    }

    @Override
    public void onHitRobot(HitRobotEvent e) {
        record("HR", e.getTime());
    }

    @Override
    public void onHitByBullet(HitByBulletEvent e) {
        record("HB", e.getTime());
    }

    @Override
    public void onBulletHit(BulletHitEvent e) {
        record("BH", e.getTime());
        bulletHitSinceCheck = true;
    }

    @Override
    public void onBulletMissed(BulletMissedEvent e) {
        record("BM", e.getTime());
    }

    @Override
    public void onBulletHitBullet(BulletHitBulletEvent e) {
        record("BB", e.getTime());
    }

    @Override
    public void onRobotDeath(RobotDeathEvent e) {
        record("RD", e.getTime());
        robotDeathsSinceCheck++;
    }

    @Override
    public void onSkippedTurn(SkippedTurnEvent e) {
        record("Sk", e.getTime());
        skippedSinceCheck++;
    }

    @Override
    public void onCustomEvent(CustomEvent e) {
        record("Cu", e.getTime());
    }

    @Override
    public void onWin(WinEvent e) {
        record("Wi", e.getTime());
        flush();
    }

    @Override
    public void onDeath(DeathEvent e) {
        record("De", e.getTime());
        flush();
    }

    @Override
    public void onRoundEnded(RoundEndedEvent e) {
        record("RE", e.getTime());
        flush();
    }

    @Override
    public void onBattleEnded(BattleEndedEvent e) {
        record("BE", e.getTime());
        flush();
    }
}
