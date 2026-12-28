package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.events.BotDeathEvent;
import dev.robocode.tankroyale.botapi.events.SkippedTurnEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.StatusEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * EVT-019: the status of a turn can come late, because an older event waits before it in the Bot API's queue. Each test
 * plays the Bot API's part of {@code go()}: turns arrive, and their ticks are dispatched at once, late or never.
 */
class LateStatusTest {

    private RecordingBot bot;
    private StubRobot robot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create().returning("getRoundNumber", 1).returning("getEnergy", 80.0);
        robot = new StubRobot();
        peer = new BotPeer(robot, bot.asBot());
        arrive(1);
        peer.beginRoundRun();
        peer.dispatchInitialStatusEvent();
        peer.sendTurn(() -> {
            arrive(2);
            dispatch(2);
        });
    }

    @Test
    @DisplayName("EVT-019 positive: a status that comes a turn late still arrives, with the state of its own turn")
    void testEVT019_UnitPositive_DeliversALateStatusWithItsOwnState() {
        peer.sendTurn(() -> arrive(3));
        peer.sendTurn(() -> {
            arrive(4);
            dispatch(3);
            dispatch(4);
        });

        assertEquals(List.of(0.0, 1.0, 2.0, 3.0), statuses(event -> event.getStatus().getTime()));
        assertEquals(List.of(0.0, 1.0, 2.0, 3.0), statuses(StatusEvent::getTime));
        assertEquals(List.of(100.0, 200.0, 300.0, 400.0), statuses(event -> event.getStatus().getX()));
        assertEquals(List.of(19.0, 18.0, 17.0, 16.0), statuses(event -> event.getStatus().getOthers()));
    }

    @Test
    @DisplayName("EVT-019 positive: a late status that is dispatched before the next turn is sent takes no status from that turn")
    void testEVT019_UnitPositive_DeliversTheLateStatusAndTheNewOneInOneCall() {
        peer.sendTurn(() -> arrive(3));
        peer.sendTurn(() -> {
            dispatch(3);
            arrive(4);
            dispatch(4);
        });

        assertEquals(List.of(0.0, 1.0, 2.0, 3.0), statuses(StatusEvent::getTime));
    }

    @Test
    @DisplayName("EVT-019 positive: the time and the count of others move on when the call returns without a status")
    void testEVT019_UnitPositive_TimeAndOthersDoNotWaitForTheStatus() {
        peer.sendTurn(() -> arrive(3));

        assertEquals(2, peer.getTime());
        assertEquals(17, peer.getOthers());

        peer.sendTurn(() -> {
            arrive(4);
            dispatch(3);
            assertEquals(3, peer.getTime(), "a late status does not turn the time back");
            assertEquals(16, peer.getOthers(), "a late status does not turn the count back");
        });
    }

    @Test
    @DisplayName("EVT-019 positive: a team robot counts a death at once, though the turn's events wait")
    void testEVT019_UnitPositive_ATeamRobotCountsADeathBeforeItIsDispatched() {
        bot.returning("getMyId", 7).returning("getTeammateIds", Set.of(3, 4));
        TickEvent death = new TickEvent(3, 1, null, List.of(), List.of(new BotDeathEvent(3, 4)));
        int others = peer.getOthers();

        peer.sendTurn(() -> {
            peer.recordArrivedTick(death);
            assertEquals(others, peer.getOthers(), "a death that has only arrived does not count yet");
            arrive(3);
        });
        assertEquals(others - 2, peer.getOthers(), "an enemy and a teammate are gone: the robot has executed into the turn of the death");

        peer.sendTurn(() -> {
            peer.recordArrivedTick(new TickEvent(4, 1, null, List.of(), List.of(new BotDeathEvent(4, 3))));
            arrive(4);
            peer.dispatchStatusEvent(death);
            dispatch(4);
        });
        assertEquals(others - 4, peer.getOthers());
        assertEquals(List.of(others - 2.0, others - 4.0), statuses(event -> event.getStatus().getOthers())
                .subList(2, 4), "each status has the count of its own turn");
    }

    @Test
    @DisplayName("EVT-019 negative: deaths before a late start are not subtracted twice from a team robot's others")
    void testEVT019_UnitNegative_CountsDeathsBeforeALateStartOnce() {
        bot.returning("getMyId", 7).returning("getTeammateIds", Set.of(3, 4));
        BotPeer latePeer = new BotPeer(robot = new StubRobot(), bot.asBot());
        latePeer.beginRoundRun();
        latePeer.recordArrivedTick(new TickEvent(5, 1, null, List.of(),
                List.of(new BotDeathEvent(5, 11), new BotDeathEvent(5, 3))));
        arrive(10); // 10 enemies are left, and one of the two teammates
        latePeer.dispatchInitialStatusEvent();
        assertEquals(11, latePeer.getOthers());

        latePeer.sendTurn(() -> arrive(11));

        assertEquals(10, latePeer.getOthers(), "one enemy fewer than at the start");
        assertEquals(List.of(11.0), statuses(event -> event.getStatus().getOthers()));
    }

    @Test
    @DisplayName("EVT-019 positive: a team member that is no TeamRobot also learns of a death as its tick arrives")
    void testEVT019_UnitPositive_EveryRobotLearnsOfADeathAsItArrives() throws ReflectiveOperationException {
        Bot realBot = new Bot(BotInfo.builder().setName("death").setVersion("1").addAuthor("test").build()) { };
        BotPeer realPeer = new BotPeer(new StubRobot(), realBot);
        Object handler = BotApiTickHook.onNextTurnHandler(realBot);
        var publish = handler.getClass().getDeclaredMethod("publish", Object.class);
        publish.setAccessible(true);

        publish.invoke(handler, new TickEvent(3, 1, null, List.of(), List.of(new BotDeathEvent(3, 4))));

        assertEquals(Map.of(4, 3), realPeer.arrivedDeaths());
    }

    @Test
    @DisplayName("EVT-019 positive: a turn that ended inside a handler gives its status after the handler")
    void testEVT019_UnitPositive_DeliversTheStatusOfATurnThatEndedInAHandler() {
        peer.sendTurn(() -> {
            arrive(3);
            dispatch(3);
            peer.sendTurn(() -> arrive(4)); // a blocking call in the handler of an event of turn 3
            assertEquals(3, peer.getTime());
            dispatch(4);
        });

        assertEquals(List.of(0.0, 1.0, 2.0, 3.0), statuses(StatusEvent::getTime));
    }

    @Test
    @DisplayName("EVT-019 positive: a turn that ended with an interrupted handler keeps its status and time")
    void testEVT019_UnitPositive_KeepsTheTurnThatInterruptedAHandler() {
        peer.sendTurn(() -> {
            arrive(3);
            dispatch(3);
            assertThrows(IllegalStateException.class, () -> peer.sendTurn(() -> {
                arrive(4);
                throw new IllegalStateException("interrupted");
            }));
            assertEquals(3, peer.getTime());
            dispatch(4);
        });

        assertEquals(List.of(0.0, 1.0, 2.0, 3.0), statuses(StatusEvent::getTime));
    }

    @Test
    @DisplayName("EVT-019 negative: turns the robot was too slow for give no status")
    void testEVT019_UnitNegative_GivesNoStatusForATurnTheRobotWasTooSlowFor() {
        arrive(3); // while the robot is still thinking about turn 2
        arrive(4);
        assertEquals(1, peer.getTime(), "a turn that arrives does not move the time by itself");

        peer.sendTurn(() -> {
            dispatch(3);
            dispatch(4);
            arrive(5);
            dispatch(5);
        });

        assertEquals(List.of(0.0, 1.0, 4.0), statuses(StatusEvent::getTime));
    }

    @Test
    @DisplayName("EVT-019 negative: turns that pass before the robot's first call in a round give no status")
    void testEVT019_UnitNegative_GivesNoStatusForATurnBeforeTheFirstCall() {
        BotPeer slowPeer = new BotPeer(robot = new StubRobot(), bot.asBot());
        arrive(1);
        slowPeer.beginRoundRun();
        slowPeer.dispatchInitialStatusEvent();
        arrive(3); // while the robot is still thinking about turn 1

        slowPeer.sendTurn(() -> {
            slowPeer.dispatchStatusEvent(new TickEvent(3, 1, null, List.of(), List.of()));
            arrive(4);
            slowPeer.dispatchStatusEvent(new TickEvent(4, 1, null, List.of(), List.of()));
        });

        assertEquals(List.of(0.0, 3.0), statuses(StatusEvent::getTime));
    }

    @Test
    @DisplayName("EVT-019 positive: a handler that runs before the status also sees the new time")
    void testEVT019_UnitPositive_AHandlerBeforeTheStatusSeesTheNewTime() {
        peer.sendTurn(() -> {
            arrive(3);
            peer.dispatchSkippedTurnEvent(new SkippedTurnEvent(2));
            assertEquals(2, peer.getTime());
            dispatch(3);
        });

        assertEquals(List.of(0.0, 1.0, 2.0), statuses(StatusEvent::getTime));
    }

    @Test
    @DisplayName("EVT-019 negative: a turn gives no second status, and no status in the next round")
    void testEVT019_UnitNegative_GivesNoStatusTwiceOrInTheNextRound() {
        peer.sendTurn(() -> arrive(3));
        dispatch(3);
        dispatch(3);
        assertEquals(List.of(0.0, 1.0, 2.0), statuses(StatusEvent::getTime));

        peer.sendTurn(() -> arrive(4));
        arrive(1);
        peer.beginRoundRun();
        assertEquals(0, peer.getTime(), "the time of the round before is over");
        dispatch(4);
        assertEquals(List.of(0.0, 1.0, 2.0), statuses(StatusEvent::getTime));
    }

    /** The Bot API is at the turn; the robot's x tells the turn, and one opponent is gone in each. */
    private void arrive(int turn) {
        bot.returning("getTurnNumber", turn).returning("getX", 100.0 * turn).returning("getEnemyCount", 20 - turn);
    }

    private void dispatch(int turn) {
        peer.dispatchStatusEvent(new TickEvent(turn, 1, null, List.of(), List.of()));
    }

    private List<Double> statuses(ToDoubleFunction<StatusEvent> value) {
        return robot.handlerEvents().stream().filter(StatusEvent.class::isInstance)
                .map(event -> value.applyAsDouble((StatusEvent) event)).collect(Collectors.toList());
    }
}
