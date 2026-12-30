package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.BotEvent;

/**
 * A custom event of the robot on the Bot API's event queue, at the priority of the robot's condition.
 * <p>
 * The Bot API gives a priority to a class of events, and all its custom events are of one class. Classic lets each
 * condition choose its own. So the bridge puts the robot's custom events on the queue as events of its own, with one
 * class for each priority (see {@link OwnEvents}). It is public only because those classes come from another loader.
 */
public abstract class OwnEvent extends BotEvent {

    private final robocode.Condition condition;

    protected OwnEvent(int turnNumber, robocode.Condition condition) {
        super(turnNumber);
        this.condition = condition;
    }

    final robocode.Condition getCondition() {
        return condition;
    }

    /** The event as the robot sees it. */
    final robocode.CustomEvent toRobocodeEvent() {
        var event = new robocode.CustomEvent(condition);
        event.setTime(IBotToRobotStatusMapper.toRobocodeTime(getTurnNumber()));
        return event;
    }
}
