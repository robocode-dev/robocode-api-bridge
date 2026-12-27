package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.BulletHitBotEvent;
import robocode.BulletHitEvent;

final class BulletHitEventMapper {

    public static BulletHitEvent map(BulletHitBotEvent bulletHitBotEvent) {
        return map(bulletHitBotEvent, null);
    }

    public static BulletHitEvent map(BulletHitBotEvent bulletHitBotEvent, Object bot) {
        if (bulletHitBotEvent == null) return null;

        var victimName = TankRoyaleBotNameResolver.getNameOrAlias(bot, bulletHitBotEvent.getVictimId());
        var bullet = BulletMapper.map(bulletHitBotEvent.getBullet(), victimName, bot);

        var event = new BulletHitEvent(victimName, IBotToRobotStatusMapper.toRobocodeEnergy(bulletHitBotEvent.getEnergy()), bullet);
        event.setTime(IBotToRobotStatusMapper.toRobocodeTime(bulletHitBotEvent.getTurnNumber()));

        return event;
    }
}
