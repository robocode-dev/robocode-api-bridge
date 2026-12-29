package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import dev.robocode.tankroyale.botapi.BotException;
import dev.robocode.tankroyale.botapi.events.TeamMessageEvent;

import java.io.IOException;
import java.io.NotSerializableException;
import java.io.Serializable;
import java.util.List;
import java.util.Set;

import static java.lang.Math.toRadians;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for ROUTE-009 and ROUTE-010 — the {@code ITeamRobotPeer} and
 * {@code IJuniorRobotPeer} surfaces.
 *
 * Transport tests drive the turn-boundary flush directly because RecordingBot does not
 * run BotImpl.go(). The two-engine blocking-call fixture proves that production turns
 * invoke this boundary automatically.
 *
 * Robocode addresses teammates by name while Tank Royale routes by numeric id. The bridge uses
 * Tank Royale's name map to preserve classic names and translates names back to ids for directed
 * messages and teammate checks.
 */
class TeamAndJuniorPeerRoutingTest {

    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create();
        peer = new BotPeer(new StubRobot(), bot.asBot());
        bot.clear();
    }

    @Test
    @DisplayName("ROUTE-009 positive: one broadcast uses the classic single-message call")
    void testROUTE009_UnitPositive_PreservesTheSingleBroadcastCall() throws IOException {
        peer.broadcastMessage("attack");

        assertFalse(bot.called("broadcastTeamMessage"),
                "messages stay queued until the classic turn is submitted");

        peer.flushTeamMessages();

        assertEquals("attack", bot.onlyCall("broadcastTeamMessage").args[0],
                "a single broadcast keeps its original payload and API call");
        assertFalse(bot.called("broadcastTeamMessageBatch"));
    }

    @Test
    @DisplayName("ROUTE-009 positive: multiple turn messages are sent in one ordered batch")
    void testROUTE009_UnitPositive_BatchesMultipleMessagesInOrder() throws IOException {
        bot.returning("isTeammate", true);
        peer.broadcastMessage("attack");
        peer.sendMessage("7", "regroup");

        peer.flushTeamMessages();

        List<?> messages = (List<?>) bot.onlyCall("broadcastTeamMessageBatch").args[0];
        assertEquals("attack", messages.get(0));
        var routed = (BridgeTeamMessage.RoutedMessage) ((BridgeTeamMessage) messages.get(1)).decode();
        assertEquals(7, routed.getRecipientId());
        assertEquals("regroup", routed.getMessage());
    }

    @Test
    void testROUTE009_UnitPositive_RetainsOverflowInOrderForTheNextTurn() throws IOException {
        int limit = dev.robocode.tankroyale.botapi.Constants.MAX_LOGICAL_TEAM_MESSAGES_PER_TURN;
        for (int index = 0; index < limit + 2; index++) {
            peer.broadcastMessage("message-" + index);
        }

        peer.flushTeamMessages();
        List<?> first = (List<?>) bot.onlyCall("broadcastTeamMessageBatch").args[0];
        assertEquals(limit, first.size());
        assertEquals("message-0", first.get(0));
        assertEquals("message-" + (limit - 1), first.get(limit - 1));

        bot.clear();
        peer.flushTeamMessages();
        assertEquals(List.of("message-" + limit, "message-" + (limit + 1)),
                bot.onlyCall("broadcastTeamMessageBatch").args[0]);

        bot.clear();
        peer.flushTeamMessages();
        assertFalse(bot.called("broadcastTeamMessageBatch"));
        assertFalse(bot.called("broadcastTeamMessage"));
    }

    /**
     * Makes the Bot API refuse any batch of more than two messages as Tank Royale refuses an
     * encoded packet over its size limit, so the peer has to split a batch to deliver it.
     */
    private void refuseBatchesLargerThanTwo(String refusal) {
        bot.onCall("broadcastTeamMessageBatch", () -> {
            List<RecordingBot.Call> calls = bot.calls();
            List<?> batch = (List<?>) calls.get(calls.size() - 1).args[0];
            if (batch.size() > 2) throw new IllegalArgumentException(refusal);
        });
    }

    @Test
    @DisplayName("ROUTE-009 positive: a batch the Bot API refuses as too large is split, and every message still goes out in order")
    void testROUTE009_UnitPositive_SplitsABatchRefusedAsTooLargeKeepingOrderAndRouting() throws IOException {
        bot.returning("isTeammate", true);
        refuseBatchesLargerThanTwo("The team message is larger than the limit of 49152 bytes (counted as encoded)");
        peer.broadcastMessage("hold");
        peer.broadcastMessage("advance");
        peer.sendMessage("7", "flank-left");
        peer.broadcastMessage("fire");
        peer.broadcastMessage("retreat");

        peer.flushTeamMessages();

        // The five-message batch is refused, its halves are tried in order, and the three-message
        // half is refused and split again, so the directed message goes out in a batch of its own
        // that still carries its addressee.
        List<String> sent = new java.util.ArrayList<>();
        for (RecordingBot.Call call : bot.calls()) {
            if (call.name.equals("broadcastTeamMessageBatch")) {
                List<?> batch = (List<?>) call.args[0];
                if (batch.size() > 2) continue;
                for (Object message : batch) {
                    if (message instanceof BridgeTeamMessage) {
                        var routed = (BridgeTeamMessage.RoutedMessage) ((BridgeTeamMessage) message).decode();
                        sent.add("batch-to-" + routed.getRecipientId() + ":" + routed.getMessage());
                    } else {
                        sent.add("batch:" + message);
                    }
                }
            } else if (call.name.equals("sendTeamMessage")) {
                sent.add("to-" + call.args[0] + ":" + call.args[1]);
            } else if (call.name.equals("broadcastTeamMessage")) {
                sent.add("broadcast:" + call.args[0]);
            }
        }
        assertEquals(List.of("batch:hold", "batch:advance", "batch-to-7:flank-left", "batch:fire", "batch:retreat"), sent,
                "every message goes out once, in the order it was sent, and the directed one only to its addressee");
    }

    @Test
    @DisplayName("ROUTE-009 positive: a message refused even alone in a batch goes out with the single-message call")
    void testROUTE009_UnitPositive_SendsAMessageRefusedAloneInABatchOnItsOwn() throws IOException {
        bot.returning("isTeammate", true);
        bot.onCall("broadcastTeamMessageBatch", () -> {
            throw new IllegalArgumentException("The team message is larger than the limit of 49152 bytes (counted as encoded)");
        });
        peer.broadcastMessage("hold");
        peer.sendMessage("7", "flank-left");

        peer.flushTeamMessages();

        assertEquals("hold", bot.onlyCall("broadcastTeamMessage").args[0]);
        Object[] directed = bot.onlyCall("sendTeamMessage").args;
        assertEquals(7, directed[0], "the directed message still reaches only its addressee");
        assertEquals("flank-left", directed[1]);
    }

    @Test
    @DisplayName("ROUTE-009 negative: a batch refused for another reason is not split")
    void testROUTE009_UnitNegative_DoesNotSplitABatchRefusedForAnotherReason() throws IOException {
        refuseBatchesLargerThanTwo("Too many team messages");
        peer.broadcastMessage("hold");
        peer.broadcastMessage("advance");
        peer.broadcastMessage("fire");

        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, peer::flushTeamMessages);

        assertEquals("Too many team messages", refused.getMessage());
        assertEquals(1, bot.calls().stream().filter(call -> call.name.equals("broadcastTeamMessageBatch")).count(),
                "only the size limit is worked around; any other refusal reaches the robot unchanged");
        assertFalse(bot.called("broadcastTeamMessage"));
    }

    @Test
    @DisplayName("ROUTE-009 positive: getName returns the classic name from Tank Royale")
    void testROUTE009_UnitPositive_ReportsClassicBotName() {
        bot.named(0, "legacy.TeamRobot 1.2 (1)");

        assertEquals("legacy.TeamRobot 1.2 (1)", peer.getName());
    }

    @Test
    @DisplayName("ROUTE-009 positive: older Bot APIs fall back to the local robot name")
    void testROUTE009_UnitPositive_FallsBackWhenNameMapApiIsUnavailable() {
        bot = RecordingBot.createWithoutNameMap();
        peer = new BotPeer(new StubRobot(), bot.asBot());
        bot.clear();

        assertEquals("StubRobot", peer.getName());
    }

    @Test
    @DisplayName("ROUTE-009 positive: a message to one teammate is addressed by its numeric id")
    void testROUTE009_UnitPositive_AddressesASingleTeammateByNumericId() throws IOException {
        bot.returning("isTeammate", true);
        peer.sendMessage("7", "regroup");

        peer.flushTeamMessages();

        Object[] args = bot.onlyCall("sendTeamMessage").args;
        assertEquals(7, args[0], "Robocode names teammates; Tank Royale numbers them");
        assertEquals("regroup", args[1]);
    }

    @Test
    @DisplayName("ROUTE-009 positive: a directed message by classic name reaches that teammate")
    void testROUTE009_UnitPositive_AddressesTeammateByClassicName() throws IOException {
        String teammateName = "legacy.TeamRobot 1.2 (1)";
        bot.named(7, teammateName).returning("getTeammateIds", Set.of(7)).returning("isTeammate", true);

        peer.sendMessage(teammateName, "regroup");

        peer.flushTeamMessages();

        Object[] args = bot.onlyCall("sendTeamMessage").args;
        assertEquals(7, args[0]);
        assertEquals("regroup", args[1]);
    }

    @Test
    @DisplayName("ROUTE-009 negative: another teammate does not receive a directed message")
    void testROUTE009_UnitNegative_HidesDirectedMessageFromOtherTeammates() throws IOException {
        bot.returning("getMyId", 4);
        var routed = BridgeTeamMessage.forRecipient(3, "flank left");
        var event = new TeamMessageEvent(3,
                new dev.robocode.tankroyale.botapi.TeamMessageBatch(List.of(routed)), 9);
        bot.named(9, "sender").returning("getEvents", List.of(event));

        assertEquals(List.of(), peer.getMessageEvents());
    }

    @Test
    @DisplayName("ROUTE-009 negative: an unaddressable teammate name is refused, not silently dropped")
    void testROUTE009_UnitNegative_RefusesAnUnaddressableTeammateName() {
        // A name outside this team's name map has no Tank Royale id. Failing loudly is right:
        // a silently dropped message leaves the sender believing its team was told.
        assertThrows(BotException.class, () -> peer.sendMessage("Leader", "regroup"));
        assertFalse(bot.called("sendTeamMessage"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-009 negative: a non-serializable team payload preserves classic's failure")
    void testROUTE009_UnitNegative_PreservesLegacySerializationFailure() {
        assertThrows(NotSerializableException.class,
                () -> peer.broadcastMessage(new NonSerializableMessage()));
        assertFalse(bot.called("broadcastTeamMessage"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-009 positive: teammates are reported with their classic names")
    void testROUTE009_UnitPositive_ReportsTeammatesAsNames() {
        bot.named(4, "legacy.TeamRobot 1.2 (1)")
                .returning("getTeammateIds", Set.of(4));

        assertArrayEquals(new String[] { "legacy.TeamRobot 1.2 (1)" }, peer.getTeammates());
    }

    @Test
    @DisplayName("ROUTE-009 positive: unmapped teammate ids receive stable aliases")
    void testROUTE009_UnitPositive_FallsBackToAnonymousTeammateAliases() {
        bot.returning("getTeammateIds", Set.of(4));

        assertArrayEquals(new String[] { "tankroyale.anonymous.Bot4 1.0" }, peer.getTeammates());
    }

    @Test
    @DisplayName("ROUTE-009 negative: no teammates reports absence rather than an empty team")
    void testROUTE009_UnitNegative_ReportsAbsentTeammatesAsNull() {
        bot.returningNull("getTeammateIds");

        // Classic returns null for a robot with no team, and robots branch on it. An empty
        // array would tell a lone robot it is in a team of nobody.
        assertNull(peer.getTeammates());
    }

    @Test
    @DisplayName("ROUTE-009 negative: an empty teammate set reports absence as null")
    void testROUTE009_UnitNegative_ReportsEmptyTeammateSetAsNull() {
        bot.returning("getTeammateIds", Set.of());

        assertNull(peer.getTeammates());
    }

    @Test
    @DisplayName("ROUTE-009 positive: a teammate check routes by id")
    void testROUTE009_UnitPositive_ChecksTeammateByNumericId() {
        bot.returning("isTeammate", true);

        assertTrue(peer.isTeammate("9"));
        assertEquals(9, bot.onlyCall("isTeammate").args[0]);
    }

    @Test
    @DisplayName("ROUTE-009 positive: a teammate check accepts the classic name")
    void testROUTE009_UnitPositive_ChecksTeammateByClassicName() {
        String teammateName = "legacy.TeamRobot 1.2 (1)";
        bot.named(9, teammateName)
                .returning("getTeammateIds", Set.of(9))
                .returning("isTeammate", true);

        assertTrue(peer.isTeammate(teammateName));
        assertEquals(9, bot.onlyCall("isTeammate").args[0]);
    }

    @Test
    @DisplayName("ROUTE-009 positive: a robot counts as its own teammate, as in Classic")
    void testROUTE009_UnitPositive_TreatsTheRobotsOwnNameAsATeammate() {
        // Classic's TeamRobotProxy answers true for the robot's own name. A robot that keeps itself on its list of
        // robots takes itself for an enemy without it (cb.fire.Firestarter).
        String ownName = "legacy.TeamRobot 1.2 (2)";
        bot.returning("getMyId", 4).named(4, ownName)
                .returning("getTeammateIds", Set.of(9))
                .returning("isTeammate", false);

        assertTrue(peer.isTeammate(ownName));
        assertFalse(peer.isTeammate("legacy.TeamRobot 1.2 (3)"), "another copy of the robot is not a teammate");
        assertFalse(peer.isTeammate(null));
    }

    @Test
    @DisplayName("ROUTE-009 positive: a robot without a team counts as its own teammate")
    void testROUTE009_UnitPositive_TreatsTheOwnNameAsATeammateWithoutATeam() {
        String ownName = "legacy.TeamRobot 1.2";
        bot.returning("getMyId", 4).named(4, ownName).returning("getTeammateIds", null);

        assertTrue(peer.isTeammate(ownName));
    }

    @Test
    @DisplayName("ROUTE-009 negative: an unparseable name is not a teammate and asks nothing")
    void testROUTE009_UnitNegative_TreatsAnUnparseableNameAsNotATeammate() {
        assertFalse(peer.isTeammate("Leader"));
        assertFalse(bot.called("isTeammate"),
                "there is no id to ask about, so the Bot API is not asked: " + bot.names());
    }

    @Test
    @DisplayName("ROUTE-009 positive: message events are read from the Bot API's events")
    void testROUTE009_UnitPositive_ReadsMessageEventsFromTheBotApi() {
        List<robocode.MessageEvent> events = peer.getMessageEvents();

        assertEquals(List.of(), events, "no events yet, but the call must not fail");
    }

    @Test
    @DisplayName("ROUTE-009 positive: a message event exposes its sender's classic name")
    void testROUTE009_UnitPositive_MapsMessageSenderToClassicName() {
        String senderName = "legacy.TeamRobot 1.2 (1)";
        bot.named(12, senderName)
                .returning("getEvents", List.of(new TeamMessageEvent(3, "attack", 12)));

        List<robocode.MessageEvent> events = peer.getMessageEvents();

        assertEquals(1, events.size());
        assertEquals(senderName, events.get(0).getSender());
        assertEquals("attack", events.get(0).getMessage());
    }

    @Test
    @DisplayName("ROUTE-009 positive: a batch becomes ordered classic message events for its recipient")
    void testROUTE009_UnitPositive_ExpandsAnOrderedBatchForItsRecipient() throws IOException {
        String senderName = "legacy.TeamRobot 1.2 (1)";
        var event = new TeamMessageEvent(3,
                new dev.robocode.tankroyale.botapi.TeamMessageBatch(List.of(
                        "attack",
                        BridgeTeamMessage.forRecipient(5, "regroup"),
                        BridgeTeamMessage.forRecipient(6, "private"))),
                12);
        bot.named(12, senderName)
                .returning("getMyId", 5)
                .returning("getEvents", List.of(event));

        List<robocode.MessageEvent> events = peer.getMessageEvents();

        assertEquals(2, events.size());
        assertEquals("attack", events.get(0).getMessage());
        assertEquals("regroup", events.get(1).getMessage());
        assertEquals(senderName, events.get(0).getSender());
        assertEquals(senderName, events.get(1).getSender());
    }

    @Test
    @DisplayName("ROUTE-009 positive: recipient order spans items and consecutive sender batches")
    void testROUTE009_UnitPositive_PreservesOrderAcrossSenderBatches() throws IOException {
        var firstBatch = new TeamMessageEvent(3,
                new dev.robocode.tankroyale.botapi.TeamMessageBatch(List.of(
                        "a1",
                        BridgeTeamMessage.forRecipient(5, "a2"),
                        BridgeTeamMessage.forRecipient(6, "filtered"),
                        "a3")),
                12);
        var secondBatch = new TeamMessageEvent(3,
                new dev.robocode.tankroyale.botapi.TeamMessageBatch(List.of(
                        "b1",
                        BridgeTeamMessage.forRecipient(5, "b2"))),
                13);
        bot.named(12, "sender-1")
                .named(13, "sender-2")
                .returning("getMyId", 5)
                .returning("getEvents", List.of(firstBatch, secondBatch));

        List<robocode.MessageEvent> events = peer.getMessageEvents();

        assertEquals(List.of("a1", "a2", "a3", "b1", "b2"),
                events.stream().map(robocode.MessageEvent::getMessage)
                        .collect(java.util.stream.Collectors.toList()));
        assertEquals(List.of("sender-1", "sender-1", "sender-1", "sender-2", "sender-2"),
                events.stream().map(robocode.MessageEvent::getSender)
                        .collect(java.util.stream.Collectors.toList()));
    }

    @Test
    @DisplayName("ROUTE-010 positive: the junior turn-and-move reaches the Bot API")
    void testROUTE010_UnitPositive_RoutesTheJuniorTurnAndMove() {
        peer.turnAndMove(80, toRadians(45));

        assertTrue(bot.calls().stream()
                        .anyMatch(call -> call.name.equals("setForward")
                                && call.args.length == 1
                                && call.doubleArg(0) == 80),
                "the junior move must pass its distance through unchanged: " + bot.calls());
        assertTrue(bot.calls().stream()
                        .anyMatch(call -> call.name.equals("setTurnRight")
                                && call.args.length == 1
                                && call.doubleArg(0) == 45),
                "the junior turn must reach the Bot API as 45 degrees: " + bot.calls());
    }

    @Test
    @DisplayName("ROUTE-010 negative: the angle is converted rather than passed through as radians")
    void testROUTE010_UnitNegative_DoesNotPassTheAngleThroughAsRadians() {
        peer.turnAndMove(80, toRadians(45));

        // A distance is a distance and an angle is an angle: only one of them converts. Passing
        // 0.785 into a degrees parameter turns the robot by about three quarters of a degree
        // where it asked for forty-five, every time, with nothing to show why.
        assertTrue(bot.calls().stream()
                        .anyMatch(call -> call.name.equals("setTurnRight")
                                && call.args.length == 1
                                && call.doubleArg(0) == 45),
                "the turn must receive 45 degrees, not the raw radian value: " + bot.calls());
    }

    @Test
    @DisplayName("ROUTE-010 positive: a JuniorRobot's curve to the right turns right, and one to the left turns left")
    void testROUTE010_UnitPositive_TurnsAJuniorRobotTheWayItAsks() {
        var turned = new java.util.ArrayList<Double>();
        var junior = new robocode.JuniorRobot();
        junior.setPeer((robocode.robotinterfaces.peer.IBasicRobotPeer) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{robocode.robotinterfaces.peer.IJuniorRobotPeer.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("turnAndMove")) turned.add((Double) args[1]);
                    return null;
                }));

        junior.turnAheadRight(80, 45);
        junior.turnAheadLeft(80, 45);
        junior.turnBackLeft(80, 45);
        junior.turnBackRight(80, 45);

        assertEquals(List.of(toRadians(45), toRadians(-45), toRadians(45), toRadians(-45)), turned);
    }

    @Test
    @DisplayName("ROUTE-010 negative: a curve to the left or backward does not get a negative maximum turn rate")
    void testROUTE010_UnitNegative_DoesNotLimitTheCurveToANegativeTurnRate() {
        bot.returning("getSpeed", -4.0).returning("isRunning", true);

        peer.turnAndMove(-80, toRadians(40));

        // The Bot API takes a negative maximum as 0, and the robot would drive straight on
        assertTrue(bot.calls().stream().anyMatch(call -> call.name.equals("setMaxTurnRate") && call.doubleArg(0) == 2),
                "the maximum turn rate must be 40 * 4 / 80: " + bot.calls());
        assertTrue(bot.calls().stream().noneMatch(call -> call.name.equals("setMaxTurnRate") && call.doubleArg(0) < 0),
                "the maximum turn rate must not be negative: " + bot.calls());
    }

    @Test
    @DisplayName("ROUTE-010 negative: what is left of the curve is not dropped, and it takes no turn of its own to end it")
    void testROUTE010_UnitNegative_DoesNotDropWhatIsLeftOfTheCurve() {
        bot.returning("isRunning", true);

        peer.turnAndMove(80, toRadians(45));

        assertTrue(bot.calls().stream().noneMatch(call -> (call.name.equals("setForward") || call.name.equals("setTurnRight"))
                && call.doubleArg(0) == 0), "Classic keeps the orders: " + bot.calls());
        assertEquals("setMaxTurnRate", bot.calls().get(bot.calls().size() - 1).name, "no turn after the curve: " + bot.calls());
    }

    @Test
    @DisplayName("ROUTE-010 negative: a curve does not go on without a turn when the robot has been stopped")
    void testROUTE010_UnitNegative_DoesNotSkipTheTurnThatStopsAStoppedRobot() {
        var stopped = new IllegalStateException("the Bot API stops the robot's thread in go()");
        bot.returning("isRunning", false).onCall("go", () -> {
            throw stopped;
        });

        // Without the turn, a robot that curves in an endless loop keeps a processor core busy after its death
        assertSame(stopped, assertThrows(IllegalStateException.class, () -> peer.turnAndMove(80, toRadians(45))));
    }

    private static final class NonSerializableMessage implements Serializable {
        private final Object payload = new Object();
    }
}
