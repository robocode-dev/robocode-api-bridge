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

    private final robocode.CustomEvent robocodeEvent;
    private final Thread thread = Thread.currentThread();

    protected OwnEvent(int turnNumber, robocode.Condition condition) {
        super(turnNumber);
        robocodeEvent = new robocode.CustomEvent(condition);
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(turnNumber));
    }

    /** The event as the robot sees it, with the priority its condition had when it was true. */
    final robocode.CustomEvent getRobocodeEvent() {
        return robocodeEvent;
    }

    /** Whether the calling thread is the one that tested the condition, which is the robot's own in its round. */
    final boolean isQueuedByThisThread() {
        return Thread.currentThread() == thread;
    }
}
