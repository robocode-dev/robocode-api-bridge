package conformance.leader;

import robocode.Droid;
import robocode.RobotDeathEvent;
import robocode.StatusEvent;
import robocode.TeamRobot;

/** A droid that stands still and reports what it loses in the turn its leader is destroyed. */
public class Watcher extends TeamRobot implements Droid {

    private double energy;
    private double energyBefore;

    @Override
    public void run() {
        out.println("DroidEnergy:" + Math.round(getEnergy()));
        while (true) {
            execute();
        }
    }

    @Override
    public void onStatus(StatusEvent event) {
        energyBefore = energy;
        energy = event.getStatus().getEnergy();
    }

    @Override
    public void onRobotDeath(RobotDeathEvent event) {
        if (isTeammate(event.getName()) && event.getName().contains("Leader")) {
            out.println("LeaderDeathCost:" + Math.round(energyBefore - energy) + " left " + Math.round(energy));
        }
    }
}
