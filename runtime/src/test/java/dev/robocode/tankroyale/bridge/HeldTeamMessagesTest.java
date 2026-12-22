package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BaseBot;
import dev.robocode.tankroyale.botapi.BulletState;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitWallEvent;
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
 * evidence. That probe stalls without blocking calls, so it never reaches Classic's two-turn discard of
 * a loaded message (AN-725); the three TEAM-002 unit tests here prove the bridge discards what Classic
 * discards. The event-list test is ROUTE-008 evidence. The other bookkeeping and delivery tests prove
 * no criterion by themselves and are left out of the evidence on purpose.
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
        held.markLoaded(24);

        assertEquals(List.of(first, second), events(held.peekDropped(() -> List.of(kept), 25)), "peeking leaves them held");
        assertSame(first, held.takeNextDropped(() -> List.of(kept), 25).event);
        assertSame(second, held.takeNextDropped(() -> List.of(kept), 25).event);
        assertNull(held.takeNextDropped(() -> List.of(kept), 25), "a message is taken back only once");
        assertSame(kept, held.takeNextDropped(List::of, 25).event, "a message still queued stays with the Bot API");
    }

    @Test
    @DisplayName("a dropped message is delivered within Classic's two turns of its robot's execution, and not after")
    void testTEAM002_UnitNegative_DiscardsAHeldMessageTwoOfTheRobotsTurnsAfterLoading() {
        var held = new HeldTeamMessages();
        var kept = message("kept", 20);
        var aged = message("aged", 20);
        held.recordArrived(List.of(kept, aged), () -> List.of(kept, aged));
        assertEquals(List.of(), events(held.peekDropped(List::of, 19)),
                "an execution before the message's tick has not queued it, so lists nothing");
        held.markLoaded(30);
        assertEquals(List.of(kept, aged), events(held.peekDropped(List::of, 30)),
                "from the execution that queued it, Classic lists it");
        held.markLoaded(31); // a later execution does not restart the clock

        var taken = held.takeNextDropped(List::of, 31);
        assertSame(kept, taken.event, "one turn after it was queued, Classic still delivers it");
        assertEquals(30, taken.loadTurn, "stamped with the turn Classic queued it");
        assertNull(held.takeNextDropped(List::of, 32), "two turns after, Classic has discarded it");
        assertNull(held.takeNextDropped(List::of, 31), "and it is forgotten");
    }

    @Test
    @DisplayName("a message that arrives while the robot is stalled in a turn waits for a later turn's execution")
    void loadsAMessageOnlyFromATurnThatIncludesIt() {
        var held = new HeldTeamMessages();
        var duringStall = message("during stall", 45);
        held.recordArrived(List.of(duringStall), () -> List.of(duringStall));

        held.markLoaded(40); // the robot executes having been given turn 40, before this message arrived
        held.markLoaded(43);

        var taken = held.takeNextDropped(List::of, 63);
        assertSame(duringStall, taken.event, "the robot catches up at turn 63 and Classic delivers it then");
        assertEquals(63, taken.loadTurn);
    }

    @Test
    @DisplayName("a message the Bot API dispatched is never taken back")
    void neverTakesBackADispatchedMessage() {
        var held = new HeldTeamMessages();
        var dispatched = message("dispatched", 20);
        held.recordArrived(List.of(dispatched), () -> List.of(dispatched));
        held.markDispatched(dispatched);

        assertNull(held.takeNextDropped(List::of, 21));
    }

    @Test
    @DisplayName("a message gone from the queue when its tick is announced is never held")
    void neverHoldsAMessageAlreadyGoneFromTheQueue() {
        var held = new HeldTeamMessages();
        var dispatchedEarly = message("dispatched early", 20);
        held.markDispatched(dispatchedEarly);
        held.recordArrived(List.of(dispatchedEarly), List::of);

        assertNull(held.takeNextDropped(List::of, 21),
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

        assertNull(held.takeNextDropped(List::of, 21), "Classic discards a cleared message, so the bridge does too");
    }

    @Test
    @DisplayName("an equal but separate message is a message of its own")
    void tellsEqualMessagesApartByIdentity() {
        var held = new HeldTeamMessages();
        var one = message("same", 20);
        var other = message("same", 20);
        held.recordArrived(List.of(one, other), () -> List.of(one, other));
        held.markDispatched(one);

        assertSame(other, held.takeNextDropped(List::of, 21).event);
        assertNull(held.takeNextDropped(List::of, 21));
    }

    @Test
    @DisplayName("clearing the robot's events forgets the held messages")
    void clearForgetsHeldMessages() {
        var held = new HeldTeamMessages();
        var cleared = message("cleared", 20);
        held.recordArrived(List.of(cleared), () -> List.of(cleared));
        held.clear();

        assertNull(held.takeNextDropped(List::of, 21));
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
        peer.beginExecution();

        peer.dispatchTeamMessageEvent(queued);

        assertEquals(2, robot.received().size(), () -> "both messages arrive: " + robot.received());
        assertTrue(robot.received().get(0).startsWith("dropped@"), () -> "the older one first: " + robot.received());
        assertTrue(robot.received().get(1).startsWith("queued@"), () -> "then the queued one: " + robot.received());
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
    @DisplayName("a message of the turn a robot stalls in is still delivered after the stall, as Classic delivers it")
    void peerDeliversTheStalledTurnsMessageAfterTheStall() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var stalledTurn = message("stalled turn", 40);
        bot.returning("getEvents", List.of(stalledTurn));
        peer.recordArrivedTick(tick(40, stalledTurn));
        bot.named(12, "sender").returning("getTurnNumber", 40).returning("getEventPriority", 75);
        peer.beginExecution(); // the robot executes at turn 40 and stalls in a handler of that turn
        // Six ticks arrive meanwhile and the Bot API drops the message as old.
        bot.returning("getTurnNumber", 46).returning("getEvents", List.of());

        peer.endBlockingCall();

        assertEquals(List.of("stalled turn@39"), robot.received(),
                "Classic measures age by the robot's own clock, which stood still during the stall");
    }

    @Test
    @DisplayName("a dropped message that cannot be decoded is reported, and the robot and later messages carry on")
    void peerReportsAnUndecodableDroppedMessageAndCarriesOn() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var undecodable = new TeamMessageEvent(40, new BridgeTeamMessage(), 12); // an empty envelope
        var later = message("later", 40);
        bot.returning("getEvents", List.of(undecodable, later));
        peer.recordArrivedTick(tick(40, undecodable, later));
        bot.named(12, "sender").returning("getTurnNumber", 40).returning("getEventPriority", 75);
        peer.beginExecution();
        bot.returning("getTurnNumber", 46).returning("getEvents", List.of());

        var originalErr = System.err;
        System.setErr(new PrintStream(new java.io.ByteArrayOutputStream()));
        try {
            peer.endBlockingCall(); // must not throw into the robot's run()
        } finally {
            System.setErr(originalErr);
        }

        assertEquals(List.of("later@39"), robot.received(), "the message after it is still delivered");
    }

    @Test
    @DisplayName("a message that arrives during a stall is delivered at the robot's next execution, not before")
    void peerDeliversAMessageFromTheStallAtTheNextExecution() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        bot.named(12, "sender").returning("getTurnNumber", 40).returning("getEventPriority", 75);
        peer.recordArrivedTick(tick(0)); // installs the stub's dispatch context
        peer.beginExecution(); // the robot executes at turn 40 and stalls in a handler of that turn
        var duringStall = message("during stall", 43);
        bot.returning("getEvents", List.of(duringStall));
        peer.recordArrivedTick(tick(43, duringStall));
        bot.returning("getTurnNumber", 46).returning("getEvents", List.of());

        peer.endBlockingCall();
        assertEquals(List.of(), robot.received(), "Classic has not queued it before the robot executes again");

        peer.execute();
        assertEquals(List.of("during stall@45"), robot.received(), "it arrives with the time of that execution");
    }

    @Test
    @DisplayName("a robot busy in a status handler still ages a dropped message by its own executions")
    void testTEAM002_UnitNegative_PeerAgesADroppedMessageInsideAStatusPriorityHandler() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 41);
        bot.returning("getEvents", List.of(dropped));
        peer.recordArrivedTick(tick(41, dropped));
        bot.named(12, "sender").returning("getTurnNumber", 41).returning("getEventPriority", 75);
        var status = message("status stand-in", 41);

        // Blocking calls inside onStatus get no new status event, but each is still an execution.
        peer.dispatchContext().runAs(status, 99, () -> {
            peer.execute(); // Classic queues the message at turn 41
            bot.returning("getEvents", List.of()).returning("getTurnNumber", 43);
            peer.execute(); // and has discarded it by turn 43
        });
        peer.execute();

        assertEquals(List.of(), robot.received(), "Classic never delivers a message it discarded as old");
    }
    @Test
    @DisplayName("a dropped message a robot is too busy for in a message handler is discarded as Classic discards it")
    void testTEAM002_UnitNegative_PeerDiscardsADroppedMessageClassicWouldHaveAged() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 25);
        bot.returning("getEvents", List.of(dropped));
        peer.recordArrivedTick(tick(25, dropped));
        bot.named(12, "sender").returning("getTurnNumber", 26).returning("getEvents", List.of())
                .returning("getEventPriority", 75);
        var busy = message("busy", 25);

        // A message handler keeps the robot busy with blocking calls for two more turns.
        peer.dispatchContext().runAs(busy, 75, () -> {
            peer.execute(); // executes at turn 26: Classic queues the dropped message now
            bot.returning("getTurnNumber", 28);
            peer.execute(); // two turns later Classic has discarded it, still undelivered
        });
        peer.execute();

        assertEquals(List.of(), robot.received(), "Classic never delivers a message it discarded as old");
    }

    @Test
    @DisplayName("a dropped message delivered after a short busy handler carries the time Classic queued it")
    void peerDeliversADroppedMessageAtTheTimeClassicQueuedIt() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 25);
        bot.returning("getEvents", List.of(dropped));
        peer.recordArrivedTick(tick(25, dropped));
        bot.named(12, "sender").returning("getTurnNumber", 26).returning("getEvents", List.of())
                .returning("getEventPriority", 75);
        var busy = message("busy", 25);

        peer.dispatchContext().runAs(busy, 75, () -> {
            peer.execute(); // executes at turn 26: Classic queues the dropped message now
            bot.returning("getTurnNumber", 27);
        });
        peer.execute();

        assertEquals(List.of("dropped@25"), robot.received(),
                "one turn later Classic still delivers it, stamped with the time it was queued");
    }

    @Test
    @DisplayName("the older messages the queue dropped are delivered, in order and alike, before the newest one the Bot API dispatches")
    void testTEAM005_UnitPositive_RecoveredMessagesComeBeforeTheNewestOnesTheBotApiDispatches() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        bot.named(12, "sender").returning("getTurnNumber", 40).returning("getEventPriority", 75);
        peer.recordArrivedTick(tick(0)); // installs the stub's dispatch context
        peer.beginExecution(); // the robot executes at turn 40 and stalls in a handler of that turn
        var queued = new ArrayList<BotEvent>();
        for (int turn = 41; turn <= 46; turn++) {
            var message = message("m" + turn, turn);
            queued.add(message);
            bot.returning("getEvents", List.copyOf(queued));
            peer.recordArrivedTick(tick(turn, message));
        }
        // The Bot API's queue has dropped everything more than two turns old, as it does while the robot stalls.
        bot.returning("getEvents", List.of(queued.get(4), queued.get(5)));

        peer.dispatchTeamMessageEvent((TeamMessageEvent) queued.get(4));
        peer.dispatchTeamMessageEvent((TeamMessageEvent) queued.get(5));

        assertEquals(List.of("m41@44", "m42@44", "m43@44", "m44@44", "m45@44", "m46@45"), robot.received(),
                "Classic loads every message at the robot's next execution and delivers them in the order they arrived");
        peer.execute();
        assertEquals(6, robot.received().size(), "a message is delivered only once");
    }

    @Test
    @DisplayName("a recovered message newer than the one the Bot API dispatches waits for it, even when the robot has executed since")
    void testTEAM005_UnitNegative_ARecoveredMessageNewerThanTheDispatchedOneWaitsForIt() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        bot.named(12, "sender").returning("getTurnNumber", 40).returning("getEventPriority", 75);
        peer.recordArrivedTick(tick(0));
        peer.beginExecution(); // the robot executes at turn 40 and stalls
        var queued = new ArrayList<BotEvent>();
        for (int turn = 41; turn <= 52; turn++) {
            var message = message("m" + turn, turn);
            queued.add(message);
            bot.returning("getEvents", List.copyOf(queued));
            peer.recordArrivedTick(tick(turn, message));
        }
        // The robot executes again at turn 52, which loads every message so far, while the Bot API still
        // holds m50. Before the queue dispatches it, the queue drops m51 and m52 as well (AN-739).
        bot.returning("getTurnNumber", 52);
        peer.beginExecution();
        bot.returning("getEvents", List.of(queued.get(9)));

        peer.dispatchTeamMessageEvent((TeamMessageEvent) queued.get(9));
        peer.execute();

        assertEquals(List.of("m41", "m42", "m43", "m44", "m45", "m46", "m47", "m48", "m49", "m50", "m51", "m52"),
                robot.received().stream().map(received -> received.substring(0, received.indexOf('@'))).toList(),
                "a message newer than the one being dispatched must not overtake it");
    }

    @Test
    @DisplayName("a message that arrived after the dispatched one waits, and a message the queue still holds is left to the Bot API")
    void testTEAM005_UnitNegative_NewerAndStillQueuedMessagesAreLeftAlone() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        bot.named(12, "sender").returning("getTurnNumber", 40).returning("getEventPriority", 75);
        peer.recordArrivedTick(tick(0));
        peer.beginExecution();
        var dropped = message("dropped", 41);
        var stillQueued = message("still queued", 44);
        var dispatched = message("dispatched", 45);
        var newer = message("newer", 46);
        bot.returning("getEvents", List.of(dropped, stillQueued, dispatched, newer));
        peer.recordArrivedTick(tick(41, dropped));
        peer.recordArrivedTick(tick(44, stillQueued));
        peer.recordArrivedTick(tick(45, dispatched));
        peer.recordArrivedTick(tick(46, newer));
        // The queue holds the message still to come and the dispatched one; the newer one is gone from it.
        bot.returning("getEvents", List.of(stillQueued, dispatched));

        peer.dispatchTeamMessageEvent(dispatched);

        assertEquals(List.of("dropped@44", "dispatched@44"), robot.received(),
                "the Bot API dispatches the one it still holds itself, and the newer one is not queued yet in Classic");
        bot.returning("getTurnNumber", 47).returning("getEvents", List.of(stillQueued));
        peer.execute();
        assertEquals(List.of("dropped@44", "dispatched@44", "newer@46"), robot.received(),
                "the newer message arrives at the robot's next execution");
    }

    @Test
    @DisplayName("a recovered message Classic would already have discarded as old is not delivered with the newest one")
    void testTEAM005_UnitNegative_AMessageClassicHasAgedIsStillDiscarded() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var aged = message("aged", 41);
        bot.returning("getEvents", List.of(aged));
        peer.recordArrivedTick(tick(41, aged));
        bot.named(12, "sender").returning("getTurnNumber", 41).returning("getEventPriority", 75);
        var status = message("status stand-in", 41);

        // Blocking calls inside a status handler are executions: Classic queues the message at turn 41 and
        // has discarded it by turn 43.
        peer.dispatchContext().runAs(status, 99, () -> {
            peer.execute();
            bot.returning("getEvents", List.of()).returning("getTurnNumber", 43);
            peer.execute();
        });
        var newest = message("newest", 45);
        bot.returning("getEvents", List.of(newest));
        peer.recordArrivedTick(tick(45, newest));

        peer.dispatchTeamMessageEvent(newest);

        assertEquals(List.of("newest@44"), robot.received(), "Classic never delivers a message it discarded as old");
    }

    @Test
    @DisplayName("a message Classic queued at the robot's last execution is still delivered before the newest one, as the robot's own clock has not moved")
    void testTEAM005_UnitPositive_AMessageQueuedAtTheLastExecutionStillGoesBeforeTheNewestOne() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var earlier = message("earlier", 41);
        bot.returning("getEvents", List.of(earlier));
        peer.recordArrivedTick(tick(41, earlier));
        bot.named(12, "sender").returning("getTurnNumber", 42).returning("getEventPriority", 75);
        peer.beginExecution(); // the robot executes at turn 42, where Classic queues the message, and then stalls
        var newest = message("newest", 45);
        bot.returning("getEvents", List.of(newest));
        peer.recordArrivedTick(tick(45, newest));

        peer.dispatchTeamMessageEvent(newest);

        assertEquals(List.of("earlier@41", "newest@44"), robot.received(),
                "Classic ages a message by the robot's own turns, so the turn of the newest message does not discard it");
    }

    @Test
    @DisplayName("the messages the queue dropped are delivered before an event of another type from a later turn")
    void testTEAM006_UnitPositive_RecoveredMessagesComeBeforeANewerEventOfAnotherType() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = stalledPeer(bot, robot, 41, 42, 43);
        bot.returning("getEvents", List.of());

        peer.dispatchBulletMissedEvent(bulletMissed(45));

        assertEquals(List.of("m41@44", "m42@44", "m43@44", "bulletMissed@44"), robot.received(),
                "Classic loads them at the same execution, where a message has the higher priority");
        peer.execute();
        assertEquals(4, robot.received().size(), "a message is delivered only once");
    }

    @Test
    @DisplayName("a message the robot has already loaded goes before an event of another type even when it is newer than the event")
    void testTEAM006_UnitPositive_ALoadedMessageNewerThanTheEventStillComesFirst() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = stalledPeer(bot, robot, 41, 46);
        bot.returning("getTurnNumber", 47).returning("getEvents", List.of());
        peer.beginExecution();

        peer.dispatchBulletMissedEvent(bulletMissed(45));

        assertEquals(List.of("m41@46", "m46@46", "bulletMissed@44"), robot.received(),
                "only another team message makes a loaded message wait");
    }

    @Test
    @DisplayName("before an event of another type a queued message is left to the Bot API and one from a later turn waits")
    void testTEAM006_UnitNegative_QueuedAndLaterMessagesAreLeftAlone() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = stalledPeer(bot, robot, 41, 45, 46);
        var stillQueued = queuedMessage(bot, 45);
        bot.returning("getEvents", List.of(stillQueued));

        peer.dispatchBulletMissedEvent(bulletMissed(45));

        assertEquals(List.of("m41@44", "bulletMissed@44"), robot.received());
        bot.returning("getTurnNumber", 47);
        peer.execute();
        assertEquals(List.of("m41@44", "bulletMissed@44", "m46@46"), robot.received(),
                "the later one arrives at the robot's next execution");
    }

    @Test
    @DisplayName("an event of higher priority than a message does not wait for the messages the queue dropped")
    void testTEAM006_UnitNegative_AnEventOfHigherPriorityGoesFirst() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = stalledPeer(bot, robot, 41);
        bot.returning("getEvents", List.of());
        var priorities = new ArrayList<>(List.of(90, 75)); // the event's, then a message's
        bot.onCall("getEventPriority", () -> bot.returning("getEventPriority", priorities.remove(0)));

        peer.dispatchBulletMissedEvent(bulletMissed(45));

        assertEquals(List.of("bulletMissed@44"), robot.received(), "Classic orders events of one execution by priority");
    }

    @Test
    @DisplayName("while a recovered message is handled the robot sees the others delivered with it as pending")
    void testTEAM007_UnitPositive_TheOtherRecoveredMessagesArePendingInTheHandler() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = stalledPeer(bot, robot, 41, 42, 43, 45);
        var dispatched = queuedMessage(bot, 45);
        bot.returning("getEvents", List.of(queuedMessage(bot, 43), dispatched));
        List<String> pending = new ArrayList<>();
        robot.blockingOn("m41", () -> {
            bot.returning("getEvents", List.of()); // the queue drops m43 too while the handler runs
            peer.getMessageEvents().stream().filter(event -> !"m41".equals(event.getMessage()))
                    .forEach(event -> pending.add(event.getMessage() + "@" + event.getTime()));
        });

        peer.dispatchTeamMessageEvent(dispatched);

        assertEquals(List.of("m42@44", "m43@44"), pending, "Classic loads them together, so the rest are queued");
        assertEquals(List.of("m41@44", "m41 returned", "m42@44", "m43@44", "m45@44"), robot.received(),
                "and they are delivered with the time they were listed with");
    }

    @Test
    @DisplayName("a blocking call in a recovered message's handler does not lose the others, which age from the robot's next execution")
    void testTEAM007_UnitPositive_ABlockingHandlerDoesNotLoseTheOtherRecoveredMessages() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = stalledPeer(bot, robot, 41, 42, 45);
        var dispatched = queuedMessage(bot, 45);
        bot.returning("getEvents", List.of());
        robot.blockingOn("m41", () -> {
            for (int turn = 50; turn <= 51; turn++) {
                bot.returning("getTurnNumber", turn);
                peer.execute();
            }
        });

        peer.dispatchTeamMessageEvent(dispatched);

        assertEquals(List.of("m41@44", "m41 returned", "m42@44", "m45@44"), robot.received(),
                "the date it was given must not count as the start of its age");
    }

    @Test
    @DisplayName("a message from a later turn is not listed as pending, and one that aged out during the handler is neither listed nor delivered")
    void testTEAM007_UnitNegative_LaterAndAgedMessagesAreNotPending() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = stalledPeer(bot, robot, 41, 42, 45, 46);
        var dispatched = queuedMessage(bot, 45);
        bot.returning("getEvents", List.of());
        List<List<Object>> pending = new ArrayList<>();
        Runnable list = () -> {
            List<Object> messages = new ArrayList<>();
            peer.getMessageEvents().forEach(event -> messages.add(event.getMessage()));
            messages.remove("m41"); // the one being handled
            pending.add(messages);
        };
        robot.blockingOn("m41", () -> {
            list.run();
            for (int turn = 50; turn <= 52; turn++) {
                bot.returning("getTurnNumber", turn);
                peer.execute();
            }
            list.run();
        });

        peer.dispatchTeamMessageEvent(dispatched);

        assertEquals(List.of(List.of("m42"), List.of()), pending);
        assertEquals(List.of("m41@44", "m41 returned", "m45@44"), robot.received(),
                "Classic discards a message two of the robot's turns after it queued it");
    }

    @Test
    @DisplayName("the robot's message list shows a dropped message Classic has queued, without consuming it")
    void testROUTE008_UnitPositive_MessageListShowsDroppedMessagesWithoutConsumingThem() {
        var bot = RecordingBot.create();
        var robot = new TeamStubRobot();
        var peer = new BotPeer(robot, bot.asBot());
        var dropped = message("dropped", 21);
        bot.returning("getEvents", List.of(dropped));
        peer.recordArrivedTick(tick(21, dropped));
        bot.named(12, "sender").returning("getTurnNumber", 25).returning("getEvents", List.of())
                .returning("getEventPriority", 75);
        var status = message("status stand-in", 25);
        List<List<MessageEvent>> listed = new ArrayList<>();

        assertEquals(List.of(), peer.getMessageEvents(), "Classic queues it only when the robot executes");
        // Inside a higher-priority handler the robot executes, which queues the message without delivering it.
        peer.dispatchContext().runAs(status, 99, () -> {
            peer.execute();
            listed.add(peer.getMessageEvents());
        });

        assertEquals(1, listed.get(0).size(), "Classic lists a queued message until it is delivered");
        assertEquals("dropped", listed.get(0).get(0).getMessage());
        assertEquals(List.of(), robot.received(), "reading the list delivered nothing");
        peer.execute();
        assertEquals(List.of("dropped@24"), robot.received(), "and the message is delivered afterwards");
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

    private static List<TeamMessageEvent> events(List<HeldTeamMessages.Held> held) {
        List<TeamMessageEvent> events = new ArrayList<>();
        held.forEach(h -> events.add(h.event));
        return events;
    }

    private static TeamMessageEvent message(String text, int turn) {
        return new TeamMessageEvent(turn, text, 12);
    }

    /** A peer whose robot executed at turn 40 and stalled, while a message arrived in each of the given turns. */
    private static BotPeer stalledPeer(RecordingBot bot, TeamStubRobot robot, int... turns) {
        var peer = new BotPeer(robot, bot.asBot());
        bot.named(12, "sender").returning("getTurnNumber", 40).returning("getEventPriority", 75);
        peer.recordArrivedTick(tick(0)); // installs the stub's dispatch context
        peer.beginExecution();
        List<BotEvent> queued = new ArrayList<>();
        for (int turn : turns) {
            var message = message("m" + turn, turn);
            queued.add(message);
            bot.returning("getEvents", List.copyOf(queued));
            peer.recordArrivedTick(tick(turn, message));
        }
        return peer;
    }

    /** The message of a turn that the stub's queue holds. */
    private static TeamMessageEvent queuedMessage(RecordingBot bot, int turn) {
        return (TeamMessageEvent) bot.asBot().getEvents().stream()
                .filter(event -> event.getTurnNumber() == turn).findFirst().orElseThrow();
    }

    private static BulletHitWallEvent bulletMissed(int turn) {
        return new BulletHitWallEvent(turn, new BulletState(42, 7, 2.5, 100, 470, 90, null));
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
            return (IBasicEvents) Proxy.newProxyInstance(IBasicEvents.class.getClassLoader(),
                    new Class<?>[] { IBasicEvents.class }, (proxy, method, args) -> {
                        if (method.getName().equals("onBulletMissed")) {
                            received.add("bulletMissed@" + ((robocode.BulletMissedEvent) args[0]).getTime());
                        }
                        return null;
                    });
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
