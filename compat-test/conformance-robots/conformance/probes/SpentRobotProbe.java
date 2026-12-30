package conformance.probes;

import robocode.AdvancedRobot;
import robocode.DeathEvent;
import robocode.RobotDeathEvent;
import robocode.RoundEndedEvent;
import robocode.StatusEvent;
import robocode.WinEvent;

/**
 * Stands still until the inactivity rule has taken all its energy, and notes what it is told at the end of the round. It
 * prints the notes when the next round starts, because Classic can leave out what a robot prints in a round's last turn.
 * It also tries to turn when it dies, which must not keep it from playing the next round.
 */
public class SpentRobotProbe extends AdvancedRobot {
    /** What the robot was told in earlier rounds; the robot itself is made anew for each round. */
    private static String told = "";

    private double energy;

    @Override
    public void run() {
        out.print(told);
        told = "";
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
        told += "Told:round=" + getRoundNum() + ":t=" + getTime() + ":" + event + ":energy=" + energy + "\n";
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
