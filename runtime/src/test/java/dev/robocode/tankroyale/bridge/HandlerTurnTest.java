package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.BulletState;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.BulletFiredEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitBotEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitBulletEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitWallEvent;
import dev.robocode.tankroyale.botapi.events.HitWallEvent;
import dev.robocode.tankroyale.botapi.events.SkippedTurnEvent;
import dev.robocode.tankroyale.botapi.events.TeamMessageEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-036: what waits while a handler takes a turn, with the Bot API's own event queue. */
class HandlerTurnTest {

    private static final int MY_ID = 7;
    private static final int TURN = 12;

    private final StubRobot robot = new StubRobot();
    private Bot bot;
    private BotPeer peer;
    private Object internals;
    private BotApiTickHook.DispatchContext queue;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        bot = new Bot(BotInfo.builder().setName("waits").setVersion("1").addAuthor("test").build()) {
            @Override
            public void go() {
                peer.registerFiredBullet(bullet());
                peer.dispatchBulletHitEvent(new BulletHitBotEvent(TURN - 1, 9, bullet(), 16, 4));
            }
        };
        peer = new BotPeer(robot, bot);
        queue = BotApiTickHook.dispatchContext(bot);
        internals = BotApiTickHook.internals(bot);
        var clear = eventQueue().getClass().getDeclaredMethod("clear"); // as at the start of a round
        clear.setAccessible(true);
        clear.invoke(eventQueue());
        call("setMyId", Integer.class, MY_ID);
        arrive(TURN);
        // The turn has been sent and the next one is counted, so the Bot API's own code goes on without a server.
        set("lastExecuteTurnNumber", TURN);
        set("countedTurnNumber", TURN + 1);
    }

    @Test
    @DisplayName("EVT-036 positive: an event that is two turns old after a handler's turn is dropped")
    void testEVT036_UnitPositive_AnOldEventIsDropped() throws ReflectiveOperationException {
        set("thread", Thread.currentThread());
        queueEvents(new HitWallEvent(TURN - 1), new HitWallEvent(TURN));

        queue.runAs(new HitWallEvent(TURN - 2), 99, () -> assertTrue(peer.takeTurnInHandler()));

        assertEquals(List.of(TURN), waitingTurns());
    }

    @Test
    @DisplayName("EVT-036 positive: a bullet hit the bridge has held back is dropped too when it is two turns old")
    void testEVT036_UnitPositive_AnOldHeldHitIsDropped() throws ReflectiveOperationException {
        set("thread", Thread.currentThread());
        queue.runAs(new HitWallEvent(TURN - 2), 99, () -> {
            peer.fire(3); // the hit comes before fire() has returned the bullet
            peer.takeTurnInHandler();
        });

        peer.sendTurn(() -> { });

        assertEquals(List.of(), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-036 negative: a critical event and a team message stay in the queue")
    void testEVT036_UnitNegative_CriticalEventsAndTeamMessagesStay() throws ReflectiveOperationException {
        set("thread", Thread.currentThread());
        queueEvents(new SkippedTurnEvent(TURN - 1), new TeamMessageEvent(TURN - 1, "hello", 8));

        queue.runAs(new HitWallEvent(TURN - 2), 1000, () -> assertTrue(peer.takeTurnInHandler()));

        assertEquals(List.of(TURN - 1, TURN - 1), waitingTurns());
    }

    @Test
    @DisplayName("EVT-036 negative: outside a handler, or on another thread than the robot's, the Bot API takes the turn itself")
    void testEVT036_UnitNegative_TheBotApiTakesEveryOtherTurn() throws ReflectiveOperationException {
        queueEvents(new HitWallEvent(TURN - 1));
        queue.runAs(new HitWallEvent(TURN - 2), 99, () -> assertFalse(peer.takeTurnInHandler()));
        set("thread", Thread.currentThread());
        assertFalse(peer.takeTurnInHandler());

        assertEquals(List.of(TURN - 1), waitingTurns());
    }

    @Test
    @DisplayName("EVT-036 negative: a bullet the robot has fired is still known to it, however long its handler takes")
    void testEVT036_UnitNegative_AFiredBulletStaysKnown() throws ReflectiveOperationException {
        set("thread", Thread.currentThread());
        var fired = peer.setFire(3);
        assertNotNull(fired);
        queueEvents(new BulletFiredEvent(TURN - 1, bullet()));

        queue.runAs(new HitWallEvent(TURN - 2), 99, () -> assertTrue(peer.takeTurnInHandler()));

        assertSame(fired, peer.resolveOwnBullet(bullet(), null));
    }

    @Test
    @DisplayName("EVT-036 negative: a bullet whose event is dropped has still ended, with its victim")
    void testEVT036_UnitNegative_ABulletEndsWithoutItsEvent() throws ReflectiveOperationException {
        var other = new BulletState(42, 9, 3, 125, 345, 30, null);

        var hit = bulletAfterDropped(new BulletHitBotEvent(TURN - 1, 9, bullet(), 16, 4));
        assertFalse(hit.isActive());
        assertNotNull(hit.getVictim());
        assertFalse(bulletAfterDropped(new BulletHitWallEvent(TURN - 1, bullet())).isActive());
        assertFalse(bulletAfterDropped(new BulletHitBulletEvent(TURN - 1, bullet(), other)).isActive());
        assertFalse(bulletAfterDropped(new BulletHitBulletEvent(TURN - 1, other, bullet())).isActive());
        assertEquals(List.of(), robot.handlerCalls());
    }

    private robocode.Bullet bulletAfterDropped(BotEvent outcome) throws ReflectiveOperationException {
        setUp(); // a new robot, whose gun is ready
        set("thread", Thread.currentThread());
        var fired = peer.setFire(3);
        queueEvents(new BulletFiredEvent(TURN - 1, bullet()), outcome);
        queue.runAs(new HitWallEvent(TURN - 2), 99, () -> assertTrue(peer.takeTurnInHandler()));
        assertEquals(List.of(), waitingTurns());
        return fired;
    }

    @Test
    @DisplayName("EVT-036 negative: a bullet whose held hit is dropped has still ended, with its victim")
    void testEVT036_UnitNegative_ABulletEndsWithoutItsHeldHit() throws ReflectiveOperationException {
        set("thread", Thread.currentThread());
        queue.runAs(new HitWallEvent(TURN - 2), 99, () -> {
            var fired = peer.fire(3); // the hit comes before fire() has returned the bullet
            assertTrue(fired.isActive());
            peer.takeTurnInHandler();
            assertFalse(fired.isActive());
            assertNotNull(fired.getVictim());
        });
    }

    @Test
    @DisplayName("EVT-036 negative: a report of a bullet the bridge does not know does not reach the robot's code as an error")
    void testEVT036_UnitNegative_AnUnknownBulletStopsNothing() throws ReflectiveOperationException {
        set("thread", Thread.currentThread());
        queueEvents(new BulletFiredEvent(TURN - 1, bullet()));

        queue.runAs(new HitWallEvent(TURN - 2), 99, () -> assertTrue(peer.takeTurnInHandler()));
    }

    @Test
    @DisplayName("EVT-036 negative: a call on another thread than the robot's does not drop a bullet hit the bridge has held back")
    void testEVT036_UnitNegative_AnotherThreadDropsNoHeldHit() {
        queue.runAs(new HitWallEvent(TURN - 2), 99, () -> {
            peer.fire(3); // the hit comes before fire() has returned the bullet
            assertFalse(peer.takeTurnInHandler());
        });

        peer.sendTurn(() -> { });

        assertEquals(1, robot.handlerCalls().size(), "the hit must reach the robot: " + robot.handlerCalls());
    }

    private static BulletState bullet() {
        return new BulletState(41, MY_ID, 3, 125, 345, 30, null);
    }

    private void arrive(int turn) throws ReflectiveOperationException {
        BotState state = new BotState(false, 100, 50, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                null, null, null, null, null, null, null, false);
        call("setTickEvent", TickEvent.class, new TickEvent(turn, 1, state, List.of(), List.of()));
    }

    private void queueEvents(BotEvent... events) throws ReflectiveOperationException {
        var add = eventQueue().getClass().getDeclaredMethod("addEvent", BotEvent.class);
        add.setAccessible(true);
        for (BotEvent event : events) add.invoke(eventQueue(), event);
    }

    private Object eventQueue() throws ReflectiveOperationException {
        var field = internals.getClass().getDeclaredField("eventQueue");
        field.setAccessible(true);
        return field.get(internals);
    }

    private List<Integer> waitingTurns() throws ReflectiveOperationException {
        return BotApiTickHook.queueReader(bot).get().stream().map(BotEvent::getTurnNumber).collect(Collectors.toList());
    }

    private void set(String name, Object value) throws ReflectiveOperationException {
        var field = internals.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(internals, value);
    }

    private void call(String name, Class<?> type, Object argument) throws ReflectiveOperationException {
        var method = internals.getClass().getDeclaredMethod(name, type);
        method.setAccessible(true);
        method.invoke(internals, argument);
    }
}
