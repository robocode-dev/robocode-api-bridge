package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.GameSetup;
import dev.robocode.tankroyale.botapi.TeamMessageBatch;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.CustomEvent;
import dev.robocode.tankroyale.botapi.events.SkippedTurnEvent;
import dev.robocode.tankroyale.botapi.events.TeamMessageEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.AfterEach;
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
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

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
    private final Map<Integer, BotEvent[]> incoming = new HashMap<>();
    private Runnable customHandler;
    private Runnable skippedTurnHandler = () -> { };
    private Runnable statusHandler = () -> { };
    private RuntimeException statusFailure;
    /** How many turns arrive while the robot waits for the next one. */
    private int turnsPerWait = 1;
    private int turn;
    private final QueueBot bot = new QueueBot();
    private final BotPeer peer = new BotPeer(new TeamStubRobot(), bot);

    TeamMessagesOfOneTurnTest() {
        bot.call("setRunning", boolean.class, true); // a round is on, as custom events need
        bot.call("setMyId", Integer.class, MY_ID);
        bot.call("setGameSetup", GameSetup.class, new GameSetup("classic", 800, 600, 10, 0.1, 450, 30000, 1000000));
        bot.call("setTeammateIds", Set.class, Set.of(TEAMMATE, OTHER_TEAMMATE));
        arrive(9);
    }

    @AfterEach
    void everyStatusEventWasDispatched() {
        assertNull(statusFailure);
    }

    @Test
    @DisplayName("the first message's handler sees the others of its turn as pending, and they arrive after it")
    void testTEAM008_UnitPositive_TheOthersArePendingInTheFirstHandler() {
        handlers.put("a", () -> trace.add("pending " + pending()));
        arrives(10, packed(10, "a", "b", "c"));

        execute(1);

        assertEquals(List.of("a@9", "pending [b@9, c@9]", "a ended", "b@9", "c@9"), trace);
    }

    @Test
    @DisplayName("a message is not pending in its own handler or in a later one")
    void testTEAM008_UnitNegative_AMessageIsNotPendingOnceItIsHandled() {
        handlers.put("b", () -> trace.add("pending " + pending()));
        handlers.put("c", () -> trace.add("pending " + pending()));
        arrives(10, packed(10, "a", "b", "c"));

        execute(1);

        assertEquals(List.of("a@9", "b@9", "pending [c@9]", "b ended", "c@9", "pending []", "c ended"), trace);
    }

    @Test
    @DisplayName("a robot that clears its events in the first handler does not get the others")
    void testTEAM008_UnitNegative_ClearedMessagesDoNotArrive() {
        handlers.put("a", peer::clearAllEvents);
        arrives(10, packed(10, "a", "b", "c"));

        execute(3);

        assertEquals(List.of("a@9", "a ended"), trace);
    }

    @Test
    @DisplayName("the others outlive one blocking turn in the first handler, and come before a newer message")
    void testTEAM008_UnitPositive_TheOthersArriveAfterAShortBlockingCall() {
        handlers.put("a", () -> {
            execute(1);
            trace.add("pending " + pending());
        });
        arrives(10, packed(10, "a", "b", "c"));
        arrives(11, message(11, "next turn", OTHER_TEAMMATE));

        execute(3);

        assertEquals(List.of("a@9", "pending [b@9, c@9, next turn@10]", "a ended", "b@9", "c@9", "next turn@10"), trace);
    }

    @Test
    @DisplayName("the others are discarded when the first handler blocks for the two turns Classic keeps a message")
    void testTEAM008_UnitNegative_AgedMessagesDoNotArrive() {
        handlers.put("a", () -> {
            execute(2);
            trace.add("pending " + pending());
        });
        arrives(10, packed(10, "a", "b", "c"));

        execute(3);

        assertEquals(List.of("a@9", "pending []", "a ended"), trace);
    }

    @Test
    @DisplayName("the others are discarded after two blocking turns also when they are due as an execution begins")
    void testTEAM008_UnitNegative_MessagesDueAsAnExecutionBeginsAge() {
        handlers.put("a", () -> execute(2));
        arrive(10, packed(10, "a", "b"));

        execute(2);

        assertEquals(List.of("a@9", "a ended"), trace);
    }

    @Test
    @DisplayName("the others grow old while another teammate's message holds back the turn's status event")
    void testTEAM008_UnitNegative_MessagesAgeWhileAnotherTeammatesMessageWaits() {
        handlers.put("a", () -> execute(2));
        arrives(10, packed(10, "a", "b"), message(10, "other", OTHER_TEAMMATE));

        execute(1);

        assertEquals("a@9", trace.get(0));
        assertFalse(trace.contains("b@9"), trace::toString);
    }

    @Test
    @DisplayName("a blocking call in the handler of another teammate's message does not make the others older")
    void testTEAM008_UnitPositive_AnotherMessagesBlockingCallDoesNotAgeThem() {
        handlers.put("other", () -> execute(1));
        handlers.put("a", () -> {
            trace.add("pending " + pending());
            execute(1);
            trace.add("pending " + pending());
        });
        arrives(10, message(10, "other", OTHER_TEAMMATE), packed(10, "a", "b", "c"));

        execute(2);

        assertEquals(List.of("other@9", "other ended", "a@9", "pending [b@9, c@9]", "pending [b@9, c@9]", "a ended",
                "b@9", "c@9"), trace);
    }

    @Test
    @DisplayName("blocking calls in the handlers of another teammate's packed messages do not make the others older")
    void testTEAM008_UnitPositive_OnlyTheHandlersOfTheirOwnTurnsMessagesAgeThem() {
        handlers.put("x2", () -> execute(1));
        handlers.put("a", () -> execute(1));
        arrives(10, new TeamMessageEvent(10, new TeamMessageBatch(List.of("x1", "x2")), OTHER_TEAMMATE),
                packed(10, "a", "b"));

        execute(2);

        assertEquals(List.of("x1", "x2", "x2 ended", "a", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("the others are still there when only the handler before the first has blocked for a turn")
    void testTEAM008_UnitPositive_TheOthersArriveAfterAnotherHandlerBlockedForATurn() {
        handlers.put("other", () -> execute(1));
        arrives(10, message(10, "other", OTHER_TEAMMATE), packed(10, "a", "b", "c"));

        execute(2);

        assertEquals(List.of("other", "other ended", "a", "b", "c"), withoutTimes());
    }

    @Test
    @DisplayName("the others are not lost when another message interrupts the first handler")
    void testTEAM008_UnitPositive_TheOthersArriveWhenTheFirstHandlerIsInterrupted() {
        handlers.put("a", () -> {
            peer.setInterruptible(true);
            execute(1); // the queue still holds the other teammate's message, which interrupts this handler
        });
        handlers.put("b", () -> dispatch(turn));
        arrives(10, packed(10, "a", "b", "c"), message(10, "other", OTHER_TEAMMATE));

        execute(1);

        assertEquals(List.of("a@9", "b@9", "b ended", "c@9", "other@9"), trace,
                "a is cut short and the rest follow in order, and b is not interruptible because a was");
    }

    @Test
    @DisplayName("the others still arrive when the first handler throws")
    void testTEAM008_UnitPositive_TheOthersArriveWhenTheFirstHandlerThrows() {
        handlers.put("a", () -> {
            throw new IllegalStateException("the robot's own error");
        });
        arrives(10, packed(10, "a", "b"));

        silently(() -> execute(1));

        assertEquals(List.of("a@9", "b@9"), trace);
    }

    @Test
    @DisplayName("messages of two teammates keep their order")
    void testTEAM008_UnitPositive_TeammatesKeepTheirOrder() {
        arrives(10, packed(10, "a", "b"), message(10, "other", OTHER_TEAMMATE));

        execute(1);

        assertEquals(List.of("a@9", "b@9", "other@9"), trace);
    }

    @Test
    @DisplayName("a message for another teammate is neither pending nor delivered")
    void testTEAM008_UnitNegative_AMessageForAnotherTeammateDoesNothing() throws IOException {
        handlers.put("mine", () -> trace.add("pending " + pending()));
        arrives(10, packed(10, BridgeTeamMessage.forRecipient(MY_ID + 1, "first other"),
                BridgeTeamMessage.forRecipient(MY_ID, "mine"), BridgeTeamMessage.forRecipient(MY_ID + 1, "last other")));

        execute(1);

        assertEquals(List.of("mine@9", "pending []", "mine ended"), trace);
    }

    @Test
    @DisplayName("a message that cannot be decoded is left out of the pending ones, and the rest arrive")
    void testTEAM008_UnitPositive_AnUndecodableMessageDoesNotDisturbTheOthers() {
        handlers.put("a", () -> trace.add("pending " + pending()));
        arrives(10, packed(10, "a", new BridgeTeamMessage(), "c")); // an empty envelope

        silently(() -> execute(1));

        assertEquals(List.of("a@9", "pending [c@9]", "a ended", "c@9"), trace);
    }

    @Test
    @DisplayName("messages the bridge recovers after a stall are pending in each other's handlers too")
    void testTEAM008_UnitPositive_RecoveredMessagesOfOneTurnArePending() {
        handlers.put("a", () -> trace.add("pending " + pending()));
        execute(1);
        stallWhileArriving(packed(11, "a", "b", "c"));

        execute(1); // the queue discards the message as old

        assertEquals(List.of("a@13", "pending [b@13, c@13]", "a ended", "b@13", "c@13"), trace);
    }

    @Test
    @DisplayName("recovered messages of one turn survive one blocking turn in the first one's handler, and not two")
    void testTEAM008_UnitNegative_RecoveredMessagesOfOneTurnAge() {
        handlers.put("short", () -> execute(1));
        handlers.put("long", () -> execute(2));
        execute(1);
        stallWhileArriving(packed(11, "short", "kept"));
        execute(1);
        stallWhileArriving(packed(turn + 1, "long", "aged"));
        execute(1);

        assertEquals(List.of("short", "short ended", "kept", "long", "long ended"), withoutTimes());
    }

    @Test
    @DisplayName("a blocking call in the handler of an older recovered message does not make recovered messages of one turn older")
    void testTEAM008_UnitPositive_AnOlderRecoveredMessagesBlockingCallDoesNotAgeThem() {
        handlers.put("old", () -> execute(1));
        handlers.put("a", () -> execute(1));
        execute(1);
        arrive(11, message(11, "old", OTHER_TEAMMATE));
        arrive(12, packed(12, "a", "b"));
        arrive(13);
        arrive(14);
        arrive(15, message(15, "next", OTHER_TEAMMATE));

        execute(1);

        assertEquals(List.of("old", "old ended", "a", "a ended", "b", "next"), withoutTimes());
    }

    @Test
    @DisplayName("recovered messages of one turn are still there when only an older one's handler has blocked for a turn")
    void testTEAM008_UnitPositive_RecoveredMessagesArriveAfterAnOlderOneBlockedForATurn() {
        handlers.put("old", () -> execute(1));
        execute(1);
        arrive(11, message(11, "old", OTHER_TEAMMATE));
        arrive(12, packed(12, "a", "b"));
        arrive(13);
        arrive(14);
        arrive(15, message(15, "next", OTHER_TEAMMATE));

        execute(1);

        assertEquals(List.of("old", "old ended", "a", "b", "next"), withoutTimes());
    }

    @Test
    @DisplayName("recovered messages of one turn can be cleared in the first one's handler")
    void testTEAM008_UnitNegative_ClearedRecoveredMessagesDoNotArrive() {
        handlers.put("a", peer::clearAllEvents);
        execute(1);
        stallWhileArriving(packed(11, "a", "b"));

        execute(3);

        assertEquals(List.of("a", "a ended"), withoutTimes());
    }

    @Test
    @DisplayName("messages are not carried past a clearing that happens while an older recovered message is handled")
    void testTEAM008_UnitNegative_NothingIsHeldAfterTheEventsWereCleared() {
        handlers.put("old", peer::clearAllEvents);
        execute(1);
        arrive(11, message(11, "old", TEAMMATE));
        for (int next = 12; next <= 13; next++) arrive(next);
        arrive(14, packed(14, "a", "b"));

        execute(2);

        assertEquals(List.of("old", "old ended", "a"), withoutTimes(),
                "a was already due, and b is among the events the robot cleared");
    }

    @Test
    @DisplayName("the others are not discarded for the blocking calls of an older recovered message's handler")
    void testTEAM008_UnitPositive_TheOthersSurviveAnOlderRecoveredMessagesBlockingCalls() {
        handlers.put("old", () -> execute(4));
        execute(1);
        arrive(11, message(11, "old", TEAMMATE));
        for (int next = 12; next <= 13; next++) arrive(next);
        arrive(14, packed(14, "a", "b"));

        execute(2);

        assertEquals(List.of("old", "old ended", "a", "b"), withoutTimes());
    }

    @Test
    @DisplayName("a blocking call in a custom event's handler before the first does not make the others older")
    void testTEAM008_UnitPositive_ACustomEventsBlockingCallBeforeThemDoesNotAgeThem() {
        customEventAt(10, () -> execute(1));
        handlers.put("a", () -> execute(1));
        arrives(10, packed(10, "a", "b"));

        execute(2);

        assertEquals(List.of("custom", "custom ended", "a", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("recovered messages are still there when only a custom event's handler has blocked for a turn")
    void testTEAM008_UnitPositive_RecoveredMessagesArriveAfterACustomEventBlockedForATurn() {
        customEventAt(14, () -> execute(1));
        execute(1);
        arrive(11, packed(11, "a", "b"));
        for (int next = 12; next <= 14; next++) arrive(next);

        execute(1);

        assertEquals(List.of("custom", "custom ended", "a", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages the robot has already loaded survive a stall and a blocking call in an older message's handler")
    void testTEAM008_UnitPositive_MessagesSurviveAStallAndABlockingCallInAnOlderMessagesHandler() {
        handlers.put("older", () -> {
            for (int next = 13; next <= 15; next++) arrive(next); // the queue discards the messages of turn 12
            execute(1);
        });
        execute(1);
        turnsPerWait = 2; // the robot wakes in turn 12, with the messages of both turns
        arrives(11, message(11, "older", OTHER_TEAMMATE));
        arrives(12, packed(12, "a", "b"));

        execute(1);

        assertEquals(List.of("older", "older ended", "a", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages do not age while an earlier handler is slow without executing")
    void testTEAM008_UnitPositive_MessagesDoNotAgeWhileAHandlerIsSlow() {
        handlers.put("blocks", () -> execute(2)); // the first brings the messages of turn 12 along
        handlers.put("slow", () -> {
            for (int i = 0; i < 2; i++) arrive(turn + 1);
        });
        execute(1);
        arrives(12, packed(12, "a", "b"));
        arrive(11, message(11, "blocks", OTHER_TEAMMATE), message(11, "slow", OTHER_TEAMMATE));

        execute(1);

        assertEquals(List.of("blocks", "blocks ended", "slow", "slow ended", "a", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages that came during a handler's blocking call are kept when the robot is busy after it")
    void testTEAM008_UnitPositive_MessagesDoNotAgeOutsideTheHandlers() {
        handlers.put("blocks", () -> execute(2));
        arrive(10, message(10, "blocks", OTHER_TEAMMATE)); // handled before the robot would wait for a turn
        arrives(12, packed(12, "a", "b"));
        execute(1);
        for (int i = 0; i < 3; i++) arrive(turn + 1); // the queue discards the messages as old

        execute(1);

        assertEquals(List.of("blocks", "blocks ended", "a", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages are kept when the robot wakes turns behind and handles messages before its status")
    void testTEAM008_UnitPositive_MessagesArriveWhenTheStatusComesAfterThem() {
        int statusPriority = bot.priorityOf(TickEvent.class);
        bot.setPriorityOf(TickEvent.class, 5);
        handlers.put("a", () -> {
            turnsPerWait = 1;
            execute(1);
        });
        arrives(10, packed(10, "a", "b"));
        turnsPerWait = 3; // the robot wakes two turns after the message's

        try {
            execute(1);
        } finally {
            bot.setPriorityOf(TickEvent.class, statusPriority); // the Bot API keeps it for every bot
        }

        assertEquals(List.of("a", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages are kept while a slow handler that does not execute lets turns pass")
    void testTEAM008_UnitPositive_MessagesArriveAfterASlowHandler() {
        handlers.put("a", () -> {
            for (int i = 0; i < 4; i++) arrive(turn + 1);
        });
        arrives(10, packed(10, "a", "b", "c"));

        execute(1);

        assertEquals(List.of("a@9", "a ended", "b@9", "c@9"), trace);
    }

    @Test
    @DisplayName("a blocking call in the handler of a skipped turn before the first does not make the others older")
    void testTEAM008_UnitPositive_ASkippedTurnsBlockingCallBeforeThemDoesNotAgeThem() {
        skippedTurnHandler = () -> execute(1);
        handlers.put("a", () -> execute(1));
        arrives(10, new SkippedTurnEvent(9), packed(10, "a", "b")); // the server dates it by the turn before

        execute(2);

        assertEquals(List.of("skipped", "skipped ended", "a", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages are still there when only the handler of a skipped turn has blocked for a turn")
    void testTEAM008_UnitPositive_MessagesArriveAfterASkippedTurnBlockedForATurn() {
        skippedTurnHandler = () -> execute(1);
        arrives(10, new SkippedTurnEvent(9), packed(10, "a", "b"));

        execute(2);

        assertEquals(List.of("skipped", "skipped ended", "a", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages that came while a handler was slow after its own blocking call survive one blocking turn")
    void testTEAM008_UnitPositive_TurnsBeforeMessagesAreDueDoNotAgeThem() {
        handlers.put("blocks", () -> {
            execute(1);
            arrive(12, packed(12, "a", "b"));
        });
        handlers.put("a", () -> execute(1));
        arrive(10, message(10, "blocks", OTHER_TEAMMATE)); // handled before the robot would wait for a turn

        execute(1);

        assertEquals(List.of("blocks", "blocks ended", "a", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages that came while a handler was slow without executing survive one blocking turn")
    void testTEAM008_UnitPositive_MessagesFromASlowHandlersTurnsAreDueAfterThem() {
        handlers.put("slow", () -> {
            arrive(11);
            arrive(12, packed(12, "a", "b"));
        });
        handlers.put("a", () -> execute(1));
        arrive(10, message(10, "slow", OTHER_TEAMMATE)); // handled before the robot would wait for a turn

        execute(1);

        assertEquals(List.of("slow", "slow ended", "a", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages that came while a handler was slow after a skipped turn's event survive one blocking turn")
    void testTEAM008_UnitPositive_TurnsAfterASkippedTurnDoNotAgeMessagesDueAfterThem() {
        skippedTurnHandler = () -> {
            skippedTurnHandler = () -> { }; // the second skipped turn's event does not block
            execute(1);
        };
        handlers.put("slow", () -> arrive(12, packed(12, "a", "b")));
        handlers.put("a", () -> execute(1));
        arrive(10, new SkippedTurnEvent(8), new SkippedTurnEvent(9), message(10, "slow", OTHER_TEAMMATE));

        execute(1);

        assertEquals(List.of("skipped", "skipped ended", "skipped", "skipped ended", "slow", "slow ended",
                "a", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("messages are not kept longer because a handler was slow before the robot got back to its run")
    void testTEAM008_UnitNegative_SlowTurnsBeforeMessagesAreDueDoNotKeepThemLonger() {
        handlers.put("blocks", () -> {
            execute(1);
            arrive(12, message(12, "slow", OTHER_TEAMMATE), packed(12, "a", "b"));
        });
        handlers.put("slow", () -> {
            for (int i = 0; i < 3; i++) arrive(turn + 1);
            pending(); // the queue discards the messages as old when the robot reads its events
        });
        handlers.put("a", () -> execute(2));
        arrive(10, message(10, "blocks", OTHER_TEAMMATE));

        execute(2);

        assertEquals(List.of("blocks", "blocks ended", "slow", "slow ended", "a", "a ended"), withoutTimes());
    }

    @Test
    @DisplayName("a custom event's blocking call inside the first handler's blocking call does not lose the others")
    void testTEAM008_UnitPositive_ACustomEventInsideTheFirstHandlerDoesNotAgeThem() {
        customEventAt(11, () -> execute(1));
        handlers.put("a", () -> execute(1));
        arrives(10, packed(10, "a", "b"));

        execute(4);

        assertEquals(List.of("a", "custom", "custom ended", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("a status event's blocking call inside the first handler's blocking call does not lose the others")
    void testTEAM008_UnitPositive_AStatusEventInsideTheFirstHandlerDoesNotAgeThem() {
        statusHandler = () -> {
            if (turn != 11) return;
            trace.add("status");
            execute(1);
        };
        handlers.put("a", () -> execute(1));
        arrives(10, packed(10, "a", "b"));

        execute(4);

        assertEquals(List.of("a", "status", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("the handler of a message Classic would have discarded does not age the next turn's messages")
    void testTEAM008_UnitPositive_AnOutdatedMessagesHandlerDoesNotAgeTheNextTurnsMessages() {
        handlers.put("s", () -> execute(2));
        handlers.put("a", () -> execute(1));
        arrives(10, message(10, "s", OTHER_TEAMMATE), packed(10, "a", "b"));
        arrives(11, packed(11, "c", "d"));

        execute(6);

        assertEquals(List.of("s", "s ended", "a", "a ended", "b", "c", "d"), withoutTimes(),
                "Classic has discarded a and b, which the register records, and delivers c and d");
    }

    @Test
    @DisplayName("a second skipped turn's event after a slow handler does not lose messages that came meanwhile")
    void testTEAM008_UnitPositive_ASecondSkippedTurnAfterASlowHandlerDoesNotAgeLaterMessages() {
        skippedTurnHandler = () -> {
            skippedTurnHandler = () -> { };
            arrive(11);
            arrive(12, packed(12, "c", "d"));
        };
        handlers.put("m", () -> execute(1));
        handlers.put("c", () -> execute(1));
        arrive(10, new SkippedTurnEvent(8), new SkippedTurnEvent(9), message(10, "m", OTHER_TEAMMATE));

        execute(2);

        assertEquals(List.of("skipped", "skipped ended", "skipped", "skipped ended", "m", "m ended",
                "c", "c ended", "d"), withoutTimes());
    }

    @Test
    @DisplayName("a blocking call in the handler of the robot's message to itself does not lose the others")
    void testTEAM008_UnitPositive_TheRobotsOwnMessageInsideTheFirstHandlerDoesNotAgeThem() {
        handlers.put("a", () -> {
            try {
                peer.sendMessage(peer.getName(), "self");
            } catch (IOException failure) {
                throw new AssertionError(failure);
            }
            peer.execute(); // the robot's own call, after which the peer delivers the robot's message to itself
        });
        handlers.put("self", peer::execute);
        arrives(10, packed(10, "a", "b"));

        execute(4);

        assertEquals(List.of("a", "self", "self ended", "a ended", "b"), withoutTimes());
    }

    @Test
    @DisplayName("the others are not discarded for the turns of a first handler the robot has made interruptible")
    void testTEAM008_UnitPositive_AnInterruptibleHandlersTurnsDoNotAgeThem() {
        handlers.put("a", () -> {
            peer.setInterruptible(true);
            execute(2);
        });
        arrives(10, packed(10, "a", "b"));

        execute(1);

        assertEquals(List.of("a", "a ended", "b"), withoutTimes(),
                "Classic restarts the handler with b, which the bridge delivers when the handler ends");
    }

    @Test
    @DisplayName("a message that came while a handler was slow survives a later handler's blocking call and a stall")
    void testTEAM002_UnitPositive_AMessageLoadedInAHandlerSurvivesAStallOutsideTheHandlers() {
        handlers.put("x", () -> {
            execute(1);
            arrive(13, message(13, "late", OTHER_TEAMMATE)); // arrives while the handler is slow
        });
        handlers.put("y", () -> execute(1)); // this execution loads it, but cannot deliver it
        arrives(11, message(11, "x", OTHER_TEAMMATE), message(11, "y", OTHER_TEAMMATE));
        execute(2);
        trace.add("run");
        for (int i = 0; i < 2; i++) arrive(turn + 1); // the queue discards the message as old

        execute(1);

        assertEquals(List.of("x", "x ended", "y", "y ended", "run", "late"), withoutTimes(),
                "Classic delivers it when y returns, so the turns after that have not made it older");
    }

    @Test
    @DisplayName("a message that a handler's blocking calls have made old is not brought back by a stall")
    void testTEAM002_UnitNegative_AMessageAgedInAHandlerIsNotDeliveredAfterAStall() {
        handlers.put("x", () -> {
            execute(1);
            arrive(13, message(13, "late", OTHER_TEAMMATE));
        });
        handlers.put("y", () -> execute(3)); // Classic queues it at the first and discards it at the third
        arrives(11, message(11, "x", OTHER_TEAMMATE), message(11, "y", OTHER_TEAMMATE));
        execute(2);
        trace.add("run");
        for (int i = 0; i < 2; i++) arrive(turn + 1);

        execute(1);

        assertEquals(List.of("x", "x ended", "y", "y ended", "run"), withoutTimes());
    }

    /** The robot has a custom event whose condition is true in one turn. */
    private void customEventAt(int customTurn, Runnable handler) {
        customHandler = handler;
        peer.addCustomEvent(new robocode.Condition("custom") {
            @Override
            public boolean test() {
                return turn == customTurn;
            }
        });
    }

    private List<String> pending() {
        return peer.getMessageEvents().stream()
                .map(event -> event.getMessage() + "@" + event.getTime()).collect(Collectors.toList());
    }

    private List<String> withoutTimes() {
        return trace.stream().map(entry -> entry.replaceAll("@\\d+", "")).collect(Collectors.toList());
    }

    /** The events a later turn brings when the robot's execution waits for it. */
    private void arrives(int turn, BotEvent... events) {
        incoming.put(turn, events);
    }

    /** The robot executes as it does in a battle, in its run or in a handler: each time it waits for the next turn. */
    private void execute(int times) {
        for (int i = 0; i < times; i++) bot.go();
    }

    /** The next turn brings a message, and three more turns pass while the robot does not execute. */
    private void stallWhileArriving(TeamMessageEvent message) {
        arrive(turn + 1, message);
        for (int i = 0; i < 3; i++) arrive(turn + 1);
    }

    /** A turn arrives as the Bot API receives it: its events are queued before the turn is announced. */
    private void arrive(int turn, BotEvent... events) {
        this.turn = turn;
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

        /** What the bridge's bot and the Bot API do in go(), with the next turn arriving while it waits. */
        @Override
        public void go() {
            peer.sendTurn(this::sendAndWait);
        }

        private void sendAndWait() {
            int sent = turn;
            dispatch(sent);
            // A turn that arrived meanwhile, in a handler's blocking call or beside a slow one, ends the wait at once.
            for (int i = 0; i < turnsPerWait && (i > 0 || turn == sent); i++) {
                arrive(turn + 1, incoming.getOrDefault(turn + 1, new BotEvent[0]));
            }
            dispatch(turn);
        }

        @Override
        public void onCustomEvent(CustomEvent event) {
            peer.dispatchCustomEvent(event);
        }

        @Override
        public void onSkippedTurn(SkippedTurnEvent event) {
            peer.dispatchSkippedTurnEvent(event);
        }

        @Override
        public void onTick(TickEvent event) {
            try {
                peer.dispatchStatusEvent(event);
            } catch (RuntimeException failure) {
                statusFailure = failure; // the Bot API would only print it
                throw failure;
            }
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        int priorityOf(Class event) {
            return getEventPriority(event);
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        void setPriorityOf(Class event, int priority) {
            setEventPriority(event, priority);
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
            return (IBasicEvents) Proxy.newProxyInstance(IBasicEvents.class.getClassLoader(),
                    new Class<?>[] { IBasicEvents.class }, (proxy, method, args) -> {
                        if (method.getName().equals("onStatus")) statusHandler.run();
                        return null;
                    });
        }

        @Override
        public IAdvancedEvents getAdvancedEventListener() {
            return (IAdvancedEvents) Proxy.newProxyInstance(IAdvancedEvents.class.getClassLoader(),
                    new Class<?>[] { IAdvancedEvents.class }, (proxy, method, args) -> {
                        if (method.getName().equals("onCustomEvent")) {
                            trace.add("custom");
                            customHandler.run();
                            trace.add("custom ended");
                        } else if (method.getName().equals("onSkippedTurn")) {
                            trace.add("skipped");
                            skippedTurnHandler.run();
                            trace.add("skipped ended");
                        }
                        return null;
                    });
        }

        @Override
        public void setPeer(IBasicRobotPeer peer) {
        }

        @Override
        public void setOut(PrintStream printStream) {
        }
    }
}
