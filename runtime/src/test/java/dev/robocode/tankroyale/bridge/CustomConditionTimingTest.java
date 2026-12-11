package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.Condition;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for EVT-017: a custom condition is tested once per turn, at that turn's time.
 *
 * The Bot API tests conditions every time it dispatches events, and the first time in a turn is
 * before the bridge has delivered that turn's status. These tests drive the Bot API's side of
 * that directly: the condition the peer registered is tested while the Bot API is already at
 * the next turn and the robot's last delivered status is still the previous one (AN-731).
 */
class CustomConditionTimingTest {

    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create()
                .returning("getEnergy", 71.5)
                .returning("getX", 133.25)
                .returning("getY", 466.75)
                .returning("getEnemyCount", 1)
                .returning("getRoundNumber", 3)
                .returning("getTurnNumber", 50);
        peer = new BotPeer(new StubRobot(), bot.asBot());
        // Tank Royale turn 50 is Classic time 49, the status the robot has seen.
        peer.dispatchStatusEvent(new TickEvent(50, 3, null, List.of(), List.of()));
        bot.clear();
    }

    @Test
    @DisplayName("EVT-017 positive: the condition runs once in a turn, seeing that turn's time")
    void testEVT017_UnitPositive_TestsTheConditionOncePerTurnAtThatTurnsTime() {
        List<Long> seen = new ArrayList<>();
        Condition registered = register(() -> {
            seen.add(peer.getTime());
            return peer.getTime() == 50;
        });

        // The Bot API is at turn 51 (Classic time 50) and has not yet dispatched its status.
        bot.returning("getTurnNumber", 51);
        assertTrue(registered.test(), "the condition is true at time 50 and must fire then");
        assertFalse(registered.test(), "a second test in the same turn must not fire again");
        peer.dispatchStatusEvent(new TickEvent(51, 3, null, List.of(), List.of()));
        assertFalse(registered.test(), "the turn's status does not make the turn testable again");

        assertEquals(List.of(50L), seen, "the robot's condition runs once, at the Bot API's turn");
    }

    @Test
    @DisplayName("EVT-017 negative: a condition true in one turn does not fire again in the next")
    void testEVT017_UnitNegative_DoesNotFireATurnLateBeforeTheNextStatus() {
        Condition registered = register(() -> peer.getTime() == 50);

        bot.returning("getTurnNumber", 51);
        assertTrue(registered.test(), "fires at time 50");
        peer.dispatchStatusEvent(new TickEvent(51, 3, null, List.of(), List.of()));

        // Turn 52's tick has arrived but its status is not delivered yet, so the robot's clock
        // still shows 50. Testing against that clock fired the condition a second time.
        bot.returning("getTurnNumber", 52);
        assertFalse(registered.test(), "at time 51 the condition is false and must not fire");
        assertEquals(50L, peer.getTime(), "outside a condition test the robot's clock is unchanged");
    }

    @Test
    @DisplayName("EVT-017 negative: the same turn number in a new round is tested again")
    void testEVT017_UnitNegative_TestsTheSameTurnNumberAgainInANewRound() {
        int[] runs = {0};
        Condition registered = register(() -> {
            runs[0]++;
            return false;
        });

        bot.returning("getTurnNumber", 51);
        registered.test();
        bot.returning("getRoundNumber", 4);
        registered.test();

        assertEquals(2, runs[0], "turn 51 of round 4 is a different turn from turn 51 of round 3");
    }

    private interface Check {
        boolean test();
    }

    private Condition register(Check check) {
        peer.addCustomEvent(new robocode.Condition("timed") {
            @Override
            public boolean test() {
                return check.test();
            }
        });
        return (Condition) bot.onlyCall("addCustomEvent").args[0];
    }
}
