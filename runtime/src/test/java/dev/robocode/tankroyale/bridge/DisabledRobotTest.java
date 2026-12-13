package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.bridge.sandbox.DisabledRobot;
import dev.robocode.tankroyale.bridge.sandbox.RobotSandbox;
import dev.robocode.tankroyale.bridge.sandbox.SandboxTestAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Acceptance evidence for SBX-001 and SBX-003: a robot that breaks the sandbox is disabled as Classic disables it,
 * as far as Tank Royale allows. Classic drains the robot's energy, so it cannot move or fire; the bridge cannot set a
 * bot's energy, so it clears every movement before each turn and refuses to fire.
 */
class DisabledRobotTest {

    @BeforeEach
    void setUp() {
        SandboxTestAccess.reset();
    }

    @AfterEach
    void tearDown() {
        SandboxTestAccess.reset();
    }

    @Test
    @DisplayName("SBX-003 positive: the first security violation disables the robot for the rest of the round")
    void testSBX003_UnitPositive_AViolationDisablesTheRobotForTheRestOfTheRound() {
        RecordingBot bot = RecordingBot.create().returning("setFire", true);
        BotPeer peer = new BotPeer(new StubRobot(), bot.asBot());
        peer.beginRoundRun();

        RobotSandbox.get().punishSecurityViolation("Preventing test.Bot from access: x.");
        bot.clear();
        peer.setMove(100);
        assertNull(peer.setFire(3.0), "a disabled robot cannot fire");
        peer.execute();

        assertTrue(peer.isDisabled());
        List<String> calls = bot.calls().stream().map(Object::toString).collect(Collectors.toList());
        int go = calls.indexOf("go[]");
        assertTrue(go > 0, calls.toString());
        assertTrue(calls.subList(0, go).containsAll(List.of(
                "setForward[0.0]", "setTurnRight[0.0]", "setTurnGunRight[0.0]", "setTurnRadarRight[0.0]")), calls.toString());
        assertTrue(calls.lastIndexOf("setForward[0.0]") > calls.indexOf("setForward[100.0]"),
                "the movement is cleared after the robot set it: " + calls);
        assertFalse(calls.stream().anyMatch(call -> call.startsWith("setFire")), calls.toString());

        peer.beginRoundRun();
        assertFalse(peer.isDisabled(), "Classic drains the energy once, so the next round starts normally");
    }

    @Test
    @DisplayName("SBX-003 negative: a robot without a violation moves and fires as it asks")
    void testSBX003_UnitNegative_ARobotWithoutAViolationActsAsItAsks() {
        RecordingBot bot = RecordingBot.create().returning("setFire", true);
        BotPeer peer = new BotPeer(new StubRobot(), bot.asBot());
        peer.beginRoundRun();
        bot.clear();

        peer.setMove(100);
        assertNotNull(peer.setFire(3.0));
        peer.execute();

        assertFalse(peer.isDisabled());
        List<String> calls = bot.calls().stream().map(Object::toString).collect(Collectors.toList());
        assertFalse(calls.contains("setForward[0.0]"), calls.toString());
        assertTrue(calls.contains("setFire[3.0]"), calls.toString());
    }

    @Test
    @DisplayName("SBX-001 positive: a robot whose classes were refused stays in the battle, disabled every round")
    void testSBX001_UnitPositive_ARefusedRobotIsDisabledEveryRound() {
        RecordingBot bot = RecordingBot.create();
        BotPeer peer = new BotPeer(new DisabledRobot("UnderDog"), bot.asBot());

        peer.beginRoundRun();
        assertTrue(peer.isDisabled());
        peer.beginRoundRun();
        assertTrue(peer.isDisabled(), "every round");
        assertEquals("UnderDog", RobotName.getName(), "the data directory keeps the refused robot's name");
    }
}
