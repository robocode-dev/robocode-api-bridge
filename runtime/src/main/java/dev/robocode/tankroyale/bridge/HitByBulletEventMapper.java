package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.IBot;
import dev.robocode.tankroyale.botapi.events.HitByBulletEvent;

import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeBearingRad;
import static robocode.util.Utils.normalRelativeAngleDegrees;

final class HitByBulletEventMapper {

    public static robocode.HitByBulletEvent map(HitByBulletEvent hitByBulletEvent, IBot bot, ArrivedStates states) {
        if (hitByBulletEvent == null) return null;

        var victimName = TankRoyaleBotNameResolver.getNameOrAlias(bot, bot.getMyId());
        var bulletState = hitByBulletEvent.getBullet();

        var bearing = bearing(hitByBulletEvent, states);
        var bullet = BulletMapper.map(bulletState, victimName, bot);

        var event = new robocode.HitByBulletEvent(bearing, bullet);
        event.setTime(IBotToRobotStatusMapper.toRobocodeTime(hitByBulletEvent.getTurnNumber()));

        return event;
    }

    /**
     * Where the bullet came from, in radians. As Classic, by the bullet's direction and not its place, and against the
     * heading the robot had before the turn, because Classic moves the bullets before the robots.
     */
    static double bearing(HitByBulletEvent hitByBulletEvent, ArrivedStates states) {
        double cameFrom = hitByBulletEvent.getBullet().getDirection() + 180;
        return toRobocodeBearingRad(normalRelativeAngleDegrees(
                cameFrom - states.directionBefore(hitByBulletEvent.getTurnNumber())));
    }
}
