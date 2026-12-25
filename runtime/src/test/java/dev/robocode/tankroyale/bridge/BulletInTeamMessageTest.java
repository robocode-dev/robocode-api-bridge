package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.bridge.sandbox.RobotClassLoader;
import dev.robocode.tankroyale.bridge.sandbox.RobotSandbox;
import dev.robocode.tankroyale.bridge.sandbox.SandboxTestAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import robocode.Bullet;

import java.io.Serializable;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A robot may send its teammates the bullet it fired, as FirestarterTeam does. The bridge's own bullet class is out
 * of the receiving robot's reach, so the bullet must travel as the Classic class the robot knows.
 */
class BulletInTeamMessageTest {

    @TempDir
    Path robotDirectory;

    @BeforeEach
    void receiveAsASandboxedRobot() throws Exception {
        SandboxTestAccess.reset();
        var loader = new RobotClassLoader(
                new URL[] {robotDirectory.toUri().toURL()}, getClass().getClassLoader(), "test.Teammate");
        RobotSandbox.get().install("test.Teammate", loader, robotDirectory.toFile(), null);
    }

    @AfterEach
    void forgetTheRobot() {
        SandboxTestAccess.reset();
    }

    @Test
    @DisplayName("TEAM-002 positive: a teammate receives the bullet the sender fired, alone or inside another object")
    void testTEAM002_UnitPositive_ATeammateReceivesAFiredBullet() throws Exception {
        var bot = RecordingBot.create()
                .named(7, "sample.Shooter")
                .returning("getMyId", 7)
                .returning("getX", 120.0)
                .returning("getY", 340.0)
                .returning("getGunDirection", 30.0)
                .returning("setFire", true)
                .returning("getTurnNumber", 12);
        Bullet fired = new BotPeer(new StubRobot(), bot.asBot()).setFire(1.5);

        assertSameBullet(fired, send(fired));
        assertSameBullet(fired, ((List<?>) send(new ArrayList<>(List.of(fired)))).get(0));
    }

    private static Object send(Serializable message) throws Exception {
        return ((BridgeTeamMessage) BridgeTeamMessage.forTransport(message)).decode();
    }

    private static void assertSameBullet(Bullet expected, Object received) {
        assertSame(Bullet.class, received.getClass(), "the receiver gets the class Classic gives it");
        var bullet = (Bullet) received;
        assertEquals(60.0, bullet.getHeading(), 1e-9);
        assertEquals(120.0, bullet.getX());
        assertEquals(340.0, bullet.getY());
        assertEquals(1.5, bullet.getPower());
        assertEquals("sample.Shooter", bullet.getName());
        assertEquals(expected.getVictim(), bullet.getVictim());
        assertTrue(bullet.isActive());
        assertEquals(expected.hashCode(), bullet.hashCode(), "the bullet keeps its id");
    }
}
