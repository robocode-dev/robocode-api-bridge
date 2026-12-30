package conformance.probes;

import robocode.AdvancedRobot;
import robocode.RoundEndedEvent;
import robocode.ScannedRobotEvent;
import robocode.util.Utils;

/** Shoots an enemy that stands still, and turns when a round has ended. Tank Royale has no turn left for that then. */
public class RoundEndTurnProbe extends AdvancedRobot {
    @Override
    public void run() {
        out.println("RoundEndTurn:started=" + getRoundNum() + ";");
        while (true) {
            turnRadarRight(45);
        }
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        turnGunRight(Utils.normalRelativeAngleDegrees(getHeading() + event.getBearing() - getGunHeading()));
        fire(3);
    }

    @Override
    public void onRoundEnded(RoundEndedEvent event) {
        out.println("RoundEndTurn:ended=" + getRoundNum() + ";");
        turnRight(90);
    }
}
