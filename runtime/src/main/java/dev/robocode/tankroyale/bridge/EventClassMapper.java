package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.*;

import java.util.Map;
import java.util.Set;

final class EventClassMapper {

    /** The fixed priorities of Classic's system events, by simple class name. */
    static final Map<String, Integer> SYSTEM_EVENT_PRIORITIES = Map.of(
            "BattleEndedEvent", 100, "DeathEvent", -1, "RoundEndedEvent", 110, "SkippedTurnEvent", 100, "WinEvent", 100);

    /** Classic's default priorities of the events that never reach a robot here, by simple class name. */
    static final Map<String, Integer> UNUSED_EVENT_PRIORITIES = Map.ofEntries(
            Map.entry("PaintEvent", 5),
            Map.entry("KeyPressedEvent", 98), Map.entry("KeyReleasedEvent", 98), Map.entry("KeyTypedEvent", 98),
            Map.entry("MouseClickedEvent", 98), Map.entry("MouseDraggedEvent", 98), Map.entry("MouseEnteredEvent", 98),
            Map.entry("MouseExitedEvent", 98), Map.entry("MouseMovedEvent", 98), Map.entry("MousePressedEvent", 98),
            Map.entry("MouseReleasedEvent", 98), Map.entry("MouseWheelMovedEvent", 98));

    private static final Set<String> BOT_EVENTS = Set.of(
            "StatusEvent", "ScannedRobotEvent", "HitWallEvent", "BulletMissedEvent", "BulletHitEvent", "HitByBulletEvent",
            "BulletHitBulletEvent", "HitRobotEvent", "RobotDeathEvent", "CustomEvent", "MessageEvent");

    /** Classic takes the name of an event class with or without its package. */
    static String toSimpleName(String eventClass) {
        return eventClass.startsWith("robocode.") ? eventClass.substring("robocode.".length()) : eventClass;
    }

    /** Whether Classic knows an event class of this simple name. */
    static boolean isEventClass(String simpleName) {
        return BOT_EVENTS.contains(simpleName) || SYSTEM_EVENT_PRIORITIES.containsKey(simpleName)
                || UNUSED_EVENT_PRIORITIES.containsKey(simpleName);
    }

    public static Class<? extends BotEvent> toBotEventClass(String eventClass) {
        if (robocode.StatusEvent.class.getSimpleName().equals(eventClass)) {
            return TickEvent.class;
        }
        if (robocode.ScannedRobotEvent.class.getSimpleName().equals(eventClass)) {
            return ScannedBotEvent.class;
        }
        if (robocode.SkippedTurnEvent.class.getSimpleName().equals(eventClass)) {
            return SkippedTurnEvent.class;
        }
        if (robocode.HitWallEvent.class.getSimpleName().equals(eventClass)) {
            return HitWallEvent.class;
        }
        if (robocode.BulletMissedEvent.class.getSimpleName().equals(eventClass)) {
            return BulletHitWallEvent.class;
        }
        if (robocode.BulletHitEvent.class.getSimpleName().equals(eventClass)) {
            return BulletHitBotEvent.class;
        }
        if (robocode.HitByBulletEvent.class.getSimpleName().equals(eventClass)) {
            return HitByBulletEvent.class;
        }
        if (robocode.BulletHitBulletEvent.class.getSimpleName().equals(eventClass)) {
            return BulletHitBulletEvent.class;
        }
        if (robocode.HitRobotEvent.class.getSimpleName().equals(eventClass)) {
            return HitBotEvent.class;
        }
        if (robocode.RobotDeathEvent.class.getSimpleName().equals(eventClass)) {
            return BotDeathEvent.class;
        }
        if (robocode.DeathEvent.class.getSimpleName().equals(eventClass)) {
            return DeathEvent.class;
        }
        if (robocode.CustomEvent.class.getSimpleName().equals(eventClass)) {
            return CustomEvent.class;
        }
        if (robocode.WinEvent.class.getSimpleName().equals(eventClass)) {
            return WonRoundEvent.class;
        }
        if (robocode.MessageEvent.class.getSimpleName().equals(eventClass)) {
            return TeamMessageEvent.class;
        }
        throw new UnsupportedOperationException("Unsupported event class: " + eventClass);
    }
}
