package conformance.probes;

import robocode.AdvancedRobot;

/** Fires as soon as the gun is ready, with powers 3, 2 and 1 in turn, and reports the turns from each shot to the next. */
public class GunCoolingProbe extends AdvancedRobot {

    private static final int REPORTED_SHOTS = 9;

    @Override
    public void run() {
        long lastShot = -1;
        int shots = 0;
        while (true) {
            if (getGunHeat() == 0 && getEnergy() > 5) {
                int power = 3 - shots % 3;
                if (lastShot >= 0 && shots <= REPORTED_SHOTS) {
                    int lastPower = 3 - (shots - 1) % 3;
                    out.println("ShotInterval:" + lastPower + "=" + (getTime() - lastShot));
                }
                lastShot = getTime();
                shots++;
                setFire(power);
            }
            execute();
        }
    }
}
