package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for ROUTE-017 — a robot's commands do the same to it on both engines. */
class CommandEffectConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.CommandEffectProbe";
    private static final String ENEMY = "sample.Target";
    private static final String START_POSITIONS = "300,300,0;650,450,0";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "probes", "CommandEffectProbe.java"));

    @Test
    @DisplayName("ROUTE-017 positive: turns, moves and shots have the effect they have on Classic")
    void testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect() {
        Map<Engine, List<String>> effects = effects();
        assertEquals(String.join("\n", effects.get(Engine.CLASSIC)), String.join("\n", effects.get(Engine.BRIDGE)));
    }

    @Test
    @DisplayName("ROUTE-017 negative: no shot costs more than it is worth, and no limit survives its round")
    void testROUTE017_IntegrationNegative_NoExcessCostAndNoLimitFromTheFormerRound() {
        effects().forEach((engine, lines) -> {
            assertEquals(List.of(), lines.stream().filter(line -> line.contains(" costs = "))
                    .filter(line -> valueOf(line) > 3).collect(Collectors.toList()), engine.toString());
            assertEquals(List.of(), lines.stream().filter(line -> line.contains(": fresh turn = "))
                    .filter(line -> valueOf(line) < 10).collect(Collectors.toList()), engine.toString());
        });
    }

    private Map<Engine, List<String>> effects() {
        Map<Engine, List<String>> effects = new EnumMap<>(Engine.class);
        assertOnBothEnginesPlaced(ROBOT, SOURCE, ENEMY, START_POSITIONS, (outcome, engine) -> {
            List<String> lines = outcome.consoles().stream().flatMap(String::lines)
                    .filter(line -> line.startsWith("EFFECT ")).collect(Collectors.toList());
            assertTrue(lines.stream().anyMatch(line -> line.startsWith("EFFECT round 2: blocking gun and radar turns")),
                    () -> "the probe did not finish two rounds on " + engine + ": " + outcome.summary());
            effects.put(engine, lines);
        });
        return effects;
    }

    private static double valueOf(String line) {
        return Double.parseDouble(line.substring(line.lastIndexOf('=') + 1).trim());
    }
}
