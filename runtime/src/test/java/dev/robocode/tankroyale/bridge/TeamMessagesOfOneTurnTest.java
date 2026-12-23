package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.TeamMessageBatch;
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

import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The messages a teammate sent in one turn arrive packed in one Bot API message, and the robot must still see each as
 * an event of its own (TEAM-008). These tests run the Bot API's own event queue, because what
 * a handler's blocking call lets through, and what interrupts a handler, is that queue's doing. {@code BurstTeamMessageConformanceTest} compares the
 * result with Classic.
 */
class TeamMessagesOfOneTurnTest {

    private static final int MY_ID = 5;
    private static final int TEAMMATE = 12;
    private static final int OTHER_TEAMMATE = 13;

    private final List<String> trace = new ArrayList<>();
    private final Map<String, Runnable> handlers = new HashMap<>();
    private final QueueBot bot = new QueueBot();
    private final BotPeer peer = new BotPeer(new TeamStubRobot(), bot);

    TeamMessagesOfOneTurnTest() {
        bot.call("setMyId", Integer.class, MY_ID);
    }

    @Test
    @DisplayName("the first message's handler sees the others of its turn as pending, and they arrive after it")
    void testTEAM008_UnitPositive_TheOthersArePendingInTheFirstHandler() {
        handlers.put("a", () -> trace.add("pending " + pending()));

        playTurn(10, packed(10, "a", "b", "c"));

        assertEquals(List.of("a@9", "pending [b@9, c@9]", "a ended", "b@9", "c@9"), trace);
    }

    @Test
    @DisplayName("a message is not pending in its own handler or in a later one")
    void testTEAM008_UnitNegative_AMessageIsNotPendingOnceItIsHandled() {
        handlers.put("b", () -> trace.add("pending " + pending()));
        handlers.put("c", () -> trace.add("pending " + pending()));

        playTurn(10, packed(10, "a", "b", "c"));

        assertEquals(List.of("a@9", "b@9", "pending [c@9]", "b ended", "c@9", "pending []", "c ended"), trace);
    }

    @Test
    @DisplayName("a robot that clears its events in the first handler does not get the others")
    void testTEAM008_UnitNegative_ClearedMessagesDoNotArrive() {
        handlers.put("a", peer::clearAllEvents);

        playTurn(10, packed(10, "a", "b", "c"));
        playTurn(11);

        assertEquals(List.of("a@9", "a ended"), trace);
    }

    @Test
    @DisplayName("the others outlive a short blocking call in the first handler, and come before a newer message")
    void testTEAM008_UnitPositive_TheOthersArriveAfterAShortBlockingCall() {
        handlers.put("a", () -> playTurn(11, message(11, "next turn", OTHER_TEAMMATE)));

        playTurn(10, packed(10, "a", "b", "c"));
        playTurn(12);

        assertEquals(List.of("a@9", "a ended", "b@9", "c@9", "next turn@10"), trace);
    }

    @Test
    @DisplayName("the others are discarded when the first handler blocks for longer than Classic keeps a message")
    void testTEAM008_UnitNegative_AgedMessagesDoNotArrive() {
        handlers.put("a", () -> {
            for (int turn = 11; turn <= 12; turn++) playTurn(turn);
            trace.add("pending " + pending());
        });

        playTurn(10, packed(10, "a", "b", "c"));
        playTurn(14);

        assertEquals(List.of("a@9", "pending []", "a ended"), trace);
    }

    @Test
    @DisplayName("the others are not lost when another message interrupts the first handler")
    void testTEAM008_UnitPositive_TheOthersArriveWhenTheFirstHandlerIsInterrupted() {
        handlers.put("a", () -> {
            peer.setInterruptible(true);
            playTurn(11); // the queue still holds the other teammate's message, which interrupts this handler
        });
        handlers.put("b", () -> dispatch(11));

        playTurn(10, packed(10, "a", "b", "c"), message(10, "other", OTHER_TEAMMATE));

        assertEquals(List.of("a@9", "b@9", "b ended", "c@9", "other@9"), trace,
                "a is cut short and the rest follow in order, and b is not interruptible because a was");
    }

    @Test
    @DisplayName("the others still arrive when the first handler throws")
    void testTEAM008_UnitPositive_TheOthersArriveWhenTheFirstHandlerThrows() {
        handlers.put("a", () -> {
            throw new IllegalStateException("the robot's own error");
        });

        silently(() -> playTurn(10, packed(10, "a", "b")));

        assertEquals(List.of("a@9", "b@9"), trace);
    }

    @Test
    @DisplayName("messages of two teammates keep their order")
    void testTEAM008_UnitPositive_TeammatesKeepTheirOrder() {
        playTurn(10, packed(10, "a", "b"), message(10, "other", OTHER_TEAMMATE));

        assertEquals(List.of("a@9", "b@9", "other@9"), trace);
    }

    @Test
    @DisplayName("a message for another teammate is neither pending nor delivered")
    void testTEAM008_UnitNegative_AMessageForAnotherTeammateDoesNothing() throws IOException {
        handlers.put("mine", () -> trace.add("pending " + pending()));

        playTurn(10, packed(10, BridgeTeamMessage.forRecipient(MY_ID + 1, "first other"),
                BridgeTeamMessage.forRecipient(MY_ID, "mine"), BridgeTeamMessage.forRecipient(MY_ID + 1, "last other")));

        assertEquals(List.of("mine@9", "pending []", "mine ended"), trace);
    }

    @Test
    @DisplayName("messages the bridge recovers after a stall are pending in each other's handlers too")
    void testTEAM008_UnitPositive_RecoveredMessagesOfOneTurnArePending() {
        handlers.put("a", () -> trace.add("pending " + pending()));
        playTurn(9);
        arrive(10, packed(10, "a", "b", "c"));
        for (int turn = 11; turn <= 14; turn++) arrive(turn);

        dispatch(14); // the robot executes again, and the queue discards the message as old
        peer.endBlockingCall();

        assertEquals(List.of("a@13", "pending [b@13, c@13]", "a ended", "b@13", "c@13"), trace);
    }

    @Test
    @DisplayName("recovered messages of one turn can be cleared and grow old in the first one's handler")
    void testTEAM008_UnitNegative_RecoveredMessagesOfOneTurnAgeOneByOne() {
        handlers.put("a", () -> {
            playTurn(15);
            playTurn(16);
        });
        handlers.put("clearing", peer::clearAllEvents);
        playTurn(9);
        arrive(10, packed(10, "a", "b"));
        for (int turn = 11; turn <= 14; turn++) arrive(turn);
        dispatch(14);
        peer.endBlockingCall();
        arrive(17, packed(17, "clearing", "d"));
        for (int turn = 18; turn <= 21; turn++) arrive(turn);
        dispatch(21);
        peer.endBlockingCall();

        assertEquals(List.of("a@13", "a ended", "clearing@20", "clearing ended"), trace);
    }

    @Test
    @DisplayName("messages are not carried past a clearing that happens while an older recovered message is handled")
    void testTEAM008_UnitNegative_NothingIsPutBackAfterTheEventsWereCleared() {
        handlers.put("old", peer::clearAllEvents);
        playTurn(9);
        arrive(10, message(10, "old", TEAMMATE));
        for (int turn = 11; turn <= 13; turn++) arrive(turn);
        arrive(14, packed(14, "a", "b"));

        dispatch(14);
        playTurn(15);

        assertEquals(List.of("old@13", "old ended", "a@13"), trace,
                "a was already due, and b is among the events the robot cleared");
    }

    private List<String> pending() {
        return peer.getMessageEvents().stream()
                .map(event -> event.getMessage() + "@" + event.getTime()).collect(Collectors.toList());
    }

    /** A turn arrives, and the robot executes and gets its events. */
    private void playTurn(int turn, BotEvent... events) {
        arrive(turn, events);
        dispatch(turn);
    }

    /** A turn arrives as the Bot API receives it: its events are queued before the turn is announced. */
    private void arrive(int turn, BotEvent... events) {
        var state = new BotState(false, 100, 50, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                null, null, null, null, null, null, null, false);
        var tick = new TickEvent(turn, 1, state, List.of(), List.of(events));
        bot.call("addEventsFromTick", TickEvent.class, tick);
        bot.call("setTickEvent", TickEvent.class, tick);
        try {
            var handler = BotApiTickHook.onNextTurnHandler(bot);
            var publish = handler.getClass().getDeclaredMethod("publish", Object.class);
            publish.setAccessible(true);
            publish.invoke(handler, tick);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private void dispatch(int turn) {
        peer.beginExecution();
        bot.call("dispatchEvents", int.class, turn);
    }

    private static TeamMessageEvent packed(int turn, Object... messages) {
        return new TeamMessageEvent(turn, new TeamMessageBatch(List.of(messages)), TEAMMATE);
    }

    private static TeamMessageEvent message(int turn, String text, int sender) {
        return new TeamMessageEvent(turn, text, sender);
    }

    private static void silently(Runnable action) {
        var originalErr = System.err;
        System.setErr(new PrintStream(new java.io.ByteArrayOutputStream()));
        try {
            action.run();
        } finally {
            System.setErr(originalErr);
        }
    }

    /** A Bot API bot without a server, whose queue the test fills and dispatches. */
    private final class QueueBot extends Bot {
        QueueBot() {
            super(BotInfo.builder().setName("queue").setVersion("1").addAuthor("test").build());
        }

        @Override
        public void onTeamMessage(TeamMessageEvent event) {
            peer.dispatchTeamMessageEvent(event);
        }

        void call(String name, Class<?> parameterType, Object argument) {
            try {
                var internals = BotApiTickHook.internals(this);
                var method = internals.getClass().getDeclaredMethod(name, parameterType);
                method.setAccessible(true);
                method.invoke(internals, argument);
            } catch (InvocationTargetException failure) {
                if (failure.getCause() instanceof Error) throw (Error) failure.getCause();
                throw new AssertionError(failure.getCause());
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError(failure);
            }
        }
    }

    /** Traces each message with its time, and runs the action the test set for it. */
    private final class TeamStubRobot implements IAdvancedRobot, ITeamEvents {
        @Override
        public void onMessageReceived(MessageEvent event) {
            trace.add(event.getMessage() + "@" + event.getTime());
            Runnable handler = handlers.get(String.valueOf(event.getMessage()));
            if (handler != null) {
                handler.run();
                trace.add(event.getMessage() + " ended");
            }
        }

        @Override
        public Runnable getRobotRunnable() {
            return () -> { };
        }

        @Override
        public IBasicEvents getBasicEventListener() {
            return silent(IBasicEvents.class);
        }

        @Override
        public IAdvancedEvents getAdvancedEventListener() {
            return silent(IAdvancedEvents.class);
        }

        @Override
        public void setPeer(IBasicRobotPeer peer) {
        }

        @Override
        public void setOut(PrintStream printStream) {
        }

        private <T> T silent(Class<T> type) {
            return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type },
                    (proxy, method, args) -> null));
        }
    }
}
