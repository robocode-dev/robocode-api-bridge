package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.TeamMessageEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Team messages that arrived with a tick and that the Bot API has not dispatched yet.
 *
 * <p>Classic Robocode keeps a robot's team messages aside until the robot next executes, however
 * many turns it skipped, and only then queues them, stamped with that turn; like any event, a
 * queued message is discarded two turns later if it is still undelivered. The Tank Royale Bot API
 * instead queues a message on arrival and discards it two turns after that, so a robot that stalls
 * for three turns or more loses it (AN-725). The bridge records every message when its tick
 * arrives, ticks it off when the Bot API dispatches it, notes the turn at which Classic would have
 * queued it, and takes back the ones the Bot API's queue no longer holds while Classic would still
 * deliver them, so the peer can deliver them itself.
 *
 * <p>The Bot API adds a tick's events to its queue on its socket thread before it announces the
 * tick, while the robot's thread can dispatch or clear them in between. A message is therefore
 * recorded only if the queue still holds it when the tick is announced: one that is already gone
 * was dispatched or cleared by the robot, and must never be delivered by the bridge.
 */
final class HeldTeamMessages {

    /** How many turns Classic keeps a queued event before discarding it undelivered. */
    static final int CLASSIC_EVENT_AGE = 2;

    /** A held message and the turn Classic would have queued it, or null before the robot executed. */
    static final class Held {
        final TeamMessageEvent event;
        Integer loadTurn;

        Held(TeamMessageEvent event) {
            this.event = event;
        }

        boolean isAgedAt(int turn) {
            return loadTurn != null && turn >= loadTurn + CLASSIC_EVENT_AGE;
        }
    }

    private final List<Held> undispatched = new ArrayList<>();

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
            if (stillQueued.contains(event)) undispatched.add(new Held((TeamMessageEvent) event));
        }
    }

    /**
     * Notes that the robot executes at {@code turn}, the tick whose events the Bot API is about to
     * dispatch: every message that arrived by that tick and has no load turn yet is one Classic now
     * queues, stamped {@code turn}. A message from a later tick, which arrives while the robot is
     * still busy with this one, waits for a later execution.
     */
    synchronized void markLoaded(int turn) {
        for (Held held : undispatched) {
            if (held.loadTurn == null && held.event.getTurnNumber() <= turn) held.loadTurn = turn;
        }
    }

    /** Ticks off a message the Bot API dispatched through its event queue. */
    synchronized void markDispatched(TeamMessageEvent event) {
        undispatched.removeIf(held -> held.event == event);
    }

    /**
     * Takes the oldest message that is no longer in the Bot API's queue and that Classic would
     * deliver when the robot's own turn is {@code turn}, or returns null. Messages Classic would have discarded by then are
     * forgotten. The queue only loses events, never regains them, so a message missing from it
     * was dropped and will never be dispatched by the Bot API.
     *
     * @param readQueue reads the Bot API's queued events without removing any, so that the read
     *                  itself never discards an event the Bot API was still going to dispatch
     */
    synchronized Held takeNextDropped(Supplier<? extends Collection<? extends BotEvent>> readQueue, int turn) {
        return takeNextDropped(readQueue, turn, Integer.MIN_VALUE);
    }

    /**
     * As {@link #takeNextDropped(Supplier, int)}, for a team message the Bot API is dispatching now,
     * whose turn is {@code dispatchedTurn}. Classic loads every message that arrived since the robot's
     * last execution in one step at its next execution and delivers them in order, but the Bot API's
     * dispatch loop reaches its newest messages first while the robot is still in the handler where it
     * stalled. A held message that arrived at {@code dispatchedTurn} or earlier is therefore taken back
     * even though the robot has not executed since. One that arrived since the robot's last execution
     * is stamped with {@code dispatchedTurn}, the turn the dispatched message carries. Classic would
     * date it at the robot's next execution, which comes no earlier, so this dates it no later than
     * Classic does, and typically earlier (the deviation register's {@code recovered-team-message-dated-by-dispatched-message});
     * {@code dispatchedTurn} is the latest date that keeps it no later than the dispatched message's.
     * A message that arrived later waits until the dispatched message has been delivered, even one the
     * robot's execution has already loaded. Ageing keeps measuring the robot's own clock, {@code turn}.
     */
    synchronized Held takeNextDropped(Supplier<? extends Collection<? extends BotEvent>> readQueue, int turn,
                                      int dispatchedTurn) {
        if (undispatched.isEmpty()) return null;
        Set<BotEvent> stillQueued = identitySet(readQueue.get());
        for (Iterator<Held> iterator = undispatched.iterator(); iterator.hasNext(); ) {
            Held held = iterator.next();
            if (stillQueued.contains(held.event)) continue;
            if (held.isAgedAt(turn)) {
                iterator.remove();
                continue;
            }
            // A message newer than the one the Bot API is dispatching comes after it, even when the
            // robot has executed since both arrived and the queue dropped the newer one meanwhile (AN-739).
            if (held.event.getTurnNumber() > dispatchedTurn && dispatchedTurn != Integer.MIN_VALUE) continue;
            if (held.loadTurn == null) {
                // Not yet stamped by an execution. One from this tick or earlier Classic queues at
                // this turn, so it is stamped with the robot's turn. One from a later tick Classic has
                // not queued yet: it waits, unless the Bot API is dispatching a message of its turn or
                // newer, which it must not overtake, and then it is stamped with dispatchedTurn.
                if (held.event.getTurnNumber() > Math.max(turn, dispatchedTurn)) continue;
                held.loadTurn = held.event.getTurnNumber() > turn ? dispatchedTurn : turn;
            }
            iterator.remove();
            return held;
        }
        return null;
    }

    /**
     * The dropped messages Classic would list as pending at {@code turn}: queued by Classic, that
     * is loaded, and not yet aged. They stay held for delivery.
     */
    synchronized List<Held> peekDropped(Supplier<? extends Collection<? extends BotEvent>> readQueue, int turn) {
        if (undispatched.isEmpty()) return List.of();
        Set<BotEvent> stillQueued = identitySet(readQueue.get());
        List<Held> dropped = new ArrayList<>();
        for (Held held : undispatched) {
            if (stillQueued.contains(held.event)) continue;
            if (held.loadTurn == null && held.event.getTurnNumber() <= turn) held.loadTurn = turn;
            if (held.loadTurn != null && !held.isAgedAt(turn)) dropped.add(held);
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
