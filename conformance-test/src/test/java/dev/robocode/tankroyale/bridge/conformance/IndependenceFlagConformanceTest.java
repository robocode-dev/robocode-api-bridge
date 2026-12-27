package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for ROUTE-017 — the flags that make the gun and the radar independent of what carries them have
 * the same effect on both engines, in every combination and also when a robot has not set them all.
 */
class IndependenceFlagConformanceTest extends ConformanceTestBase {

    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "IndependenceFlagProbe.java"));

    @Test
    @DisplayName("ROUTE-017 positive: every combination of the independence flags turns the gun and radar as on Classic")
    void testROUTE017_IntegrationPositive_IndependenceFlagsHaveClassicsEffect() {
        assertOnBothEngines("conformance.probes.IndependenceFlagProbe", SOURCE, "sample.Target", (outcome, engine) -> {
            List<String> lines = outcome.consoles().stream().flatMap(String::lines)
                    .filter(line -> line.startsWith("FLAGS ")).collect(Collectors.toList());
            assertTrue(lines.contains("FLAGS round 5: done"),
                    () -> "the probe did not finish five rounds on " + engine + ": " + outcome.summary());
            for (int round = 1; round <= 5; round++) {
                assertEquals(String.join("\n", expected(round)), String.join("\n", linesOf(lines, round)),
                        engine + ", round " + round);
            }
        });
    }

    private static List<String> linesOf(List<String> lines, int round) {
        String prefix = "FLAGS round " + round + ": ";
        return lines.stream().filter(line -> line.startsWith(prefix)).map(line -> line.substring(prefix.length()))
                .collect(Collectors.toList());
    }

    private static List<String> expected(int round) {
        List<String> expected = new java.util.ArrayList<>();
        for (boolean gunForBody : new boolean[] {false, true}) {
            String gun = ", gunForBody=" + gunForBody;
            switch (round) {
                case 1:
                    expected.add("none set" + gun + turns(false, false, gunForBody));
                    break;
                case 2: // the flag for the gun also decides the one for the body, which the robot has not set
                    expected.add("only radarForGun=true" + gun + turns(true, true, gunForBody));
                    break;
                case 3:
                    expected.add("radarForGun=true, then false" + gun + turns(false, false, gunForBody));
                    break;
                case 4:
                    expected.add("radarForBody=false, then radarForGun=true" + gun + turns(false, true, gunForBody));
                    break;
                default:
                    expected.add("radarForBody=true, then radarForGun=false" + gun + turns(true, false, gunForBody));
            }
        }
        for (int i = 0; i < 8; i++) {
            boolean gunForBody = (i & 1) != 0;
            boolean radarForBody = (i & 2) != 0;
            boolean radarForGun = (i & 4) != 0;
            expected.add("all set, radarForBody=" + radarForBody + ", radarForGun=" + radarForGun
                    + ", gunForBody=" + gunForBody + turns(radarForBody, radarForGun, gunForBody));
        }
        expected.add("done");
        return expected;
    }

    // The body turns 8 degrees and carries the gun and the radar. The gun turns 10 and carries the radar. A flag turns a
    // part back by what the part below it turned, and a gun that turns back counts as a gun that turns.
    private static String turns(boolean radarForBody, boolean radarForGun, boolean gunForBody) {
        int body = 8;
        int gunItself = 10 - (gunForBody ? body : 0);
        int radarItself = -(radarForBody ? body : 0) - (radarForGun ? gunItself : 0);
        return ": gun " + (body + gunItself) + ", radar " + (body + gunItself + radarItself);
    }
}
