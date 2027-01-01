package conformance.leader;

import robocode.TeamRobot;

/** The first member of the team. It stands still until its own teammate has destroyed it. */
public class Leader extends TeamRobot {

    @Override
    public void run() {
        out.println("LeaderEnergy:" + Math.round(getEnergy()));
        while (true) {
            execute();
        }
    }
}
