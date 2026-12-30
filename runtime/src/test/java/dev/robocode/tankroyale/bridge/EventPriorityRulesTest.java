package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.ScannedBotEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.CustomEvent;
import robocode.WinEvent;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-024: setEventPriority and getEventPriority take what Classic's EventManager takes. */
class EventPriorityRulesTest {

    private final PrintStream systemOut = System.out;
    private final ByteArrayOutputStream printed = new ByteArrayOutputStream();
    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create();
        peer = new BotPeer(new StubRobot(), bot.asBot());
        bot.clear();
        System.setOut(new PrintStream(printed, true));
    }

    @AfterEach
    void tearDown() {
        System.setOut(systemOut);
    }

    @Test
    @DisplayName("EVT-024 positive: an event class can be named with or without its package")
    void testEVT024_UnitPositive_TakesTheNameWithOrWithoutThePackage() {
        for (String name : List.of("ScannedRobotEvent", "robocode.ScannedRobotEvent")) {
            bot.clear();
            peer.setEventPriority(name, 98);

            RecordingBot.Call call = bot.onlyCall("setEventPriority");
            assertEquals(ScannedBotEvent.class, call.args[0]);
            assertEquals(98, call.args[1]);
        }
        for (String name : List.of("PaintEvent", "robocode.PaintEvent")) {
            assertEquals(5, peer.getEventPriority(name));
        }
        assertEquals("", printed.toString());
    }

    @Test
    @DisplayName("EVT-024 negative: an event the robot has received, and a system event, keep their priority")
    void testEVT024_UnitNegative_AReceivedEventKeepsItsPriority() {
        CustomEvent event = new CustomEvent(null, 20);
        event.setPriority(30);
        assertEquals(30, event.getPriority());

        event.setTime(7);
        event.setPriority(40);
        assertEquals(30, event.getPriority());
        assertTrue(printed.toString().contains("SYSTEM: The priority of an event cannot be changed"), printed::toString);

        WinEvent win = new WinEvent();
        int priority = win.getPriority();
        win.setPriority(40);
        assertEquals(priority, win.getPriority());
    }

    @Test
    @DisplayName("EVT-024 positive: a priority outside 0 to 99 becomes the nearest one, and the robot is told")
    void testEVT024_UnitPositive_KeepsThePriorityWithinItsLimits() {
        peer.setEventPriority("HitWallEvent", 150);
        assertEquals(99, bot.onlyCall("setEventPriority").args[1]);
        assertTrue(printed.toString().contains("SYSTEM: Priority for robocode.HitWallEvent will be 99"), printed::toString);

        bot.clear();
        peer.setEventPriority("HitWallEvent", -1);
        assertEquals(0, bot.onlyCall("setEventPriority").args[1]);
    }

    @Test
    @DisplayName("EVT-024 negative: an unknown event class is reported and does not stop the robot")
    void testEVT024_UnitNegative_AnUnknownEventClassIsReported() {
        peer.setEventPriority("NoSuchEvent", 50);
        peer.setEventPriority(null, 50);

        assertFalse(bot.called("setEventPriority"), bot.names());
        assertTrue(printed.toString().contains("SYSTEM: Unknown event class: NoSuchEvent"), printed::toString);
        assertEquals(-1, peer.getEventPriority("NoSuchEvent"));
        assertEquals(-1, peer.getEventPriority(null));
    }

    @Test
    @DisplayName("EVT-024 negative: the priority of a system event stays as it is")
    void testEVT024_UnitNegative_ASystemEventKeepsItsPriority() {
        for (String name : List.of("WinEvent", "DeathEvent", "SkippedTurnEvent", "RoundEndedEvent", "BattleEndedEvent")) {
            peer.setEventPriority(name, 50);
        }

        assertFalse(bot.called("setEventPriority"), bot.names());
        assertTrue(printed.toString().contains("SYSTEM: You may not change the priority of a system event."), printed::toString);
        assertEquals(100, peer.getEventPriority("WinEvent"));
        assertEquals(-1, peer.getEventPriority("DeathEvent"));
        assertEquals(110, peer.getEventPriority("RoundEndedEvent"));
    }

    @Test
    @DisplayName("EVT-024 positive: the priority of an event that never comes here can still be set and read")
    void testEVT024_UnitPositive_RemembersThePriorityOfAnEventThatNeverComes() {
        assertEquals(5, peer.getEventPriority("PaintEvent"));
        assertEquals(98, peer.getEventPriority("KeyPressedEvent"));

        peer.setEventPriority("robocode.PaintEvent", 40);

        assertEquals(40, peer.getEventPriority("PaintEvent"));
        assertFalse(bot.called("setEventPriority"), bot.names());
    }
}
