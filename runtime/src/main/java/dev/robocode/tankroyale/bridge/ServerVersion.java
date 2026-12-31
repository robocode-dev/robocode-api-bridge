package dev.robocode.tankroyale.bridge;

import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * The oldest Tank Royale server the bridge works with. Tank Royale 1.8.0 corrected many rules that differed from
 * Classic's, and the bridge allows for none of the older ones.
 */
final class ServerVersion {

    /** The command states the same version, from its {@code compatibility.properties}. */
    static final String MINIMUM = "1.8.0";

    private static final Pattern VERSION = Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)");

    private ServerVersion() {
    }

    /** Whether the version is known and older than the minimum. */
    static boolean isTooOld(String version) {
        int[] server = numbers(version);
        return server != null && Arrays.compare(server, numbers(MINIMUM)) < 0;
    }

    private static int[] numbers(String version) {
        if (version == null) return null;
        var matcher = VERSION.matcher(version);
        if (!matcher.find()) return null;
        return new int[] {Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(3))};
    }
}
