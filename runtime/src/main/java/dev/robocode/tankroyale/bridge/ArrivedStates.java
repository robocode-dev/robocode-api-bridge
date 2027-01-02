package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.IBot;
import dev.robocode.tankroyale.botapi.events.TickEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static robocode.util.Utils.normalRelativeAngleDegrees;

/**
 * The robot's place, direction and speed in its latest turns. The bearings and distances in an event belong to the turn
 * of the event, while the bot's getters give the turn the robot is in, and a robot can handle an event a turn or more late.
 */
final class ArrivedStates {

    /** More turns than an event can wait for a robot. */
    private static final int KEPT_TURNS = 50;

    private final Map<Integer, BotState> states = new ConcurrentHashMap<>();
    private final IBot bot;

    ArrivedStates(IBot bot) {
        this.bot = bot;
    }

    /** Called on the Bot API's connection thread, before the robot can handle the tick. */
    void record(TickEvent tick) {
        if (tick.getBotState() == null) return;
        states.put(tick.getTurnNumber(), tick.getBotState());
        states.keySet().removeIf(turn -> turn <= tick.getTurnNumber() - KEPT_TURNS);
    }

    void clear() {
        states.clear();
    }

    double x(int turn) {
        var state = states.get(turn);
        return state == null ? bot.getX() : state.getX();
    }

    double y(int turn) {
        var state = states.get(turn);
        return state == null ? bot.getY() : state.getY();
    }

    double speed(int turn) {
        var state = states.get(turn);
        return state == null ? bot.getSpeed() : state.getSpeed();
    }

    /** The robot's direction at the end of the turn, in Tank Royale's degrees. */
    double direction(int turn) {
        var state = states.get(turn);
        return state == null ? bot.getDirection() : state.getDirection();
    }

    /** The bearing of a place from where the robot was at the end of the turn, in Tank Royale's degrees. */
    double bearingTo(int turn, double toX, double toY) {
        double directionTo = Math.toDegrees(Math.atan2(toY - y(turn), toX - x(turn)));
        return normalRelativeAngleDegrees(directionTo - direction(turn));
    }

    /** The distance to a place from where the robot was at the end of the turn. */
    double distanceTo(int turn, double toX, double toY) {
        return Math.hypot(toX - x(turn), toY - y(turn));
    }

    /** The robot's direction before it turned in the turn, in Tank Royale's degrees. */
    double directionBefore(int turn) {
        var state = states.get(turn - 1);
        return state == null ? direction(turn) : state.getDirection();
    }
}
