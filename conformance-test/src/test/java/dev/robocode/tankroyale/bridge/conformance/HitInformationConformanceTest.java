package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-034: a robot is told the same about its hits on both engines. */
class HitInformationConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.HitInformationProbe";
    private static final String ENEMY = "sample.TrackFire";
    private static final String START_POSITIONS = "200,200,0;400,320,0";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "HitInformationProbe.java"));
    private static final Pattern BULLET = Pattern.compile("HitInformation bullet turned=(-?[\\d.]+) error=(-?[\\d.]+);");
    private static final Pattern WALL = Pattern.compile("HitInformation wall=(\\w+) error=(-?[\\d.]+);");
    private static final Pattern OWN_HIT = Pattern.compile("HitInformation ownhit late=(-?\\d+);");
    private static final double ROUNDING = 0.002;

    @Test
    @DisplayName("EVT-034 positive: the bearings of bullets and walls follow Classic's rule on both engines")
    void testEVT034_IntegrationPositive_BearingsFollowClassicsRule() {
        assertOnBothEnginesPlaced(ROBOT, SOURCE, ENEMY, START_POSITIONS, (outcome, engine) -> {
            String console = String.join("\n", outcome.consoles());
            boolean turning = false;
            for (Matcher hit = BULLET.matcher(console); hit.find(); ) {
                turning |= Math.abs(Double.parseDouble(hit.group(1))) > 1;
                assertEquals(0, Double.parseDouble(hit.group(2)), ROUNDING, hit.group() + " on " + engine);
            }
            assertTrue(turning, "no hit while the robot turned on " + engine + ": " + outcome.summary());
            Set<String> walls = new TreeSet<>();
            for (Matcher hit = WALL.matcher(console); hit.find(); ) {
                walls.add(hit.group(1));
                assertEquals(0, Double.parseDouble(hit.group(2)), ROUNDING, hit.group() + " on " + engine);
            }
            assertEquals(Set.of("bottom", "corner", "left", "right", "top"), walls, "walls hit on " + engine);
        });
    }

    @Test
    @DisplayName("EVT-034 negative: no hit by a fireBullet() waits for a later shot, on either engine")
    void testEVT034_IntegrationNegative_NoOwnHitWaitsForALaterShot() {
        assertOnBothEnginesPlaced(ROBOT, SOURCE, ENEMY, START_POSITIONS, (outcome, engine) -> {
            List<Integer> late = new ArrayList<>();
            for (Matcher hit = OWN_HIT.matcher(String.join("\n", outcome.consoles())); hit.find(); ) {
                late.add(Integer.parseInt(hit.group(1)));
            }
            assertTrue(late.size() >= 3, "too few own hits on " + engine + ": " + late);
            assertTrue(late.stream().allMatch(turns -> turns >= 0 && turns <= 1), "turns late on " + engine + ": " + late);
        });
    }
}
