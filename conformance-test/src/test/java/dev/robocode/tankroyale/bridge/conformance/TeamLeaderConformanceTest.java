package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * Acceptance evidence for TEAM-009: the first member of an imported team is its leader, with Classic's rules. A member
 * of the fixture fires at its own leader until it is destroyed, while a droid reports what that costs it.
 */
class TeamLeaderConformanceTest extends ConformanceTestBase {

    private static final String TEAM = "conformance.leader.LeaderFixture";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "leader"));
    private static final int TEAM_INSTANCES = 2;
    private static final Pattern COST = Pattern.compile("LeaderDeathCost:(\\d+) left (\\d+)");

    @Test
    @DisplayName("TEAM-009: the leader starts with 200 energy, and each teammate loses 30 when it is destroyed")
    void testTEAM009_IntegrationPositive_TheLeaderHasClassicsRules() {
        assertOnBothEnginesTeam(TEAM, SOURCE, (outcome, engine) -> {
            assumeLeadersExist(outcome, engine);
            assertEquals(TEAM_INSTANCES * configuredRounds(), outcome.countOf("LeaderEnergy:200"),
                    () -> "not every leader started with 200 energy on " + engine + " (" + outcome.summary() + ")");
            assertTrue(outcome.anyConsoleContains("LeaderDeathCost:"),
                    () -> "no leader was destroyed on " + engine + " (" + outcome.summary() + ")");
            for (String console : outcome.consoles()) {
                var cost = COST.matcher(console);
                while (cost.find()) {
                    int lost = Integer.parseInt(cost.group(1));
                    int left = Integer.parseInt(cost.group(2));
                    String line = cost.group();
                    assertTrue(lost == 30 || lost < 30 && left == 0, () -> line + " on " + engine);
                }
            }
        });
    }

    @Test
    @DisplayName("TEAM-009 negative: the other members start with the usual energy")
    void testTEAM009_IntegrationNegative_OtherMembersStartAsUsual() {
        assertOnBothEnginesTeam(TEAM, SOURCE, (outcome, engine) -> {
            int expected = TEAM_INSTANCES * configuredRounds();
            assertEquals(expected, outcome.countOf("MemberEnergy:100"),
                    () -> "a member that is not the leader started with other energy on " + engine
                            + " (" + outcome.summary() + ")");
            assertEquals(expected, outcome.countOf("DroidEnergy:120"),
                    () -> "the droid started with other energy on " + engine + " (" + outcome.summary() + ")");
        });
    }

    private static void assumeLeadersExist(BattleOutcome outcome, Engine engine) {
        assumeFalse(engine == Engine.BRIDGE && outcome.runnerAtMost(1, 7, 0),
                "Tank Royale has team leaders from 1.8.0");
    }
}
