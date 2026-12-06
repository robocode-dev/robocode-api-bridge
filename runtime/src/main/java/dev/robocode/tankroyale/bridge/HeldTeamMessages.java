package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.TeamMessageEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Team messages that arrived with a tick and that the Bot API has not dispatched yet.
 *
 * <p>Classic Robocode keeps a robot's team messages in the robot's own queue until the robot
 * next executes, however many turns it skipped. The Tank Royale Bot API instead puts them in its
 * event queue, which discards non-critical events more than two turns old, so a robot that stalls
 * for three turns or more loses them (AN-725). The bridge records every message when its tick
 * arrives, ticks it off when the Bot API dispatches it, and takes back the ones the queue no
 * longer holds, so the peer can deliver them itself.
 *
 * <p>The Bot API adds a tick's events to its queue on its socket thread before it announces the
 * tick, while the robot's thread can dispatch or clear them in between. A message is therefore
 * recorded only if the queue still holds it when the tick is announced: one that is already gone
 * was dispatched or cleared by the robot, and must never be delivered by the bridge.
 */
final class HeldTeamMessages {

    private final List<TeamMessageEvent> undispatched = new ArrayList<>();

    /**
     * Records the team messages of a tick that has just arrived, in their tick order, keeping
     * only those the Bot API's queue still holds.
     *
     * @param readQueue reads the Bot API's queued events without removing any
     */
    synchronized void recordArrived(Collection<? extends BotEvent> tickEvents,
                                    Supplier<? extends Collection<? extends BotEvent>> readQueue) {
        if (tickEvents == null) return;
        Set<BotEvent> stillQueued = null;
        for (BotEvent event : tickEvents) {
            if (!(event instanceof TeamMessageEvent)) continue;
            if (stillQueued == null) stillQueued = identitySet(readQueue.get());
            if (stillQueued.contains(event)) undispatched.add((TeamMessageEvent) event);
        }
    }

    /** Ticks off a message the Bot API dispatched through its event queue. */
    synchronized void markDispatched(TeamMessageEvent event) {
        for (int i = 0; i < undispatched.size(); i++) {
            if (undispatched.get(i) == event) {
                undispatched.remove(i);
                return;
            }
        }
    }

    /**
     * Takes the oldest recorded message that is no longer in the Bot API's queue, or returns null.
     * The queue only loses events, never regains them, so a message missing from it was dropped
     * and will never be dispatched by the Bot API.
     *
     * @param readQueue reads the Bot API's queued events without removing any, so that the read
     *                  itself never discards an event the Bot API was still going to dispatch
     */
    synchronized TeamMessageEvent takeNextDropped(Supplier<? extends Collection<? extends BotEvent>> readQueue) {
        List<TeamMessageEvent> dropped = peekDropped(readQueue);
        if (dropped.isEmpty()) return null;
        TeamMessageEvent next = dropped.get(0);
        markDispatched(next);
        return next;
    }

    /** The recorded messages the queue no longer holds, in arrival order, left in place. */
    synchronized List<TeamMessageEvent> peekDropped(Supplier<? extends Collection<? extends BotEvent>> readQueue) {
        if (undispatched.isEmpty()) return List.of();
        Set<BotEvent> stillQueued = identitySet(readQueue.get());
        List<TeamMessageEvent> dropped = new ArrayList<>();
        for (TeamMessageEvent event : undispatched) {
            if (!stillQueued.contains(event)) dropped.add(event);
        }
        return dropped;
    }

    /** Forgets every message, as when the robot clears its events or a round starts. */
    synchronized void clear() {
        undispatched.clear();
    }

    private static Set<BotEvent> identitySet(Collection<? extends BotEvent> events) {
        Set<BotEvent> set = Collections.newSetFromMap(new IdentityHashMap<>());
        set.addAll(events);
        return set;
    }
}
