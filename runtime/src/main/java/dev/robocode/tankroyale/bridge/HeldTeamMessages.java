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
 * <p>The Bot API dispatches on the robot's thread while ticks arrive on its socket thread, so a
 * message can be dispatched before its arrival is recorded; that order is remembered and the late
 * record ignored, so no message is delivered twice.
 */
final class HeldTeamMessages {

    private final List<TeamMessageEvent> undispatched = new ArrayList<>();
    private final Set<TeamMessageEvent> dispatchedBeforeRecorded =
            Collections.newSetFromMap(new IdentityHashMap<>());

    /** Records the team messages of a tick that has just arrived, in their tick order. */
    synchronized void recordArrived(Collection<? extends BotEvent> tickEvents) {
        if (tickEvents == null) return;
        for (BotEvent event : tickEvents) {
            if (event instanceof TeamMessageEvent && !dispatchedBeforeRecorded.remove(event)) {
                undispatched.add((TeamMessageEvent) event);
            }
        }
    }

    /** Ticks off a message the Bot API dispatched through its event queue. */
    synchronized void markDispatched(TeamMessageEvent event) {
        if (!removeSame(undispatched, event)) {
            dispatchedBeforeRecorded.add(event);
        }
    }

    /**
     * Takes, in arrival order, the recorded messages that are no longer in the Bot API's queue.
     * The queue only loses events, never regains them, so a message missing from it was dropped
     * and will never be dispatched by the Bot API.
     *
     * <p>The queue is read while arrivals are held back. A tick's messages enter the queue before
     * their arrival is recorded, so a message recorded after a separate, earlier read of the queue
     * would wrongly look dropped and be delivered twice.
     *
     * @param readQueue reads the Bot API's queued events without removing any, so that the read
     *                  itself never discards an event the Bot API was still going to dispatch
     */
    synchronized List<TeamMessageEvent> takeDropped(Supplier<? extends Collection<? extends BotEvent>> readQueue) {
        if (undispatched.isEmpty()) return List.of();
        Set<BotEvent> stillQueued = Collections.newSetFromMap(new IdentityHashMap<>());
        stillQueued.addAll(readQueue.get());
        List<TeamMessageEvent> dropped = new ArrayList<>();
        undispatched.removeIf(event -> {
            if (stillQueued.contains(event)) return false;
            dropped.add(event);
            return true;
        });
        return dropped;
    }

    /**
     * Forgets the messages not yet dispatched, as when the robot clears its events. The record of
     * messages dispatched before their arrival was recorded is kept, because such an arrival can
     * still be recorded after the clear, and must then be ignored rather than held.
     */
    synchronized void clearUndispatched() {
        undispatched.clear();
    }

    /** Forgets everything, as when a round starts and the Bot API has emptied its queue. */
    synchronized void clear() {
        undispatched.clear();
        dispatchedBeforeRecorded.clear();
    }

    private static boolean removeSame(List<TeamMessageEvent> events, TeamMessageEvent event) {
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i) == event) {
                events.remove(i);
                return true;
            }
        }
        return false;
    }
}
