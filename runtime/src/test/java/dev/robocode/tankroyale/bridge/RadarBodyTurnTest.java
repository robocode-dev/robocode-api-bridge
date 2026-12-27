package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for ROUTE-015 — a radar that is independent of the body, but follows a gun that is independent of
 * the body too, loses the body's turn from the turn it has left, as in Classic.
 */
class RadarBodyTurnTest {

    private static final double EPSILON = 1e-9;

    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create();
        peer = new BotPeer(new StubRobot(), bot.asBot());
        flags(true, true, false);
        // The Bot API counts a turn to the left as positive
        bot.returning("getVersion", "1.7.1").returning("getTurnNumber", 5)
                .returning("getTurnRate", 8.0).returning("getRadarTurnRemaining", 30.0);
    }

    private void flags(boolean gunForBody, boolean radarForBody, boolean radarForGun) {
        bot.returning("isAdjustGunForBodyTurn", gunForBody).returning("isAdjustRadarForBodyTurn", radarForBody)
                .returning("isAdjustRadarForGunTurn", radarForGun);
    }

    private void sendTurn() {
        bot.clear();
        peer.sendTurn(() -> { });
    }

    @Test
    @DisplayName("ROUTE-015 positive: the body's turn is taken from the turn the radar has left")
    void testROUTE015_UnitPositive_BodyTurnIsTakenFromTheRadar() {
        sendTurn();
        assertEquals(22.0, bot.onlyCall("setTurnRadarLeft").doubleArg(0), EPSILON);

        bot.returning("getTurnNumber", 6).returning("getTurnRate", -8.0).returning("getRadarTurnRemaining", 0.0);
        sendTurn();
        assertEquals(8.0, bot.onlyCall("setTurnRadarLeft").doubleArg(0), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-015 positive: the speed of the coming turn limits the body's turn")
    void testROUTE015_UnitPositive_SpeedLimitsTheBodyTurn() {
        bot.returning("getTurnRate", 10.0).returning("getSpeed", 7.0).returning("getTargetSpeed", 8.0);
        sendTurn();
        assertEquals(26.0, bot.onlyCall("setTurnRadarLeft").doubleArg(0), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-015 negative: only that combination of flags takes the body's turn from the radar")
    void testROUTE015_UnitNegative_OtherFlagsLeaveTheRadarAlone() {
        for (int i = 0; i < 8; i++) {
            if (i == 3) continue; // the combination above
            flags((i & 1) != 0, (i & 2) != 0, (i & 4) != 0);
            bot.returning("getTurnNumber", 10 + i);
            sendTurn();
            assertFalse(bot.called("setTurnRadarLeft"), "flags " + i);
        }
    }

    @Test
    @DisplayName("ROUTE-015 negative: the body's turn is taken once a turn, and again in the next round")
    void testROUTE015_UnitNegative_BodyTurnIsTakenOnce() {
        sendTurn();
        sendTurn();
        assertFalse(bot.called("setTurnRadarLeft"));

        peer.beginRoundRun();
        sendTurn();
        assertTrue(bot.called("setTurnRadarLeft"));
    }

    @Test
    @DisplayName("ROUTE-015 negative: a server that takes the body's turn from the radar itself is left to do it")
    void testROUTE015_UnitNegative_OlderServerDoesItItself() {
        for (String version : new String[] {"1.4.0", "1.6.0", "1.7.0"}) {
            bot.returning("getVersion", version);
            sendTurn();
            assertFalse(bot.called("setTurnRadarLeft"), version);
        }
        for (String version : new String[] {"1.7.1", "1.8.0", "1.10.0", "2.0.0", "1.8.0-SNAPSHOT"}) {
            assertFalse(RadarBodyTurn.isMadeByServer(version), version);
        }
    }

    @Test
    @DisplayName("ROUTE-015 negative: a radar that turns without end, or a body that stands still, changes nothing")
    void testROUTE015_UnitNegative_NothingToTake() {
        bot.returning("getRadarTurnRemaining", Double.POSITIVE_INFINITY);
        sendTurn();
        assertFalse(bot.called("setTurnRadarLeft"));

        bot.returning("getTurnNumber", 6).returning("getTurnRate", 0.0).returning("getRadarTurnRemaining", 30.0);
        sendTurn();
        assertFalse(bot.called("setTurnRadarLeft"));
    }

    @Test
    @DisplayName("ROUTE-015 positive: the body's turn is worked out as the server does")
    void testROUTE015_UnitPositive_BodyTurnFollowsTheServersRules() {
        // turn rate, speed, target speed, and the turn made at the speed the server gives the body first
        double[][] cases = {
                {10, 0, 0, 10}, {-10, 0, 0, -10}, {4, 8, 8, 4}, {10, 8, 8, 4}, {-10, -8, -8, -4},
                {10, 0, 8, 9.25}, {10, 0, -8, 9.25}, {10, 0, 0.4, 9.7}, {10, 4, 8, 6.25}, {10, 8, 2, 5.5},
                {10, 8, 7.5, 4.375}, {10, 8, -8, 7.75}, {10, 1, -8, 9.625}, {10, -1, 8, 9.625}, {10, 5, 0, 10},
                {10, 1, 0, 10},
        };
        for (double[] c : cases) {
            assertEquals(c[3], RadarBodyTurn.bodyTurn(c[0], c[1], c[2]), EPSILON, java.util.Arrays.toString(c));
        }
    }
}
