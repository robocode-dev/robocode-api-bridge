package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for ROUTE-029: the gun is as hot as in Classic until it is ready for the first time in a round. */
class FirstShotTest {

    private static final double EPSILON = 1e-9;
    private static final double COOLING_RATE = 0.1;

    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create().returning("setFire", true).returning("getEnergy", 50.0)
                .returning("getGunCoolingRate", COOLING_RATE);
        peer = new BotPeer(new StubRobot(), bot.asBot());
        peer.beginRoundRun();
    }

    @Test
    @DisplayName("ROUTE-029 positive: a robot reads Classic's heat from the first turn, in its status too")
    void testROUTE029_UnitPositive_TheHeatIsClassics() {
        for (int turn = 1; turn <= 40; turn++) {
            atTurn(turn, startHeat(turn));

            assertEquals(startHeat(turn - 1), peer.getGunHeat(), EPSILON, "turn " + turn);
            assertEquals(startHeat(turn - 1), IBotToRobotStatusMapper.map(bot.asBot()).getGunHeat(), EPSILON, "turn " + turn);
        }
    }

    @Test
    @DisplayName("ROUTE-029 positive: a shot is refused in the turn in which only Tank Royale's gun is ready")
    void testROUTE029_UnitPositive_TheShotOfThatTurnIsRefused() {
        atTurn(30, 0);
        assertNull(peer.setFire(1));
        assertFalse(bot.called("setFire"));

        atTurn(31, 0);
        assertNotNull(peer.setFire(1));
    }

    @Test
    @DisplayName("ROUTE-029 negative: the heat after a shot is the server's")
    void testROUTE029_UnitNegative_TheHeatAfterAShotIsTheServers() {
        for (int turn = 32; turn <= 60; turn++) {
            double heat = Math.max(0, 1.6 - COOLING_RATE * (turn - 31));
            atTurn(turn, heat);
            assertEquals(heat, peer.getGunHeat(), EPSILON, "turn " + turn);
        }
    }

    @Test
    @DisplayName("ROUTE-029 negative: the little heat that rounding leaves after a shot still counts")
    void testROUTE029_UnitNegative_TheRestOfRoundingIsKept() {
        double rest = 1.2;
        for (int cooled = 0; cooled < 12; cooled++) rest -= COOLING_RATE;
        assertTrue(rest > 0 && rest < 1e-9, "1.2 less 12 times 0.1 is not 0 in binary numbers: " + rest);
        atTurn(43, rest);

        assertEquals(rest, peer.getGunHeat());
        assertNull(peer.setFire(1));
        assertFalse(bot.called("setFire"));
    }

    @Test
    @DisplayName("ROUTE-029 negative: nothing is added when the server itself starts a round as Classic does")
    void testROUTE029_UnitNegative_AServerThatStartsAsClassicIsNotDelayed() {
        for (int turn = 1; turn <= 40; turn++) {
            atTurn(turn, startHeat(turn - 1));
            assertEquals(startHeat(turn - 1), peer.getGunHeat(), EPSILON, "turn " + turn);
        }
        atTurn(31, 0);
        assertNotNull(peer.setFire(1));
    }

    private void atTurn(int turn, double heat) {
        bot.returning("getTurnNumber", turn).returning("getGunHeat", heat);
    }

    /** The heat of a gun that has cooled the given number of times since the round started. */
    private static double startHeat(int cooled) {
        double heat = 3;
        for (int i = 0; i < cooled; i++) heat = Math.max(0, heat - COOLING_RATE);
        return heat;
    }
}
