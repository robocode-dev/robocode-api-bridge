package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.DeathEvent;
import dev.robocode.tankroyale.botapi.events.RoundEndedEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import dev.robocode.tankroyale.botapi.events.WonRoundEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Acceptance evidence for EVT-025: when every robot has run out of energy, Classic destroys them all, while Tank Royale
 * ends the round without destroying anyone and lets the bot with the highest score win.
 */
class SpentRobotTest {

    private static final int LAST_TURN = 1450;

    private StubRobot robot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        robot = new StubRobot();
        peer = new BotPeer(robot, RecordingBot.create().returning("getMyId", 7).asBot());
    }

    /** The robot's ticks arrive, the last one with the given energy, enemies and events, and then the round ends. */
    private void endRound(double energy, int enemies, BotEvent... events) {
        peer.recordArrivedTick(tick(LAST_TURN - 1, 0.1, enemies));
        peer.recordArrivedTick(tick(LAST_TURN, energy, enemies, events));
        for (BotEvent event : events) {
            if (event instanceof WonRoundEvent) peer.dispatchWinEvent((WonRoundEvent) event);
            if (event instanceof DeathEvent) peer.dispatchDeathEvent(event);
        }
        peer.dispatchRoundEnded(new RoundEndedEvent(1, LAST_TURN, null));
    }

    private static TickEvent tick(int turn, double energy, int enemies, BotEvent... events) {
        var state = new BotState(false, energy, 200, 300, 10, 20, 30, 0, 4, 0, 0, 0, 0.4,
                enemies, null, null, null, null, null, null, null, false);
        return new TickEvent(turn, 1, state, List.of(), List.of(events));
    }

    @Test
    @DisplayName("EVT-025 positive: a robot without energy dies when the round ends with enemies left")
    void testEVT025_UnitPositive_ASpentRobotDiesWhenTheRoundEnds() {
        endRound(0, 1);

        assertEquals(List.of("onDeath"), robot.handlerCalls());
        assertEquals(LAST_TURN - 1, ((robocode.DeathEvent) robot.handlerEvents().get(0)).getTime());
    }

    @Test
    @DisplayName("EVT-025 positive: a remainder the server counts as none is no energy")
    void testEVT025_UnitPositive_ARemainderCountedAsNoneIsNoEnergy() {
        endRound(1E-9, 1);

        assertEquals(List.of("onDeath"), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-025 positive: a robot that is still handling the turn before the last one dies too")
    void testEVT025_UnitPositive_ARobotThatIsBehindDies() {
        var before = tick(LAST_TURN - 1, 0, 1);
        peer.recordArrivedTick(before);
        peer.recordArrivedTick(tick(LAST_TURN, 0, 1));
        peer.dispatchStatusEvent(before);
        int handled = robot.handlerCalls().size();
        peer.dispatchWinEvent(new WonRoundEvent(LAST_TURN));
        peer.dispatchRoundEnded(new RoundEndedEvent(1, LAST_TURN, null));

        assertEquals(List.of("onDeath"), robot.handlerCalls().subList(handled, robot.handlerCalls().size()));
    }

    @Test
    @DisplayName("EVT-025 positive: a robot dies although its onRoundEnded fails")
    void testEVT025_UnitPositive_ARobotDiesAlthoughItsRoundEndedHandlerFails() {
        var failing = new FailingRobot();
        peer = new BotPeer(failing, RecordingBot.create().returning("getMyId", 7).asBot());

        assertThrows(IllegalStateException.class, () -> endRound(0, 1));

        assertEquals(1, failing.deaths);
    }

    private static final class FailingRobot extends robocode.AdvancedRobot {
        private int deaths;

        @Override
        public void onRoundEnded(robocode.RoundEndedEvent event) {
            throw new IllegalStateException("in onRoundEnded");
        }

        @Override
        public void onDeath(robocode.DeathEvent event) {
            deaths++;
        }
    }

    @Test
    @DisplayName("EVT-025 negative: nobody wins a round where every robot has run out of energy")
    void testEVT025_UnitNegative_NobodyWinsWhenEveryRobotIsSpent() {
        endRound(0, 1, new WonRoundEvent(LAST_TURN));

        assertEquals(List.of("onDeath"), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-025 negative: a robot without energy still wins when it is the last one")
    void testEVT025_UnitNegative_TheLastRobotWinsWithoutEnergy() {
        endRound(0, 0, new WonRoundEvent(LAST_TURN));

        assertEquals(List.of("onWin"), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-025 negative: a destroyed robot dies once")
    void testEVT025_UnitNegative_ADestroyedRobotDiesOnce() {
        endRound(0, 1, new DeathEvent(LAST_TURN));

        assertEquals(List.of("onDeath"), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-025 negative: a robot with energy left does not die")
    void testEVT025_UnitNegative_ARobotWithEnergyLives() {
        endRound(0.2, 1);

        assertEquals(List.of(), robot.handlerCalls());
    }
}
