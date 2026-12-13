package dev.robocode.tankroyale.bridge.sandbox;

/** Lets tests in other packages start from a fresh sandbox, as every test shares the one {@link RobotSandbox}. */
public final class SandboxTestAccess {

    private SandboxTestAccess() {
    }

    public static void reset() {
        RobotSandbox.get().reset();
    }
}
