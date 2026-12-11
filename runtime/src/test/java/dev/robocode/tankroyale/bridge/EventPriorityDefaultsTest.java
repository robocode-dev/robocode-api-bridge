package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.HitBotEvent;
import dev.robocode.tankroyale.botapi.events.HitByBulletEvent;
import dev.robocode.tankroyale.botapi.events.HitWallEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for EVT-016: every event's default priority is the one Classic gives it.
 *
 * The expected values are read from Classic's published robot API at the pinned version, not
 * typed in here, because a table in the test would be a second copy that could carry the same
 * swap the bridge once had (AN-731).
 */
class EventPriorityDefaultsTest {

    @Test
    @DisplayName("EVT-016 positive: each event priority the bridge sets is Classic's default")
    void testEVT016_UnitPositive_SetsClassicDefaultPriorityForEveryMappedEvent() throws Exception {
        Map<Class<?>, Integer> bridge = bridgeDefaults();
        Map<String, Integer> classic = classicDefaults();

        List<String> problems = new ArrayList<>();
        int compared = 0;
        for (Map.Entry<String, Integer> entry : classic.entrySet()) {
            Class<? extends BotEvent> mapped;
            try {
                mapped = EventClassMapper.toBotEventClass(entry.getKey());
            } catch (UnsupportedOperationException noTankRoyaleCounterpart) {
                continue; // paint, key and mouse events: Tank Royale has none
            }
            if (mapped == null || !bridge.containsKey(mapped)) continue;
            compared++;
            int expected = entry.getValue();
            int actual = bridge.get(mapped);
            if (expected != actual) {
                problems.add(entry.getKey() + ": Classic " + expected + ", bridge " + actual);
            }
        }
        assertTrue(compared >= 8, "too few events compared to mean anything: " + compared);
        assertTrue(problems.isEmpty(), "priorities that differ from Classic: " + problems);
    }

    @Test
    @DisplayName("EVT-016 negative: a bullet hit is not handled before a wall or robot collision in the same turn")
    void testEVT016_UnitNegative_HitByBulletRanksBelowWallAndRobotCollisions() {
        Map<Class<?>, Integer> bridge = bridgeDefaults();

        int hitByBullet = bridge.get(HitByBulletEvent.class);
        assertFalse(hitByBullet >= bridge.get(HitWallEvent.class),
                "hit-by-bullet must rank below hit-wall, as Classic's 20 below 30: " + bridge);
        assertFalse(hitByBullet >= bridge.get(HitBotEvent.class),
                "hit-by-bullet must rank below hit-robot, as Classic's 20 below 40: " + bridge);
    }

    /** The priorities a new peer gives the Bot API, by Bot API event class; the last call wins. */
    private static Map<Class<?>, Integer> bridgeDefaults() {
        RecordingBot bot = RecordingBot.create();
        new BotPeer(new StubRobot(), bot.asBot());
        Map<Class<?>, Integer> priorities = new HashMap<>();
        for (RecordingBot.Call call : bot.calls()) {
            if (call.name.equals("setEventPriority")) {
                priorities.put((Class<?>) call.args[0], (Integer) call.args[1]);
            }
        }
        return priorities;
    }

    /** Each Classic event class's default priority, by simple name, from the pinned published API. */
    private static Map<String, Integer> classicDefaults() throws Exception {
        Path jar = ClassicApiReference.pinnedJar();
        Map<String, Integer> defaults = new HashMap<>();
        try (URLClassLoader loader = new URLClassLoader(new URL[] { jar.toUri().toURL() }, null)) {
            Class<?> event = Class.forName("robocode.Event", false, loader);
            for (Class<?> type : ClassicApiReference.robotFacingClasses(jar, loader)) {
                if (!event.isAssignableFrom(type) || type == event) continue;
                Field field;
                try {
                    field = type.getDeclaredField("DEFAULT_PRIORITY");
                } catch (NoSuchFieldException e) {
                    continue;
                }
                if (!Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                defaults.put(type.getSimpleName(), field.getInt(null));
            }
        }
        return defaults;
    }
}
