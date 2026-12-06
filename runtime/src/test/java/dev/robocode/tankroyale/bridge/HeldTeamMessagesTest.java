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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Team messages the Bot API's event queue discards after two turns are still delivered, once and in
 * order, as Classic delivers them after a stall (AN-725). The two-engine stall probe of
 * {@code StalledReceiverTeamMessageConformanceTest} proves the behaviour end to end as TEAM-002
 * evidence; the bookkeeping and delivery tests here prove no criterion by themselves and are left out
 * of the evidence on purpose, except the event-list test, which is ROUTE-008 evidence.
 */
class HeldTeamMessagesTest {

    @Test
    @DisplayName("a message the queue no longer holds is taken back once, in arrival order")
    void takesBackDroppedMessagesInArrivalOrder() {
        var held = new HeldTeamMessages();
        var first = message("first", 20);
        var second = message("second", 21);
        var kept = message("kept", 24);
        held.recordArrived(List.of(first), () -> List.of(first));
        held.recordArrived(List.of(second), () -> List.of(first, second));
        held.recordArrived(List.of(kept), () -> List.of(first, second, kept));

        assertEquals(List.of(first, second), held.peekDropped(() -> List.of(kept)), "peeking leaves them held");
        assertSame(first, held.takeNextDropped(() -> List.of(kept)));
        assertSame(second, held.takeNextDropped(() -> List.of(kept)));
        assertNull(held.takeNextDropped(() -> List.of(kept)), "a message is taken back only once");
        assertSame(kept, held.takeNextDropped(List::of), "a message still queued stays with the Bot API");
    }

    @Test
    @DisplayName("a message the Bot API dispatched is never taken back")
    void neverTakesBackADispatchedMessage() {
        var held = new HeldTeamMessages();
        var dispatched = message("dispatched", 20);
        held.recordArrived(List.of(dispatched), () -> List.of(dispatched));
        held.markDispatched(dispatched);

        assertNull(held.takeNextDropped(List::of));
    }

    @Test
    @DisplayName("a message gone from the queue when its tick is announced is never held")
    void neverHoldsAMessageAlreadyGoneFromTheQueue() {
        var held = new HeldTeamMessages();
        var dispatchedEarly = message("dispatched early", 20);
        held.markDispatched(dispatchedEarly);
        held.recordArrived(List.of(dispatchedEarly), List::of);

        assertNull(held.takeNextDropped(List::of),
                "a message the Bot API dispatched before its tick was announced is not delivered again");
    }

    @Test
    @DisplayName("a message the robot cleared before its tick was announced is never delivered")
    void neverHoldsAMessageClearedBeforeItsArrivalWasRecorded() {
        var held = new HeldTeamMessages();
        var cleared = message("cleared", 20);
        // The socket thread has queued the message; the robot clears its events before the tick is announced.
        held.clear();
        held.recordArrived(List.of(cleared), List::of);

        assertNull(held.takeNextDropped(List::of), "Classic discards a cleared message, so the bridge does too");
    }

    @Test
    @DisplayName("an equal but separate message is a message of its own")
    void tellsEqualMessagesApartByIdentity() {
        var held = new HeldTeamMessages();
        var one = message("same", 20);
        var other = message("same", 20);
        held.recordArrived(List.of(one, other), () -> List.of(one, other));
        held.markDispatched(one);

        assertSame(other, held.takeNextDropped(List::of));
        assertNull(held.takeNextDropped(List::of));
    }

    @Test
    @DisplayName("clearing the robot's events forgets the held messages")
    void clearForgetsHeldMessages() {
        var held = new HeldTeamMessages();
        var cleared = message("cleared", 20);
        held.recordArrived(List.of(cleared), () -> List.of(cleared));
        held.clear();

        assertNull(held.takeNextDropped(List::of));
    }

    @Test
    @DisplayName("the peer delivers a dropped message to the robot at its current time, before a newer one")
    void peerDeliversDroppedMessagesAtTheCurrentTime() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 21);
        var queued = message("queued", 24);
        bot.returning("getEvents", List.of(dropped, queued));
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
        bot.returning("getEvents", List.of(queued));
        peer.recordArrivedTick(tick(24, queued));
        bot.named(12, "sender").returning("getTurnNumber", 25);

        peer.execute();

        assertEquals(List.of(), robot.received());
    }

    @Test
    @DisplayName("a blocking call inside a message handler does not deliver the next dropped message inside it")
    void peerNeverNestsADroppedMessageInsideAHandler() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        robot.blockingOn("first", peer::execute);
        var first = message("first", 21);
        var second = message("second", 22);
        bot.returning("getEvents", List.of(first, second));
        peer.recordArrivedTick(tick(21, first));
        peer.recordArrivedTick(tick(22, second));
        bot.named(12, "sender").returning("getTurnNumber", 25).returning("getEvents", List.of());

        peer.execute();

        assertEquals(List.of("first@24", "first returned", "second@24"), robot.received(),
                "Classic delivers no message inside a message handler, so the second waits until the first returns");
    }

    @Test
    @DisplayName("a blocking call inside a lower-priority handler lets a dropped message through, as Classic does")
    void peerDeliversADroppedMessageInsideALowerPriorityHandler() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 21);
        bot.returning("getEvents", List.of(dropped));
        peer.recordArrivedTick(tick(21, dropped));
        bot.named(12, "sender").returning("getTurnNumber", 25).returning("getEvents", List.of())
                .returning("getEventPriority", 75);
        var scan = message("scan stand-in", 25);

        peer.dispatchContext().runAs(scan, 10, peer::execute);

        assertEquals(List.of("dropped@24"), robot.received(),
                "a message outranks a scan, so Classic delivers it at the scan handler's next execute()");
    }

    @Test
    @DisplayName("a dropped message comes before the next queued one even when the robot raised the message priority")
    void peerKeepsArrivalOrderWithAChangedMessagePriority() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 21);
        var queued = message("queued", 24);
        bot.returning("getEvents", List.of(dropped, queued));
        peer.recordArrivedTick(tick(21, dropped));
        peer.recordArrivedTick(tick(24, queued));
        // setEventPriority("MessageEvent", 90): every message, and so the dispatched one, now has priority 90.
        bot.named(12, "sender").returning("getTurnNumber", 25).returning("getEvents", List.of(queued))
                .returning("getEventPriority", 90);

        peer.dispatchTeamMessageEvent(queued);

        assertEquals(2, robot.received().size(), () -> "both messages arrive: " + robot.received());
        assertTrue(robot.received().get(0).startsWith("dropped@"), () -> "the older one first: " + robot.received());
        assertTrue(robot.received().get(1).startsWith("queued@"), () -> "then the queued one: " + robot.received());
    }

    @Test
    @DisplayName("a message a robot sends itself is not delivered inside a message handler that calls execute()")
    void peerNeverNestsASelfSentMessageInsideAMessageHandler() throws java.io.IOException {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        bot.named(0, "me").named(12, "sender").returning("getTurnNumber", 25).returning("getEventPriority", 75);
        peer.recordArrivedTick(tick(0)); // installs the stub's dispatch context
        peer.dispatchStatusEvent(tick(25));
        peer.sendMessage("me", "to myself"); // sent in turn 25, so due from turn 26
        robot.blockingOn("outer", () -> {
            peer.dispatchStatusEvent(tick(26)); // the blocking call reaches the next turn
            peer.execute();
        });
        var outer = message("outer", 25);

        peer.dispatchContext().runAs(outer, 75, () -> peer.dispatchTeamMessageEvent(outer));

        assertEquals(2, robot.received().size(), () -> "nothing nests inside the outer handler: " + robot.received());
        assertTrue(robot.received().get(0).startsWith("outer@"), robot.received()::toString);
        assertEquals("outer returned", robot.received().get(1));
        peer.execute();
        assertEquals(3, robot.received().size(), () -> "the self-sent message arrives afterwards: " + robot.received());
        assertTrue(robot.received().get(2).startsWith("to myself@"), robot.received()::toString);
    }

    @Test
    @DisplayName("a robot can still send itself a null message")
    void peerDeliversANullMessageARobotSendsItself() throws java.io.IOException {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        bot.named(0, "me").returning("getTurnNumber", 24).returning("getEventPriority", 75);
        peer.recordArrivedTick(tick(0));
        peer.sendMessage("me", null);
        peer.dispatchStatusEvent(tick(25));

        peer.execute();

        assertEquals(1, robot.received().size(), () -> "the null message arrives: " + robot.received());
        assertTrue(robot.received().get(0).startsWith("null@"), robot.received()::toString);
    }

    @Test
    @DisplayName("the robot's message list shows a dropped message without consuming it")
    void testROUTE008_UnitPositive_MessageListShowsDroppedMessagesWithoutConsumingThem() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 21);
        bot.returning("getEvents", List.of(dropped));
        peer.recordArrivedTick(tick(21, dropped));
        bot.named(12, "sender").returning("getTurnNumber", 25).returning("getEvents", List.of());

        var listed = peer.getMessageEvents();

        assertEquals(1, listed.size(), "Classic lists a pending message however long the robot stalled");
        assertEquals("dropped", listed.get(0).getMessage());
        assertEquals(List.of(), robot.received(), "reading the list delivers nothing");
        peer.execute();
        assertEquals(List.of("dropped@24"), robot.received(), "and the message is still delivered afterwards");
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

    @Test
    @DisplayName("the bridge runs its own message handlers in the Bot API's dispatch context, as the queue does")
    void botApiDispatchContextCanBeRaised() throws ReflectiveOperationException {
        BaseBot bot = new dev.robocode.tankroyale.botapi.Bot(
                dev.robocode.tankroyale.botapi.BotInfo.builder()
                        .setName("context").setVersion("1").addAuthor("test").build()) { };
        var context = BotApiTickHook.dispatchContext(bot);
        int before = context.currentPriority();
        List<Integer> inside = new ArrayList<>();

        context.runAs(message("held", 5), 75, () -> inside.add(context.currentPriority()));

        assertEquals(List.of(75), inside, "inside the handler the queue sees a message being dispatched");
        assertEquals(before, context.currentPriority(), "and afterwards its previous priority again");

        var interruption = Class.forName("dev.robocode.tankroyale.botapi.internal.ThreadInterruptedException")
                .getDeclaredConstructor();
        interruption.setAccessible(true);
        var interrupted = (Error) interruption.newInstance();
        context.runAs(message("interrupted", 5), 75, () -> { throw interrupted; });
        assertEquals(before, context.currentPriority(), "an interrupted handler ends as the queue ends it");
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

    /**
     * A team robot that records each message it receives with the time it carries, and that can
     * make a blocking call inside the handler of one message.
     */
    private static final class TeamStubRobot implements IAdvancedRobot, ITeamEvents {
        private final List<String> received = new ArrayList<>();
        private String blockingMessage;
        private Runnable blockingCall;

        List<String> received() {
            return List.copyOf(received);
        }

        void blockingOn(String message, Runnable call) {
            blockingMessage = message;
            blockingCall = call;
        }

        @Override
        public void onMessageReceived(MessageEvent event) {
            received.add(event.getMessage() + "@" + event.getTime());
            if (blockingMessage != null && blockingMessage.equals(event.getMessage())) {
                blockingCall.run();
                received.add(event.getMessage() + " returned");
            }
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
