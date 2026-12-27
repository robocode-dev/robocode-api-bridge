package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static java.lang.Math.toRadians;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for ROUTE-015 — the {@code IStandardRobotPeer} surface: stopping,
 * resuming, turning the radar, and the three independence flags.
 *
 * The flags are the interesting part. Each decouples one component from another's rotation,
 * they are near-identically named, and a robot that gets the wrong one still fights — its
 * aim simply drifts. That is the profile of every unexplained score gap in the collection.
 */
class StandardPeerRoutingTest {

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
    @DisplayName("ROUTE-015 positive: stopping and resuming route to their Bot API calls")
    void testROUTE015_UnitPositive_RoutesStopAndResume() {
        peer.stop(false);
        assertTrue(bot.called("stop"), bot.names());
        assertEquals(Boolean.FALSE, bot.onlyCall("stop").args[0]);

        bot.clear();
        peer.resume();
        assertTrue(bot.called("resume"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-015 positive: stop overwrite reaches the Bot API with its argument")
    void testROUTE015_UnitPositive_RoutesStopOverwriteArgument() {
        peer.stop(true);

        assertEquals(Boolean.TRUE, bot.onlyCall("stop").args[0]);
    }

    @Test
    @DisplayName("ROUTE-015 negative: stop overwrite does not call a neighboring Bot API method")
    void testROUTE015_UnitNegative_DoesNotCallAnotherStopAction() {
        peer.stop(true);

        assertEquals(1, bot.calls().size(), bot.names());
        assertEquals("stop", bot.calls().get(0).name);
        assertEquals(Boolean.TRUE, bot.calls().get(0).args[0]);
    }

    @Test
    @DisplayName("ROUTE-015 positive: turning the radar reaches the radar call in degrees")
    void testROUTE015_UnitPositive_RoutesRadarTurnInDegrees() {
        peer.turnRadar(toRadians(120));

        assertEquals(120.0, bot.onlyCall("turnRadarRight").doubleArg(0), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-015 positive: each independence flag reaches its own Bot API setter")
    void testROUTE015_UnitPositive_RoutesEachIndependenceFlagToItsOwnSetter() {
        peer.setAdjustGunForBodyTurn(true);
        assertEquals(true, bot.onlyCall("setAdjustGunForBodyTurn").args[0]);

        bot.clear();
        peer.setAdjustRadarForGunTurn(true);
        assertEquals(true, bot.onlyCall("setAdjustRadarForGunTurn").args[0]);

        bot.clear();
        peer.setAdjustRadarForBodyTurn(true);
        assertEquals(true, bot.onlyCall("setAdjustRadarForBodyTurn").args[0]);
    }

    @Test
    @DisplayName("ROUTE-015 positive: the radar flag for the gun also decides the one for the body")
    void testROUTE015_UnitPositive_RadarFlagForTheGunAlsoSetsTheOneForTheBody() {
        for (boolean adjust : new boolean[] {true, false}) {
            bot.clear();
            peer.setAdjustRadarForGunTurn(adjust);

            assertEquals(adjust, bot.onlyCall("setAdjustRadarForGunTurn").args[0]);
            assertEquals(adjust, bot.onlyCall("setAdjustRadarForBodyTurn").args[0]);
        }
    }

    @Test
    @DisplayName("ROUTE-015 negative: the radar flag for the body stays as the robot set it")
    void testROUTE015_UnitNegative_RadarFlagForTheBodyStaysAsTheRobotSetIt() {
        peer.setAdjustRadarForBodyTurn(false);
        bot.clear();
        peer.setAdjustRadarForGunTurn(true);

        assertFalse(bot.called("setAdjustRadarForBodyTurn"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-015 negative: no radar flag sets the flag for the gun, and no other flag sets a radar flag")
    void testROUTE015_UnitNegative_SettingAnIndependenceFlagLeavesUnrelatedOnesAlone() {
        peer.setAdjustRadarForGunTurn(true);
        peer.setAdjustRadarForBodyTurn(true);
        assertFalse(bot.called("setAdjustGunForBodyTurn"), bot.names());

        bot.clear();
        peer.setAdjustGunForBodyTurn(true);
        assertFalse(bot.called("setAdjustRadarForGunTurn"), bot.names());
        assertFalse(bot.called("setAdjustRadarForBodyTurn"), bot.names());

        bot.clear();
        peer.setAdjustRadarForBodyTurn(true);
        assertFalse(bot.called("setAdjustRadarForGunTurn"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-015 positive: the flag value is passed through rather than assumed true")
    void testROUTE015_UnitPositive_PassesTheFlagValueThroughRatherThanAssumingTrue() {
        // A routing that ignored its argument would pass every test that only ever sets true,
        // and would leave a robot unable to turn the independence off again.
        peer.setAdjustGunForBodyTurn(false);

        assertEquals(false, bot.onlyCall("setAdjustGunForBodyTurn").args[0]);
    }

    @Test
    @DisplayName("ROUTE-015 positive: reading an independence flag reads the matching Bot API flag")
    void testROUTE015_UnitPositive_ReadsEachIndependenceFlagFromItsOwnSource() {
        bot.returning("isAdjustGunForBodyTurn", true)
           .returning("isAdjustRadarForGunTurn", false)
           .returning("isAdjustRadarForBodyTurn", true);

        assertTrue(peer.isAdjustGunForBodyTurn());
        assertFalse(peer.isAdjustRadarForGunTurn());
        assertTrue(peer.isAdjustRadarForBodyTurn());
    }
}
