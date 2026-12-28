package dev.robocode.tankroyale.bridge;

import robocode.Rules;

/**
 * The body turn that Classic takes from the turn a radar has left, when the radar is independent of the body but follows
 * a gun that is independent of the body too. The gun has already made up for the body's turn, so such a radar turns
 * against the body. Tank Royale's server did the same up to 1.7.0. Later servers do not, so the bridge does it for them.
 */
final class RadarBodyTurn {

    private RadarBodyTurn() {
    }

    /**
     * The turn the server will give the body. It turns the body before it changes the speed, as Classic does.
     *
     * @param turnRate the turn the body is asked to make
     * @param speed    the current speed, which limits the turn
     */
    static double bodyTurn(double turnRate, double speed) {
        double maxTurnRate = Rules.getTurnRate(speed);
        return Math.max(-maxTurnRate, Math.min(maxTurnRate, turnRate));
    }
}
