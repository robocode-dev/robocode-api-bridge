package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.RobotStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Acceptance evidence for PHY-009: a robot's energy is never reported below zero.
 *
 * Tank Royale reports a destroyed bot's energy as negative, so a robot that read its energy in
 * its last turn saw, for example, -10 where Classic shows 0 (AN-731). Both paths a robot can
 * read its energy through are checked, because each can look right on its own.
 */
class EnergyFloorTest {

    private static final double EPSILON = 1e-9;

    @Test
    @DisplayName("PHY-009 positive: a destroyed bot's negative energy reads as 0 on the getter and the status")
    void testPHY009_UnitPositive_NegativeEnergyReadsAsZeroOnBothPaths() {
        RecordingBot bot = RecordingBot.create().returning("getEnergy", -10.0).returning("getTurnNumber", 12);
        BotPeer peer = new BotPeer(new StubRobot(), bot.asBot());

        assertEquals(0.0, peer.getEnergy(), EPSILON, "the getter");
        RobotStatus status = IBotToRobotStatusMapper.map(bot.asBot());
        assertEquals(0.0, status.getEnergy(), EPSILON, "the status");
    }

    @Test
    @DisplayName("PHY-009 negative: a positive energy is reported unchanged on both paths")
    void testPHY009_UnitNegative_PositiveEnergyIsNotChanged() {
        RecordingBot bot = RecordingBot.create().returning("getEnergy", 0.375).returning("getTurnNumber", 12);
        BotPeer peer = new BotPeer(new StubRobot(), bot.asBot());

        assertEquals(0.375, peer.getEnergy(), EPSILON, "the getter");
        RobotStatus status = IBotToRobotStatusMapper.map(bot.asBot());
        assertEquals(0.375, status.getEnergy(), EPSILON, "the status");
    }
}
