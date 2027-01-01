package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.IBot;
import dev.robocode.tankroyale.botapi.events.HitWallEvent;

import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeBearingRad;
import static robocode.util.Utils.normalRelativeAngleDegrees;

final class HitWallEventMapper {

    private static final double ROUNDING = 1e-6;

    public static robocode.HitWallEvent map(HitWallEvent hitWallEvent, IBot bot, ArrivedStates states) {
        if (hitWallEvent == null) return null;

        var event = new robocode.HitWallEvent(bearing(hitWallEvent, bot, states));
        event.setTime(IBotToRobotStatusMapper.toRobocodeTime(hitWallEvent.getTurnNumber()));

        return event;
    }

    /**
     * The bearing in radians of the wall the robot hit. As Classic, the top or the bottom wall when it ran into two walls
     * in the turn. A robot that drives along one wall into a corner runs into the other wall only.
     */
    static double bearing(HitWallEvent hitWallEvent, IBot bot, ArrivedStates states) {
        int turn = hitWallEvent.getTurnNumber();
        double x = states.x(turn);
        double y = states.y(turn);
        double toSide = Math.min(x, bot.getArenaWidth() - x);
        double toEnd = Math.min(y, bot.getArenaHeight() - y);
        double wall;
        boolean alongEnd = Math.abs(Math.sin(Math.toRadians(states.direction(turn)))) < ROUNDING;
        if (toEnd < toSide - ROUNDING || toEnd <= toSide + ROUNDING && !alongEnd) {
            wall = y > toEnd ? 90 : 270;
        } else {
            wall = x > toSide ? 0 : 180;
        }
        return toRobocodeBearingRad(normalRelativeAngleDegrees(wall - states.direction(turn)));
    }
}
