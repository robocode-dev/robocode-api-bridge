package dev.robocode.tankroyale.bridge.sandbox;

import robocode.Robot;

/**
 * Stands in for a robot whose classes the sandbox refused to load. Classic keeps such a robot in the battle with its
 * energy drained, so it does nothing every round; the bridge keeps this stand-in in the battle and disables it.
 */
public final class DisabledRobot extends Robot {

    private final String robotSimpleName;

    /**
     * @param robotSimpleName the simple class name of the robot that could not be loaded, which names its data directory.
     */
    public DisabledRobot(String robotSimpleName) {
        this.robotSimpleName = robotSimpleName;
    }

    /** The simple class name of the robot that could not be loaded. */
    public String getRobotSimpleName() {
        return robotSimpleName;
    }

    @Override
    public void run() {
        // The robot could not be loaded, so it does nothing
    }
}
