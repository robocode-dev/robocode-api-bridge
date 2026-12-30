package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-029: the order in which a robot gets the events of the turn it is destroyed in. */
class LastTurnConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "conformance.probes.LastTurnProbe";
    private static final String ENEMY = "sample.Walls";
    private static final Path SOURCE = ConformanceHarness.repoRoot()
            .resolve("compat-test/conformance-robots/conformance/probes/LastTurnProbe.java");
    private static final String MELEE_ROBOT = "conformance.probes.MeleeDeathProbe";
    private static final Path MELEE_SOURCE = ConformanceHarness.repoRoot()
            .resolve("compat-test/conformance-robots/conformance/probes/MeleeDeathProbe.java");
    private static final int MELEE_PARTICIPANTS = 6;
    private static final Pattern MELEE_DEATH = Pattern.compile("MeleeDeath:round=\\d+:([^;:]*):(\\d+);");
    private static final Pattern LAST_TURN = Pattern.compile("LastTurn:round=(\\d+):([^;]*);");

    @Test
    @DisplayName("EVT-029 positive: a robot gets its death after the bullet that destroyed it")
    void testEVT029_IntegrationPositive_TheDeathComesAfterTheHit() {
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            int hits = 0;
            for (int round = 0; round < configuredRounds(); round++) {
                List<String> turns = lastTurns(outcome, round);
                assertEquals(1, turns.size(), "deaths in round " + round + " on " + engine + ": " + turns
                        + " (" + outcome.summary() + ")");
                String turn = turns.get(0);
                assertTrue(turn.startsWith("status,") && turn.endsWith(",death"),
                        "round " + round + " on " + engine + ": " + turn);
                if (turn.contains("hit")) hits++;
            }
            assertTrue(hits > 0, "no bullet destroyed the robot on " + engine);
        });
    }

    @Test
    @DisplayName("EVT-029 negative: a destroyed robot does not go on after a blocking call, and nothing follows its death")
    void testEVT029_IntegrationNegative_ADestroyedRobotDoesNotGoOn() {
        assertTrue(configuredRounds() > 1, "the robot makes the call only from the second round on");
        assertOnBothEngines(ROBOT, SOURCE, ENEMY, (outcome, engine) -> {
            for (int round = 0; round < configuredRounds(); round++) {
                for (String turn : lastTurns(outcome, round)) {
                    assertTrue(!turn.contains("turned") && !turn.contains("after the death"),
                            "round " + round + " on " + engine + ": " + turn);
                }
            }
        });
    }

    @Test
    @DisplayName("EVT-029 negative: in a battle that goes on, a destroyed robot is not told what its last bullets hit")
    void testEVT029_IntegrationNegative_NothingFollowsTheDeathInMelee() {
        assertOnBothEngines(MELEE_ROBOT, MELEE_SOURCE, MELEE_PARTICIPANTS, (outcome, engine) -> {
            int shotDown = 0;
            int bulletsInTheAir = 0;
            for (String console : outcome.consoles()) {
                Matcher matcher = MELEE_DEATH.matcher(console);
                while (matcher.find()) {
                    String turn = matcher.group(1);
                    assertTrue(turn.startsWith("status,") && turn.endsWith(",death"),
                            "on " + engine + ": " + turn);
                    if (turn.endsWith(",hit,death")) shotDown++; // the others die of Tank Royale's inactivity rule
                    bulletsInTheAir += Integer.parseInt(matcher.group(2));
                }
            }
            assertTrue(shotDown > 0 && bulletsInTheAir > 0, "no robot was shot down with bullets in the air on " + engine
                    + " (" + shotDown + " shot down, " + outcome.summary() + ")");
        });
    }

    private static List<String> lastTurns(BattleOutcome outcome, int round) {
        List<String> turns = new ArrayList<>();
        for (String console : outcome.consoles()) {
            Matcher matcher = LAST_TURN.matcher(console);
            while (matcher.find()) {
                if (Integer.parseInt(matcher.group(1)) == round) turns.add(matcher.group(2));
            }
        }
        return turns;
    }
}
