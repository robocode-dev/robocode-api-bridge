package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.IBot;
import dev.robocode.tankroyale.botapi.events.ScannedBotEvent;
import robocode.ScannedRobotEvent;

import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeBearingRad;
import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeHeadingRad;

final class ScannedRobotEventMapper {

    public static ScannedRobotEvent map(ScannedBotEvent scannedBotEvent, IBot bot, ArrivedStates states) {
        if (scannedBotEvent == null) return null;

        var name = TankRoyaleBotNameResolver.getNameOrAlias(bot, scannedBotEvent.getScannedBotId());
        var energy = IBotToRobotStatusMapper.toRobocodeEnergy(scannedBotEvent.getEnergy());
        var x = scannedBotEvent.getX();
        var y = scannedBotEvent.getY();
        // From where the robot was when it scanned: it can handle the scan a turn or more late.
        var turn = scannedBotEvent.getTurnNumber();
        var bearing = toRobocodeBearingRad(states.bearingTo(turn, x, y));
        var distance = states.distanceTo(turn, x, y);
        var velocity = IBotToRobotStatusMapper.toRobocodeVelocity(scannedBotEvent.getSpeed(), scannedBotEvent.getEnergy());
        var heading = toRobocodeHeadingRad(scannedBotEvent.getDirection());

        // `isSentryRobot` is unsupported
        var event = new ScannedRobotEvent(name, energy, bearing, distance, heading, velocity, false);
        event.setTime(IBotToRobotStatusMapper.toRobocodeTime(scannedBotEvent.getTurnNumber()));

        return event;
    }
}
