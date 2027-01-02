package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.IBot;
import dev.robocode.tankroyale.botapi.events.HitBotEvent;
import robocode.HitRobotEvent;

import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeBearingRad;

final class HitRobotEventMapper {

    public static HitRobotEvent map(HitBotEvent hitBotEvent, IBot bot, ArrivedStates states) {
        if (hitBotEvent == null) return null;

        var name = TankRoyaleBotNameResolver.getNameOrAlias(bot, hitBotEvent.getVictimId());
        var bearing = toRobocodeBearingRad(
                states.bearingTo(hitBotEvent.getTurnNumber(), hitBotEvent.getX(), hitBotEvent.getY()));

        var event = new HitRobotEvent(name, bearing, IBotToRobotStatusMapper.toRobocodeEnergy(hitBotEvent.getEnergy()), hitBotEvent.isRammed());
        event.setTime(IBotToRobotStatusMapper.toRobocodeTime(hitBotEvent.getTurnNumber()));

        return event;
    }
}
