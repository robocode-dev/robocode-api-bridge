package dev.robocode.tankroyale.bridge;

import java.util.regex.Pattern;

/**
 * The oldest Tank Royale server the bridge works with. Tank Royale 1.8.0 corrected many rules that differed from
 * Classic's, and the bridge allows for none of the older ones.
 */
final class ServerVersion {

    /** The command states the same version, from its {@code compatibility.properties}. */
    static final String MINIMUM = "1.8.0";

    private static final Pattern VERSION = Pattern.compile("^(\\d+)\\.(\\d+)\\.");

    private ServerVersion() {
    }

    /** Whether the version is known and older than the minimum. */
    static boolean isTooOld(String version) {
        if (version == null) return false;
        var matcher = VERSION.matcher(version);
        if (!matcher.find()) return false;
        int major = Integer.parseInt(matcher.group(1));
        return major < 1 || major == 1 && Integer.parseInt(matcher.group(2)) < 8;
    }
}
