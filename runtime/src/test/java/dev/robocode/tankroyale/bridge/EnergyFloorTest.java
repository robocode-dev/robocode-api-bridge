package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BulletState;
import dev.robocode.tankroyale.botapi.events.BulletHitBotEvent;
import dev.robocode.tankroyale.botapi.events.HitBotEvent;
import dev.robocode.tankroyale.botapi.events.ScannedBotEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.BulletHitEvent;
import robocode.HitRobotEvent;
import robocode.RobotStatus;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Acceptance evidence for PHY-010: a robot reads no energy as exactly zero, its own and another's.
 *
 * Tank Royale reports a destroyed bot's energy as negative, so a robot that read its energy in
 * its last turn saw, for example, -10 where Classic shows 0 (AN-731). The server also
 * counts a remainder below 1E-6 as none. Every path a robot can
 * read an energy through is checked, because each can look right on its own.
 */
class EnergyFloorTest {

    private static final double EPSILON = 1e-9;

    @Test
    @DisplayName("PHY-010 positive: a destroyed bot's negative energy reads as 0 on the getter and the status")
    void testPHY010_UnitPositive_NegativeEnergyReadsAsZeroOnBothPaths() {
        RecordingBot bot = RecordingBot.create().returning("getEnergy", -10.0).returning("getTurnNumber", 12);
        BotPeer peer = new BotPeer(new StubRobot(), bot.asBot());

        assertEquals(0.0, peer.getEnergy(), EPSILON, "the getter");
        RobotStatus status = IBotToRobotStatusMapper.map(bot.asBot());
        assertEquals(0.0, status.getEnergy(), EPSILON, "the status");
    }

    @Test
    @DisplayName("PHY-010 negative: a positive energy is reported unchanged on both paths")
    void testPHY010_UnitNegative_PositiveEnergyIsNotChanged() {
        RecordingBot bot = RecordingBot.create().returning("getEnergy", 0.375).returning("getTurnNumber", 12);
        BotPeer peer = new BotPeer(new StubRobot(), bot.asBot());

        assertEquals(0.375, peer.getEnergy(), EPSILON, "the getter");
        RobotStatus status = IBotToRobotStatusMapper.map(bot.asBot());
        assertEquals(0.375, status.getEnergy(), EPSILON, "the status");
    }

    @Test
    @DisplayName("PHY-010 positive: a remainder the server counts as none reads as exactly 0 on the getter and the status")
    void testPHY010_UnitPositive_ARemainderCountedAsNoneReadsAsZero() {
        RecordingBot bot = RecordingBot.create().returning("getEnergy", 5e-7).returning("getTurnNumber", 12);

        assertEquals(0.0, new BotPeer(new StubRobot(), bot.asBot()).getEnergy(), "the getter");
        assertEquals(0.0, IBotToRobotStatusMapper.map(bot.asBot()).getEnergy(), "the status");
    }

    @Test
    @DisplayName("PHY-010 positive: another robot without energy reads as exactly 0 in every event that tells it")
    void testPHY010_UnitPositive_AnotherRobotWithoutEnergyReadsAsZero() {
        for (double energy : new double[] {5e-7, -10}) {
            assertEquals(List.of(0.0, 0.0, 0.0, 0.0, 0.0), energiesTold(energy));
        }
    }

    @Test
    @DisplayName("PHY-010 negative: another robot's positive energy is reported unchanged")
    void testPHY010_UnitNegative_AnotherRobotsPositiveEnergyIsNotChanged() {
        assertEquals(List.of(0.375, 0.375, 0.375, 0.375, 0.375), energiesTold(0.375));
    }

    @Test
    @DisplayName("PHY-010 positive: a robot without energy stands still to itself and to others")
    void testPHY010_UnitPositive_RobotWithoutEnergyHasNoVelocity() {
        assertEquals(List.of(0.0, 0.0, 0.0), velocitiesTold(5e-7));
    }

    @Test
    @DisplayName("PHY-010 negative: a robot with energy keeps its velocity")
    void testPHY010_UnitNegative_RobotWithEnergyKeepsItsVelocity() {
        assertEquals(List.of(-6.0, -6.0, -6.0), velocitiesTold(0.01));
    }

    @Test
    @DisplayName("PHY-010 negative: a destroyed robot keeps the velocity it had")
    void testPHY010_UnitNegative_DestroyedRobotKeepsItsVelocity() {
        assertEquals(List.of(-6.0, -6.0, -6.0), velocitiesTold(-10));
    }

    private static List<Double> velocitiesTold(double energy) {
        RecordingBot bot = RecordingBot.create()
                .returning("getEnergy", energy).returning("getSpeed", -6.0).returning("getTurnNumber", 13);
        return List.of(new BotPeer(new StubRobot(), bot.asBot()).getVelocity(),
                IBotToRobotStatusMapper.map(bot.asBot()).getVelocity(),
                ScannedRobotEventMapper.map(new ScannedBotEvent(13, 1, 9, energy, 150, 360, 5, -6), bot.asBot(), new ArrivedStates(bot.asBot())).getVelocity());
    }

    private static List<Double> energiesTold(double energy) {
        List<Double> told = new ArrayList<>();
        RecordingBot bot = RecordingBot.create().returning("setFire", true).returning("getTurnNumber", 13);
        StubRobot robot = new StubRobot();
        BotPeer peer = new BotPeer(robot, bot.asBot());
        var bullet = new BulletState(41, 1, 1.5, 150, 360, 90, null);
        var hit = new BulletHitBotEvent(13, 9, bullet, 6.0, energy);
        var ram = new HitBotEvent(13, 9, energy, 150, 360, true);

        told.add(ScannedRobotEventMapper.map(new ScannedBotEvent(13, 1, 9, energy, 150, 360, 5, 39), bot.asBot(), new ArrivedStates(bot.asBot())).getEnergy());
        told.add(HitRobotEventMapper.map(ram, bot.asBot(), new ArrivedStates(bot.asBot())).getEnergy());
        told.add(BulletHitEventMapper.map(hit, bot.asBot()).getEnergy());
        peer.dispatchHitRobotEvent(ram);
        peer.setFire(1.5);
        peer.registerFiredBullet(bullet);
        peer.dispatchBulletHitEvent(hit);
        for (Object event : robot.handlerEvents()) {
            if (event instanceof HitRobotEvent) told.add(((HitRobotEvent) event).getEnergy());
            if (event instanceof BulletHitEvent) told.add(((BulletHitEvent) event).getEnergy());
        }
        return told;
    }
}
