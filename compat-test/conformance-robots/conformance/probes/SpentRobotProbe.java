package conformance.probes;

import robocode.AdvancedRobot;
import robocode.DeathEvent;
import robocode.RobotDeathEvent;
import robocode.RoundEndedEvent;
import robocode.StatusEvent;
import robocode.WinEvent;

/**
 * Stands still until the inactivity rule has taken all its energy, and prints what it is told at the end of the round.
 * It also tries to turn when it dies, which must not keep it from playing the next round.
 */
public class SpentRobotProbe extends AdvancedRobot {
    private double energy;

    @Override
    public void run() {
        out.println("Spent:round=" + getRoundNum() + ":started");
        while (true) {
            execute();
        }
    }

    @Override
    public void onStatus(StatusEvent event) {
        energy = event.getStatus().getEnergy();
    }

    private void told(String event) {
        out.println("Spent:round=" + getRoundNum() + ":t=" + getTime() + ":" + event + ":energy=" + energy);
    }

    @Override
    public void onDeath(DeathEvent event) {
        told("death");
        turnRight(90);
        told("turnedAfterDeath");
    }

    @Override
    public void onWin(WinEvent event) {
        told("win");
    }

    @Override
    public void onRobotDeath(RobotDeathEvent event) {
        told("robotDeath");
    }

    @Override
    public void onRoundEnded(RoundEndedEvent event) {
        told("roundEnded");
    }
}
