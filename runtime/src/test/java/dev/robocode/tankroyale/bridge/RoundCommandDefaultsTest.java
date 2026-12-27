package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.AdvancedRobot;
import robocode.Robot;
import robocode.robotinterfaces.IBasicRobot;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for ROUTE-016 — who gets fire assistance, and what a robot's commands start from in a round.
 *
 * Classic gives a robot fresh commands every round, while one Bot API bot lives through the whole battle.
 */
class RoundCommandDefaultsTest {

    private static final double EPSILON = 1e-9;

    private RecordingBot bot;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create();
    }

    private BotPeer peerOf(IBasicRobot robot) {
        BotPeer peer = new BotPeer(robot, bot.asBot());
        bot.clear();
        return peer;
    }

    private Object lastFireAssist() {
        return bot.calls().stream().filter(call -> call.name.equals("setFireAssist"))
                .reduce((first, second) -> second).orElseThrow().args[0];
    }

    // The Bot API changes fire assistance with this flag
    private void assertFireAssistSetAfterTheRadarFlag() {
        List<String> names = bot.calls().stream().map(call -> call.name).collect(Collectors.toList());
        assertTrue(names.lastIndexOf("setFireAssist") > names.lastIndexOf("setAdjustRadarForGunTurn"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-016 positive: a robot that is not advanced keeps fire assistance whatever its flags")
    void testROUTE016_UnitPositive_OrdinaryRobotKeepsFireAssistance() {
        BotPeer peer = peerOf(new Robot());
        peer.beginRoundRun();
        assertEquals(true, lastFireAssist());

        bot.clear();
        peer.setAdjustRadarForGunTurn(true);
        assertFireAssistSetAfterTheRadarFlag();
        assertEquals(true, lastFireAssist());
    }

    @Test
    @DisplayName("ROUTE-016 negative: an advanced robot never gets fire assistance")
    void testROUTE016_UnitNegative_AdvancedRobotGetsNoFireAssistance() {
        BotPeer peer = peerOf(new AdvancedRobot());
        peer.beginRoundRun();
        assertEquals(false, lastFireAssist());

        bot.clear();
        peer.setAdjustRadarForGunTurn(false);
        assertFireAssistSetAfterTheRadarFlag();
        assertEquals(false, lastFireAssist());
    }

    @Test
    @DisplayName("ROUTE-016 positive: a new round starts with the flags off and the full rates")
    void testROUTE016_UnitPositive_NewRoundStartsWithClassicsDefaults() {
        BotPeer peer = peerOf(new AdvancedRobot());
        peer.beginRoundRun();

        assertEquals(false, bot.onlyCall("setAdjustGunForBodyTurn").args[0]);
        assertEquals(false, bot.onlyCall("setAdjustRadarForGunTurn").args[0]);
        assertEquals(false, bot.onlyCall("setAdjustRadarForBodyTurn").args[0]);
        assertEquals(10.0, bot.onlyCall("setMaxTurnRate").doubleArg(0), EPSILON);
        assertEquals(8.0, bot.onlyCall("setMaxSpeed").doubleArg(0), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-016 positive: the radar flag for the body follows the gun's again in a new round")
    void testROUTE016_UnitPositive_NewRoundForgetsThatTheRobotSetTheRadarFlagForTheBody() {
        BotPeer peer = peerOf(new AdvancedRobot());
        peer.beginRoundRun();
        peer.setAdjustRadarForBodyTurn(false);
        peer.beginRoundRun();
        bot.clear();

        peer.setAdjustRadarForGunTurn(true);

        assertEquals(true, bot.onlyCall("setAdjustRadarForBodyTurn").args[0]);
    }

    @Test
    @DisplayName("ROUTE-016 negative: a new round leaves the robot's colors as they are")
    void testROUTE016_UnitNegative_NewRoundKeepsTheColors() {
        BotPeer peer = peerOf(new AdvancedRobot());
        peer.beginRoundRun();

        assertFalse(bot.calls().stream().anyMatch(call -> call.name.endsWith("Color")), bot.names());
    }
}
