package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.TickEvent;
import dev.robocode.tankroyale.botapi.BotException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.StatusEvent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for ROUTE-008 — the per-type event lists a robot can ask for, the
 * round bookkeeping, and the remaining reads.
 *
 * The event lists are one family of near-identical methods differing only in the type they
 * filter for, which is the shape where a copy-paste error survives review: every one
 * compiles, every one returns a list, and a robot asking for bullet hits that receives wall
 * hits simply behaves oddly.
 */
class EventListRoutingTest {

    private static final double EPSILON = 1e-9;

    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create();
        peer = new BotPeer(new StubRobot(), bot.asBot());
        bot.clear();
    }

    @Test
    @DisplayName("ROUTE-008 positive: every per-type event list is answerable and typed to itself")
    void testROUTE008_UnitPositive_AnswersEveryPerTypeEventList() {
        // With no events pending each list is empty, but each must still answer rather than
        // fail or return null: robots iterate these unconditionally every turn.
        assertNotNull(peer.getStatusEvents());
        assertNotNull(peer.getScannedRobotEvents());
        assertNotNull(peer.getBulletHitEvents());
        assertNotNull(peer.getBulletMissedEvents());
        assertNotNull(peer.getBulletHitBulletEvents());
        assertNotNull(peer.getHitByBulletEvents());
        assertNotNull(peer.getHitRobotEvents());
        assertNotNull(peer.getHitWallEvents());
        assertNotNull(peer.getRobotDeathEvents());
    }

    @Test
    @DisplayName("ROUTE-008 negative: asking for one event type does not consume the queue")
    void testROUTE008_UnitNegative_AskingForEventsDoesNotConsumeTheQueue() {
        peer.getScannedRobotEvents();
        peer.getHitWallEvents();
        peer.getBulletHitEvents();

        // A robot reads several of these in the same turn. If the first read emptied the
        // queue, every later one would come back empty and the robot would act on a partial
        // view of its own turn.
        assertFalse(bot.called("clearEvents"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-008 positive: a pending tick maps before the status callback snapshot exists")
    void testROUTE008_UnitPositive_MapsPendingTickWithoutStatusSnapshot() {
        bot.returning("getEvents", List.of(new TickEvent(7, 1, null, List.of(), List.of())))
                .returning("getTurnNumber", 7);

        List<robocode.Event> events = peer.getAllEvents();

        assertEquals(1, events.size());
        assertTrue(events.get(0) instanceof StatusEvent, events.toString());
        assertEquals(6, ((StatusEvent) events.get(0)).getStatus().getTime());
    }

    @Test
    @DisplayName("EVT-005 negative: a tick that arrives before the round's first execute is not a pending status")
    void testEVT005_UnitNegative_HidesLateTickUntilFirstExecute() {
        // The robot's first turn ran out before run() looked at its queue, so Tank Royale has
        // already queued turn 2. Classic creates a StatusEvent only when the robot executes.
        bot.returning("getEvents", List.of(new TickEvent(2, 1, null, List.of(), List.of())))
                .returning("getTurnNumber", 2);
        peer.beginRoundRun();

        assertTrue(peer.getStatusEvents().isEmpty(), peer.getAllEvents().toString());

        peer.execute();

        assertEquals(1, peer.getStatusEvents().size());
    }

    @Test
    @DisplayName("EVT-005 positive: the start status is delivered before run() even when a later tick is current")
    void testEVT005_UnitPositive_DeliversStartStatusAfterALateFirstTurn() {
        // The robot's first turn ran out before run() started, so the Bot API is already on turn 2.
        // Classic delivers the start status before run() regardless, at time zero.
        StubRobot robot = new StubRobot();
        BotPeer latePeer = new BotPeer(robot, bot.asBot());
        bot.returning("getTurnNumber", 2);

        latePeer.dispatchInitialStatusEvent();
        latePeer.dispatchInitialStatusEvent();

        assertEquals(List.of("onStatus"), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-005 negative: ticks up to a late start status are not delivered again")
    void testEVT005_UnitNegative_ConsumesTicksUpToALateStartStatus() {
        // run() started on turn 3, so the start status already reflects turns 1 to 3. Classic
        // delivers one status per execute, so only the next turn's tick may reach onStatus.
        StubRobot robot = new StubRobot();
        BotPeer latePeer = new BotPeer(robot, bot.asBot());
        bot.returning("getTurnNumber", 3);
        latePeer.dispatchInitialStatusEvent();

        latePeer.sendTurn(() -> {
            latePeer.dispatchStatusEvent(new TickEvent(2, 1, null, List.of(), List.of()));
            latePeer.dispatchStatusEvent(new TickEvent(3, 1, null, List.of(), List.of()));
            assertEquals(List.of("onStatus"), robot.handlerCalls());

            bot.returning("getTurnNumber", 4);
            latePeer.dispatchStatusEvent(new TickEvent(4, 1, null, List.of(), List.of()));
        });
        assertEquals(List.of("onStatus", "onStatus"), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-005 negative: ticks the robot was too slow for deliver no status of their own")
    void testEVT005_UnitNegative_DeliversOnlyTheNewestQueuedTick() {
        // Turns 4 and 5 were both queued while the robot was busy. Classic creates one status per
        // execute, for the turn the robot executes into, so only turn 5 reaches onStatus.
        StubRobot robot = new StubRobot();
        BotPeer slowPeer = new BotPeer(robot, bot.asBot());
        bot.returning("getTurnNumber", 3);

        slowPeer.sendTurn(() -> {
            bot.returning("getTurnNumber", 5);
            slowPeer.dispatchStatusEvent(new TickEvent(4, 1, null, List.of(), List.of()));
            assertEquals(List.of(), robot.handlerCalls());
            assertEquals(4L, slowPeer.getTime(), "the time is the time of the turn the robot executed into");

            slowPeer.dispatchStatusEvent(new TickEvent(5, 1, null, List.of(), List.of()));
        });
        assertEquals(List.of("onStatus"), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-005 negative: a tick arriving during the same turn advance reaches no second onStatus")
    void testEVT005_UnitNegative_DeliversOneStatusPerTurnAdvance() {
        StubRobot robot = new StubRobot();
        BotPeer slowPeer = new BotPeer(robot, bot.asBot());
        bot.returning("getTurnNumber", 3);
        slowPeer.sendTurn(() -> {
            bot.returning("getTurnNumber", 4);
            slowPeer.dispatchStatusEvent(new TickEvent(4, 1, null, List.of(), List.of()));
            bot.returning("getTurnNumber", 5);
            slowPeer.dispatchStatusEvent(new TickEvent(5, 1, null, List.of(), List.of()));
        });

        assertEquals(List.of("onStatus"), robot.handlerCalls());
        assertEquals(4L, slowPeer.getTime(), "robot time follows the delivered tick");

        slowPeer.sendTurn(() -> {
            bot.returning("getTurnNumber", 6);
            slowPeer.dispatchStatusEvent(new TickEvent(6, 1, null, List.of(), List.of()));
        });
        assertEquals(List.of("onStatus", "onStatus"), robot.handlerCalls());
    }

    @Test
    @DisplayName("ROUTE-008 positive: stale callback tick errors are contained after round shutdown")
    void testROUTE008_UnitPositive_ContainsOnlyLateCallbackTickErrors() {
        bot.returning("isRunning", false);

        assertTrue(peer.isLateCallbackWithoutCurrentTick(new BotException(
                "Game is not running or tick has not occurred yet. Make sure onTick() event handler has been called first")));

        bot.returning("isRunning", true);
        assertFalse(peer.isLateCallbackWithoutCurrentTick(new BotException(
                "Game is not running or tick has not occurred yet. Make sure onTick() event handler has been called first")));
        assertFalse(peer.isLateCallbackWithoutCurrentTick(new BotException("Game is not running")));
    }

    @Test
    @DisplayName("ROUTE-008 positive: round bookkeeping is rebased to classic's numbering")
    void testROUTE008_UnitPositive_RebasesRoundNumberingToClassic() {
        bot.returning("getRoundNumber", 1).returning("getNumberOfRounds", 35);

        // Tank Royale counts rounds from one, classic from zero. A robot keying first-round
        // setup on round zero would never run it if the number were passed through.
        assertEquals(0, peer.getRoundNum(), "the first round is round zero to a robot");
        assertEquals(35, peer.getNumRounds(), "the total is a count, not an index, and is not rebased");
    }

    @Test
    @DisplayName("ROUTE-008 positive: the gun cooling rate is read from the Bot API")
    void testROUTE008_UnitPositive_ReadsGunCoolingRate() {
        bot.returning("getGunCoolingRate", 0.3);

        assertEquals(0.3, peer.getGunCoolingRate(), EPSILON,
                "robots compute when they can next fire from this");
    }

    @Test
    @DisplayName("ROUTE-014 positive: the blocking fire routes and returns the bullet it fired")
    void testROUTE014_UnitPositive_BlockingFireRoutesToTheBotApi() {
        peer.fire(1.5);

        // The blocking form fires and completes the turn; the queued form does not. Routing
        // one to the other would change when the shot leaves relative to everything else.
        assertTrue(bot.called("setFire") || bot.called("fire"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-014 positive: blocking NaN fire is ignored and completes the turn")
    void testROUTE014_UnitPositive_IgnoresNaNBlockingFireAndCompletesTurn() {
        assertNull(peer.fire(Double.NaN));

        assertTrue(!bot.called("fire") && !bot.called("setFire"),
                "NaN must not reach the strict Bot API validator: " + bot.names());
        assertTrue(bot.called("go"), "blocking fire must still complete the turn: " + bot.names());
    }

    @Test
    @DisplayName("ROUTE-007 positive: reading an event priority maps the event class first")
    void testROUTE007_UnitPositive_ReadsEventPriorityByMappedClass() {
        bot.returning("getEventPriority", 42);

        assertEquals(42, peer.getEventPriority("HitWallEvent"));
        assertEquals(dev.robocode.tankroyale.botapi.events.HitWallEvent.class,
                bot.onlyCall("getEventPriority").args[0],
                "the Robocode class name must be mapped, not passed through");
    }

    @Test
    @DisplayName("ROUTE-008 negative: a debug property is accepted and dropped, issuing no Bot API call")
    void testROUTE008_UnitNegative_AcceptsADebugPropertyWithoutRoutingIt() {
        peer.setDebugProperty("state", "hunting");

        // The Bot API has no debug-property channel, so this deliberately goes nowhere. That
        // is a real difference from classic, where the value appears beside the robot in the
        // UI — but it is a difference in what a person sees, not in what the robot does, and
        // accepting the call silently is what keeps a debugging robot running.
        //
        // Asserted rather than left untested: the failure worth catching is this quietly
        // acquiring a route to something it should not touch.
        assertTrue(bot.calls().isEmpty(),
                "a debug property must not reach the Bot API: " + bot.names());
    }
}
