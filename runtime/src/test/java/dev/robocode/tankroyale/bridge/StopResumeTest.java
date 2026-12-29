package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ROUTE-021: stop() and resume() change the robot's orders as Classic does, and never hold the robot back. */
class StopResumeTest {

    private static final List<String> ORDERS =
            List.of("setForward", "setTurnLeft", "setTurnGunLeft", "setTurnRadarLeft");

    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create();
        peer = new BotPeer(new StubRobot(), bot.asBot());
        peer.beginRoundRun();
        peer.setResume(); // a round starts as stopped
        bot.clear();
    }

    @Test
    @DisplayName("ROUTE-021 positive: stop sets every order to 0, and resume brings them back")
    void testROUTE021_UnitPositive_StopSavesTheOrdersAndResumeBringsThemBack() {
        remaining(50, -30, 20, -10);
        peer.setStop(false);
        assertOrders(0, 0, 0, 0);
        assertFalse(bot.called("go"), "setStop() must not end the turn: " + bot.names());

        remaining(0, 0, 0, 0);
        peer.setResume();
        assertOrders(50, -30, 20, -10);
        assertFalse(bot.called("go"), "setResume() must not end the turn: " + bot.names());
    }

    @Test
    @DisplayName("ROUTE-021 positive: the blocking forms take one turn each")
    void testROUTE021_UnitPositive_TheBlockingFormsTakeOneTurn() {
        remaining(50, 0, 0, 0);
        peer.stop(false);
        assertEquals(1, count("go"), bot.names());
        assertOrders(0, 0, 0, 0);

        peer.resume();
        assertEquals(1, count("go"), bot.names());
        assertOrders(50, 0, 0, 0);
    }

    @Test
    @DisplayName("ROUTE-021 positive: a second stop also sets the orders to 0, and saves them only when it overwrites")
    void testROUTE021_UnitPositive_ASecondStopSavesOnlyWhenItOverwrites() {
        remaining(50, 0, 0, 0);
        peer.setStop(false);
        bot.clear();
        remaining(7, 0, 0, 0);
        peer.setStop(false);
        assertOrders(0, 0, 0, 0);
        peer.setResume();
        assertOrders(50, 0, 0, 0);

        remaining(50, 0, 0, 0);
        peer.setStop(false);
        remaining(7, 0, 0, 0);
        peer.setStop(true);
        bot.clear();
        peer.setResume();
        assertOrders(7, 0, 0, 0);
    }

    @Test
    @DisplayName("ROUTE-021 positive: the first stop of a round saves nothing unless it overwrites")
    void testROUTE021_UnitPositive_TheFirstStopOfARoundSavesNothing() {
        remaining(50, 0, 0, 0);
        peer.setStop(false);
        peer.beginRoundRun();
        bot.clear();

        remaining(8, 0, 0, 0);
        peer.setStop(false);
        assertOrders(0, 0, 0, 0);
        peer.setResume();
        assertOrders(50, 0, 0, 0); // saved in the round before, as in Classic

        peer.beginRoundRun();
        remaining(8, 0, 0, 0);
        peer.setStop(true);
        bot.clear();
        peer.setResume();
        assertOrders(8, 0, 0, 0);
    }

    @Test
    @DisplayName("ROUTE-021 negative: a stopped robot is not held back, and the Bot API's own stop is not used")
    void testROUTE021_UnitNegative_AStoppedRobotCanMove() {
        bot.returning("isRunning", true).returning("isStopped", true);
        peer.stop(true);
        assertFalse(bot.called("stop") || bot.called("setStop"), bot.names());

        bot.clear();
        peer.move(100);
        assertEquals(100.0, bot.onlyCall("setForward").doubleArg(0), 1e-9);

        bot.clear();
        peer.resume();
        assertFalse(bot.called("resume") || bot.called("setResume"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-021 negative: resume changes no orders when the robot has already resumed")
    void testROUTE021_UnitNegative_ASecondResumeChangesNothing() {
        remaining(50, 0, 0, 0);
        peer.setResume();

        assertTrue(bot.calls().isEmpty(), bot.names());
    }

    @Test
    @DisplayName("ROUTE-021 positive: resuming before the first stop of a round brings back what was saved last, or nothing")
    void testROUTE021_UnitPositive_ResumeBeforeTheFirstStopReplacesTheOrders() {
        remaining(50, 0, 0, 0);
        peer.setStop(false);
        peer.setResume();
        peer.beginRoundRun();
        bot.clear();
        remaining(100, 0, 0, 0);
        peer.setResume();
        assertOrders(50, 0, 0, 0);

        BotPeer fresh = new BotPeer(new StubRobot(), bot.asBot());
        fresh.beginRoundRun();
        bot.clear();
        fresh.setResume();
        assertOrders(0, 0, 0, 0);
    }

    private void remaining(double distance, double turn, double gunTurn, double radarTurn) {
        bot.returning("getDistanceRemaining", distance).returning("getTurnRemaining", turn)
                .returning("getGunTurnRemaining", gunTurn).returning("getRadarTurnRemaining", radarTurn);
    }

    /** Checks the last order of each kind and forgets the calls. */
    private void assertOrders(double... amounts) {
        for (int i = 0; i < amounts.length; i++) {
            String order = ORDERS.get(i);
            List<Double> given = bot.calls().stream().filter(call -> call.name.equals(order))
                    .map(call -> call.doubleArg(0)).collect(Collectors.toList());
            assertEquals(1, given.size(), order + " in " + bot.names());
            assertEquals(amounts[i], given.get(0), 1e-9, order);
        }
        bot.clear();
    }

    private long count(String name) {
        return bot.calls().stream().filter(call -> call.name.equals(name)).count();
    }
}
