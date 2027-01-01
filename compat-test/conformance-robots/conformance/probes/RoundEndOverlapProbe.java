package conformance.probes;

import robocode.AdvancedRobot;
import robocode.BattleEndedEvent;
import robocode.RobotDeathEvent;
import robocode.RoundEndedEvent;
import robocode.ScannedRobotEvent;
import robocode.util.Utils;

/**
 * Shoots an enemy that stands still, and calculates for a while when it is destroyed, which is in the last turn of the
 * round. When a round and the battle end, it tells whether it was in the middle of that, which it can only be when two
 * threads run its code. It does not calculate in the last round, because its process can be ended as soon as the battle is
 * over.
 */
public class RoundEndOverlapProbe extends AdvancedRobot {
    private static final long WORK_NANOS = 40000000L;

    private volatile boolean working;

    @Override
    public void run() {
        setAdjustRadarForGunTurn(true);
        setTurnRadarRight(Double.POSITIVE_INFINITY);
        while (true) {
            execute();
        }
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        setTurnGunRight(Utils.normalRelativeAngleDegrees(getHeading() + event.getBearing() - getGunHeading()));
        setFire(3);
    }

    @Override
    public void onRobotDeath(RobotDeathEvent event) {
        if (getRoundNum() == getNumRounds() - 1) return;
        working = true;
        long end = System.nanoTime() + WORK_NANOS;
        while (System.nanoTime() < end) {
            Math.sqrt(end);
        }
        working = false;
        out.println("RoundEndOverlap:worked=" + getRoundNum() + ";");
    }

    @Override
    public void onRoundEnded(RoundEndedEvent event) {
        out.println("RoundEndOverlap:round=" + event.getRound() + ":working=" + working + ";");
    }

    @Override
    public void onBattleEnded(BattleEndedEvent event) {
        out.println("RoundEndOverlap:battle:working=" + working + ";");
    }
}
