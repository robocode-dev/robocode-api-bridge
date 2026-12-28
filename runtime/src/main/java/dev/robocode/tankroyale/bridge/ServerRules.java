package dev.robocode.tankroyale.bridge;

import java.util.regex.Pattern;

/**
 * The rules of Tank Royale's server that depend on its version. Tank Royale 1.8.0 corrected some that the bridge has to
 * allow for on the older servers it also works with.
 */
final class ServerRules {

    private static final Pattern VERSION = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)");

    private ServerRules() {
    }

    /**
     * Whether the server takes the body's turn from a radar that follows an independent gun, and counts the living
     * teammates of a dead robot as its enemies. Tank Royale did both up to 1.7.0.
     */
    static boolean areFromBefore18(String serverVersion) {
        if (serverVersion == null) return false;
        var version = VERSION.matcher(serverVersion);
        if (!version.find()) return false;
        int major = Integer.parseInt(version.group(1));
        int minor = Integer.parseInt(version.group(2));
        int patch = Integer.parseInt(version.group(3));
        return major < 1 || major == 1 && (minor < 7 || minor == 7 && patch == 0);
    }
}
