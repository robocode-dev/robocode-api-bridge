package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.IBot;
import dev.robocode.tankroyale.botapi.events.*;
import robocode.Event;
import robocode.RobotStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

final class AllEventsMapper {

    public static List<Event> map(List<BotEvent> botEvents, IBot bot, RobotStatus robotStatus, ArrivedStates states) {
        if (botEvents == null) return new Vector<>();

        var events = new ArrayList<Event>();

        botEvents.forEach(botEvent -> {
            if (botEvent instanceof TeamMessageEvent) {
                events.addAll(MessageEventMapper.map((TeamMessageEvent) botEvent, bot));
                return;
            }

            Event event = null;
            if (botEvent instanceof WonRoundEvent) {
                event = new robocode.WinEvent();
                event.setTime(IBotToRobotStatusMapper.toRobocodeTime(botEvent.getTurnNumber()));
            } else if (botEvent instanceof SkippedTurnEvent) {
                event = new robocode.SkippedTurnEvent(botEvent.getTurnNumber());
                event.setTime(IBotToRobotStatusMapper.toRobocodeTime(botEvent.getTurnNumber()));
            } else if (botEvent instanceof TickEvent) {
                // A first tick can be queued before BotPeer dispatches its onStatus callback.
                // Classic still exposes that tick through getAllEvents(), so build the same
                // snapshot used by the peer getters instead of dereferencing a null callback
                // snapshot (AN-014).
                var status = robotStatus != null ? robotStatus : IBotToRobotStatusMapper.map(bot);
                event = StatusEventMapper.map(status);
            } else if (botEvent instanceof DeathEvent || botEvent instanceof OwnDeathEvent) {
                event = new robocode.DeathEvent();
                event.setTime(IBotToRobotStatusMapper.toRobocodeTime(botEvent.getTurnNumber()));
            } else if (botEvent instanceof OwnEvent) {
                event = ((OwnEvent) botEvent).getRobocodeEvent();
            } else if (botEvent instanceof CustomEvent) {
                event = CustomEventMapper.map((CustomEvent) botEvent);
            } else if (botEvent instanceof BulletHitWallEvent) {
                event = BulletMissedEventMapper.map((BulletHitWallEvent) botEvent, bot);
            } else if (botEvent instanceof BulletHitBulletEvent) {
                event = BulletHitBulletEventMapper.map((BulletHitBulletEvent) botEvent, bot);
            } else if (botEvent instanceof BulletHitBotEvent) {
                event = BulletHitEventMapper.map((BulletHitBotEvent) botEvent, bot);
            } else if (botEvent instanceof HitByBulletEvent) {
                event = HitByBulletEventMapper.map((HitByBulletEvent) botEvent, bot, states);
            } else if (botEvent instanceof HitWallEvent) {
                event = HitWallEventMapper.map((HitWallEvent) botEvent, bot, states);
            } else if (botEvent instanceof HitBotEvent) {
                event = HitRobotEventMapper.map((HitBotEvent) botEvent, bot, states);
            } else if (botEvent instanceof ScannedBotEvent) {
                event = ScannedRobotEventMapper.map((ScannedBotEvent) botEvent, bot, states);
            } else if (botEvent instanceof BotDeathEvent) {
                event = RobotDeathEventMapper.map((BotDeathEvent) botEvent, bot);
            }
            if (event != null) {
                events.add(event);
            }
        });
        return events;
    }
}
