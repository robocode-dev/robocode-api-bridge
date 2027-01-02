package conformance.probes;

import robocode.AdvancedRobot;

/**
 * Reports the gun heat until the first shot of a round, and the time of that shot. In every other round it asks for the
 * shot in each turn, also while the gun is hot.
 */
public class FirstShotProbe extends AdvancedRobot {

    @Override
    public void run() {
        boolean waits = getRoundNum() % 2 == 0;
        while (true) {
            long time = getTime();
            double heat = getGunHeat();
            out.println("FirstShot heat " + time + "=" + heat + ";");
            if ((!waits || heat == 0) && setFireBullet(1) != null) {
                out.println("FirstShot " + (waits ? "waited" : "asked") + "=" + time + ";");
                break;
            }
            execute();
        }
        while (true) {
            execute();
        }
    }
}
