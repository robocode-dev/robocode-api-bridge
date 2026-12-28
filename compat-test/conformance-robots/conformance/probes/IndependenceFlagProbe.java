package conformance.probes;

import robocode.AdvancedRobot;
import robocode.util.Utils;

import java.util.Locale;

/**
 * Sets the three flags that make the gun and the radar independent of what carries them, turns the body 8 degrees and
 * the gun 10 degrees in one turn, and prints how far the gun and the radar turned. Each round starts with a flag the
 * robot has not set itself, and then tries every combination of flags it has set.
 */
public class IndependenceFlagProbe extends AdvancedRobot {

    @Override
    public void run() {
        // A robot that loads slowly can miss its first turns on Tank Royale
        for (int i = 0; i < 10; i++) {
            execute();
        }
        String flags = setFlagsOfRound();
        for (boolean gunForBody : new boolean[] {false, true}) {
            setAdjustGunForRobotTurn(gunForBody);
            report(flags + ", gunForBody=" + gunForBody);
        }
        for (int i = 0; i < 8; i++) {
            boolean gunForBody = (i & 1) != 0;
            boolean radarForBody = (i & 2) != 0;
            boolean radarForGun = (i & 4) != 0;
            setAdjustGunForRobotTurn(gunForBody);
            setAdjustRadarForRobotTurn(radarForBody);
            setAdjustRadarForGunTurn(radarForGun);
            report("all set, radarForBody=" + radarForBody + ", radarForGun=" + radarForGun
                    + ", gunForBody=" + gunForBody);
        }
        out.println("FLAGS round " + (getRoundNum() + 1) + ": done");
        while (true) {
            execute();
        }
    }

    // What a robot can do before it has set the radar's flag for the body, or in which order it sets the two
    private String setFlagsOfRound() {
        switch (getRoundNum() % 5) {
            case 0:
                return "none set";
            case 1:
                setAdjustRadarForGunTurn(true);
                return "only radarForGun=true";
            case 2:
                setAdjustRadarForGunTurn(true);
                setAdjustRadarForGunTurn(false);
                return "radarForGun=true, then false";
            case 3:
                setAdjustRadarForRobotTurn(false);
                setAdjustRadarForGunTurn(true);
                return "radarForBody=false, then radarForGun=true";
            default:
                setAdjustRadarForRobotTurn(true);
                setAdjustRadarForGunTurn(false);
                return "radarForBody=true, then radarForGun=false";
        }
    }

    // A robot that missed a turn on a busy machine measures again
    private void report(String flags) {
        while (true) {
            long time = getTime();
            double gun = getGunHeading();
            double radar = getRadarHeading();
            setTurnRight(8);
            setTurnGunRight(10);
            execute();
            boolean oneTurn = getTime() == time + 1;
            double gunTurn = Utils.normalRelativeAngleDegrees(getGunHeading() - gun);
            double radarTurn = Utils.normalRelativeAngleDegrees(getRadarHeading() - radar);
            // The next measurement must not start with a turn that is left from this one
            setTurnRight(0);
            setTurnGunRight(0);
            setTurnRadarRight(0);
            execute();
            if (oneTurn) {
                out.println(String.format(Locale.ROOT, "FLAGS round %d: %s: gun %d, radar %d",
                        getRoundNum() + 1, flags, Math.round(gunTurn), Math.round(radarTurn)));
                return;
            }
        }
    }
}
