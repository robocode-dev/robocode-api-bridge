package dev.robocode.tankroyale.bridge;

import robocode.Rules;

import java.util.regex.Pattern;

/**
 * The body turn that Classic takes from the turn a radar has left, when the radar is independent of the body but follows
 * a gun that is independent of the body too. The gun has already made up for the body's turn, so such a radar turns
 * against the body. Tank Royale's server did the same up to 1.7.0. Later servers do not, so the bridge does it for them.
 */
final class RadarBodyTurn {

    private static final Pattern VERSION = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)");

    private RadarBodyTurn() {
    }

    /** Whether a server of this version takes the body's turn from the radar itself. */
    static boolean isMadeByServer(String serverVersion) {
        if (serverVersion == null) return false;
        var version = VERSION.matcher(serverVersion);
        if (!version.find()) return false;
        int major = Integer.parseInt(version.group(1));
        int minor = Integer.parseInt(version.group(2));
        int patch = Integer.parseInt(version.group(3));
        return major < 1 || major == 1 && (minor < 7 || minor == 7 && patch == 0);
    }

    /**
     * The turn the server will give the body. It changes the speed first, and the new speed limits the turn.
     *
     * @param turnRate    the turn the body is asked to make
     * @param speed       the current speed
     * @param targetSpeed the speed the body is asked to reach
     */
    static double bodyTurn(double turnRate, double speed, double targetSpeed) {
        double maxTurnRate = Rules.getTurnRate(newSpeed(speed, targetSpeed));
        return Math.max(-maxTurnRate, Math.min(maxTurnRate, turnRate));
    }

    // As calcNewBotSpeed() of Tank Royale's server
    private static double newSpeed(double speed, double targetSpeed) {
        if (speed < 0) return -newSpeed(-speed, -targetSpeed);
        if (speed == 0) {
            return Math.max(-Rules.ACCELERATION, Math.min(Rules.ACCELERATION, targetSpeed));
        }
        if (targetSpeed > 0) {
            double change = targetSpeed - speed;
            return speed + Math.max(-Rules.DECELERATION, Math.min(Rules.ACCELERATION, change));
        }
        return targetSpeed == 0 ? 0 : -(1 - speed / Rules.DECELERATION) * Rules.ACCELERATION;
    }
}
