package conformance.leader;

import robocode.RobotDeathEvent;
import robocode.ScannedRobotEvent;
import robocode.TeamRobot;
import robocode.util.Utils;

/** Fires at its own leader, so that the leader is destroyed before the battle between the teams decides anything. */
public class Attacker extends TeamRobot {

    private boolean leaderDead;

    @Override
    public void run() {
        out.println("MemberEnergy:" + Math.round(getEnergy()));
        while (true) {
            if (getRadarTurnRemaining() == 0) {
                setTurnRadarRight(360);
            }
            execute();
        }
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        if (leaderDead || !isTeammate(event.getName()) || !event.getName().contains("Leader")) {
            return;
        }
        double bearing = getHeadingRadians() + event.getBearingRadians();
        setTurnGunRightRadians(Utils.normalRelativeAngle(bearing - getGunHeadingRadians()));
        setTurnRadarRightRadians(2 * Utils.normalRelativeAngle(bearing - getRadarHeadingRadians()));
        if (getGunHeat() == 0 && Math.abs(getGunTurnRemaining()) < 1) {
            setFire(3);
        }
    }

    @Override
    public void onRobotDeath(RobotDeathEvent event) {
        if (isTeammate(event.getName()) && event.getName().contains("Leader")) {
            leaderDead = true;
        }
    }
}
