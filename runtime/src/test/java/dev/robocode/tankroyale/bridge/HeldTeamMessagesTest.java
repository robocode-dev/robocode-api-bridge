package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BaseBot;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.TeamMessageEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.MessageEvent;
import robocode.robotinterfaces.IAdvancedEvents;
import robocode.robotinterfaces.IAdvancedRobot;
import robocode.robotinterfaces.IBasicEvents;
import robocode.robotinterfaces.ITeamEvents;
import robocode.robotinterfaces.peer.IBasicRobotPeer;

import java.io.PrintStream;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Team messages the Bot API's event queue discards after two turns are still delivered, once and in
 * order, as Classic delivers them after a stall (AN-725). The two-engine stall probe of
 * {@code StalledReceiverTeamMessageConformanceTest} proves the behaviour end to end.
 */
class HeldTeamMessagesTest {

    @Test
    @DisplayName("a message the queue no longer holds is taken back once, in arrival order")
    void takesBackDroppedMessagesInArrivalOrder() {
        var held = new HeldTeamMessages();
        var first = message("first", 20);
        var second = message("second", 21);
        var kept = message("kept", 24);
        held.recordArrived(List.of(first));
        held.recordArrived(List.of(second));
        held.recordArrived(List.of(kept));

        assertEquals(List.of(first, second), held.takeDropped(() -> List.of(kept)));
        assertEquals(List.of(), held.takeDropped(() -> List.of(kept)), "a message is taken back only once");
        assertEquals(List.of(kept), held.takeDropped(List::of), "a message still queued stays with the Bot API");
    }

    @Test
    @DisplayName("a message the Bot API dispatched is never taken back")
    void neverTakesBackADispatchedMessage() {
        var held = new HeldTeamMessages();
        var dispatched = message("dispatched", 20);
        held.recordArrived(List.of(dispatched));
        held.markDispatched(dispatched);

        assertEquals(List.of(), held.takeDropped(() -> List.of()));
    }

    @Test
    @DisplayName("a message dispatched before its arrival was recorded is not taken back either")
    void ignoresAnArrivalRecordedAfterDispatch() {
        var held = new HeldTeamMessages();
        var early = message("early", 20);
        held.markDispatched(early);
        held.recordArrived(List.of(early));

        assertEquals(List.of(), held.takeDropped(() -> List.of()));
    }

    @Test
    @DisplayName("an equal but separate message is a message of its own")
    void tellsEqualMessagesApartByIdentity() {
        var held = new HeldTeamMessages();
        var one = message("same", 20);
        var other = message("same", 20);
        held.recordArrived(List.of(one, other));
        held.markDispatched(one);

        assertEquals(List.of(other), held.takeDropped(() -> List.of()));
    }

    @Test
    @DisplayName("clearing the robot's events forgets the held messages")
    void clearForgetsHeldMessages() {
        var held = new HeldTeamMessages();
        held.recordArrived(List.of(message("cleared", 20)));
        held.clear();

        assertEquals(List.of(), held.takeDropped(() -> List.of()));
    }

    @Test
    @DisplayName("clearing the robot's events still ignores a late arrival of a message already dispatched")
    void clearingUndispatchedKeepsEarlyDispatches() {
        var held = new HeldTeamMessages();
        var early = message("early", 20);
        held.markDispatched(early);
        held.clearUndispatched();
        held.recordArrived(List.of(early));

        assertEquals(List.of(), held.takeDropped(() -> List.of()),
                "a message the Bot API already dispatched is never delivered again");
    }

    @Test
    @DisplayName("the peer delivers a dropped message to the robot at its current time, before a newer one")
    void peerDeliversDroppedMessagesAtTheCurrentTime() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 21);
        var queued = message("queued", 24);
        peer.recordArrivedTick(tick(21, dropped));
        peer.recordArrivedTick(tick(24, queued));
        bot.named(12, "sender").returning("getTurnNumber", 25).returning("getEvents", List.of(queued));

        peer.execute();

        assertEquals(List.of("dropped@24"), robot.received(),
                "the dropped message arrives once, at Classic's current time; the queued one stays with the Bot API");
        peer.execute();
        assertEquals(List.of("dropped@24"), robot.received(), "nothing is delivered twice");
    }

    @Test
    @DisplayName("the peer delivers nothing itself while every message is still queued")
    void peerLeavesQueuedMessagesToTheBotApi() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var queued = message("queued", 24);
        peer.recordArrivedTick(tick(24, queued));
        bot.named(12, "sender").returning("getTurnNumber", 25).returning("getEvents", List.of(queued));

        peer.execute();

        assertEquals(List.of(), robot.received());
    }

    @Test
    @DisplayName("the embedded Bot API still has the internal tick notice the bridge subscribes to")
    void botApiStillOffersTheTickHook() throws ReflectiveOperationException {
        BaseBot bot = new dev.robocode.tankroyale.botapi.Bot(
                dev.robocode.tankroyale.botapi.BotInfo.builder()
                        .setName("hook").setVersion("1").addAuthor("test").build()) { };
        List<TickEvent> notified = new ArrayList<>();

        assertNotNull(BotApiTickHook.subscribe(bot, notified::add));

        Object handler = BotApiTickHook.onNextTurnHandler(bot);
        var publish = handler.getClass().getDeclaredMethod("publish", Object.class);
        publish.setAccessible(true);
        var tick = tick(7, message("hooked", 7));
        publish.invoke(handler, tick);
        assertEquals(List.of(tick), notified);
    }

    @Test
    @DisplayName("the bridge reads the Bot API's queue without discarding the old events its dispatch loop still holds")
    void botApiQueueCanBeReadWithoutAgingIt() throws ReflectiveOperationException {
        BaseBot bot = new dev.robocode.tankroyale.botapi.Bot(
                dev.robocode.tankroyale.botapi.BotInfo.builder()
                        .setName("queue").setVersion("1").addAuthor("test").build()) { };
        Object internals = BotApiTickHook.internals(bot);
        var old = message("old", 3);
        invoke(internals, "addEventsFromTick", TickEvent.class, tick(3, old));
        invoke(internals, "setTickEvent", TickEvent.class, tick(10));

        var reader = BotApiTickHook.queueReader(bot);

        assertTrue(reader.get().contains(old), "the reader sees the old message");
        assertTrue(reader.get().contains(old), "and reading did not remove it");
        assertFalse(bot.getEvents().contains(old),
                "whereas the public getEvents() removes it, which is why the bridge must not use it");
        assertFalse(reader.get().contains(old), "the reader shows the queue as it now is");
    }

    private static void invoke(Object target, String name, Class<?> parameterType, Object argument)
            throws ReflectiveOperationException {
        var method = target.getClass().getDeclaredMethod(name, parameterType);
        method.setAccessible(true);
        method.invoke(target, argument);
    }

    private static TeamMessageEvent message(String text, int turn) {
        return new TeamMessageEvent(turn, text, 12);
    }

    private static TickEvent tick(int turn, BotEvent... events) {
        Collection<BotEvent> list = List.of(events);
        return new TickEvent(turn, 1, null, List.of(), list);
    }

    /** A team robot that records each message it receives with the time it carries. */
    private static final class TeamStubRobot implements IAdvancedRobot, ITeamEvents {
        private final List<String> received = new ArrayList<>();

        List<String> received() {
            return List.copyOf(received);
        }

        @Override
        public void onMessageReceived(MessageEvent event) {
            received.add(event.getMessage() + "@" + event.getTime());
        }

        @Override
        public Runnable getRobotRunnable() {
            return () -> { };
        }

        @Override
        public IBasicEvents getBasicEventListener() {
            return (IBasicEvents) silent(IBasicEvents.class);
        }

        @Override
        public IAdvancedEvents getAdvancedEventListener() {
            return (IAdvancedEvents) silent(IAdvancedEvents.class);
        }

        @Override
        public void setPeer(IBasicRobotPeer peer) {
        }

        @Override
        public void setOut(PrintStream printStream) {
        }

        private static Object silent(Class<?> type) {
            return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (proxy, method, args) -> null);
        }
    }
}
