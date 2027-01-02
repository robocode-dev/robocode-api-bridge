package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-040: a scan says the same on both engines when the robot handles it late. */
class LateScanConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.LateScanProbe";
    private static final String ENEMY = "sample.SittingDuck";
    private static final String START_POSITIONS = "300,300,0;500,400,0";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "LateScanProbe.java"));
    private static final Pattern SCAN = Pattern.compile("LateScan late=(\\d+) enemy=(-?[\\d.]+),(-?[\\d.]+);");

    @Test
    @DisplayName("EVT-040 positive: a scan handled in its own turn says where the enemy is, on both engines")
    void testEVT040_IntegrationPositive_AScanOnTimeSaysWhereTheEnemyIs() {
        assertScansFindTheEnemy(false);
    }

    @Test
    @DisplayName("EVT-040 negative: a scan handled late is not seen from where the robot has come to, on either engine")
    void testEVT040_IntegrationNegative_ALateScanIsNotSeenFromTheNewPlace() {
        assertScansFindTheEnemy(true);
    }

    private void assertScansFindTheEnemy(boolean late) {
        assertOnBothEnginesPlaced(ROBOT, SOURCE, ENEMY, START_POSITIONS, (outcome, engine) -> {
            int scans = 0;
            for (Matcher scan = SCAN.matcher(String.join("\n", outcome.consoles())); scan.find(); ) {
                if (late != Integer.parseInt(scan.group(1)) > 0) continue;
                scans++;
                assertEquals(500, Double.parseDouble(scan.group(2)), 0.02, scan.group() + " on " + engine);
                assertEquals(400, Double.parseDouble(scan.group(3)), 0.02, scan.group() + " on " + engine);
            }
            assertTrue(scans >= 3, "only " + scans + " such scans on " + engine + ": " + outcome.summary());
        });
    }
}
