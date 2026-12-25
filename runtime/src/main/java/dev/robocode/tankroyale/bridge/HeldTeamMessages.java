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

    /** A held message and the turns it is aged from and dated by. */
    static final class Held {
        final TeamMessageEvent event;
        /** The turn Classic would have queued it, which its age is measured from, or null before the robot executed. */
        Integer loadTurn;
        /** The turn it was dated by when it became due before the robot executed, or null. */
        Integer earlyTurn;
        /**
         * The turn its age is measured from instead of {@link #loadTurn}, once the robot has executed outside its
         * handlers while the bridge still held it; null before that.
         */
        Integer keptSince;
        /** For a message that was packed with others in one event, what tells its age; null for every other. */
        Batch batch;

        Held(TeamMessageEvent event) {
            this.event = event;
        }

        /** The turn the robot sees as the message's time, which never changes once set, or null before that. */
        Integer dateTurn() {
            return earlyTurn != null ? earlyTurn : loadTurn;
        }

        /**
         * Whether Classic would have discarded it.
         *
         * @param turn the turn of the robot's latest execution
         */
        boolean isAgedAt(int turn) {
            if (batch != null) return batch.isAged();
            if (loadTurn == null) return false;
            return turn >= (keptSince != null ? keptSince : loadTurn) + CLASSIC_EVENT_AGE;
        }
    }

    /**
     * The messages one teammate sent in one turn, which arrive packed in one event. While the handler of one of them
     * runs, the ones behind it wait, and each turn it sends makes them older. The bridge counts only those turns.
     * Classic's clock also counts the turns any other handler sends and the turns a handler is busy without sending
     * one, but the bridge runs other handlers at other moments than Classic does, so counting those could discard a
     * message Classic delivers, while leaving them out can only keep one longer. Nor does it count the turns of a
     * handler the robot has made interruptible: Classic would have restarted that handler with the next message,
     * which the bridge delivers when the handler ends instead.
     */
    static final class Batch {
        private int turnsSent;
        private boolean interruptible;

        /** The handler of one of the messages starts, which is not interruptible until the robot makes it so. */
        synchronized void handlerStarts() {
            interruptible = false;
        }

        synchronized void setInterruptible(boolean interruptible) {
            this.interruptible = interruptible;
        }

        synchronized void turnSent() {
            if (!interruptible) turnsSent++;
        }

        synchronized boolean isAged() {
            return turnsSent >= CLASSIC_EVENT_AGE;
        }
    }

    private final List<Held> undispatched = new ArrayList<>();
    /** How many times the messages have been forgotten, so that none is put back that was in reach of the last time. */
    private int clears;
    private int rounds;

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

    /**
     * Notes that the robot executes at {@code turn} outside every handler that keeps messages waiting. Classic has
     * delivered every message it had queued by then, so a loaded message the bridge still holds is one it had no way
     * to deliver: the Bot API's queue kept it for the robot's next execution. The turns since do not count against
     * it, unless the executions inside the handlers had already made it old.
     *
     * @param lastTurn the turn of the robot's execution before this one
     */
    synchronized void keepLoaded(int lastTurn, int turn) {
        for (Held held : undispatched) {
            if (held.loadTurn != null && !held.isAgedAt(lastTurn)) held.keptSince = turn;
        }
    }

    /** Ticks off a message the Bot API dispatched through its event queue. */
    synchronized void markDispatched(TeamMessageEvent event) {
        undispatched.removeIf(held -> held.event == event);
    }

    /** Forgets every message, because a new round starts. */
    synchronized void startRound() {
        clear();
        rounds++;
    }

    /** Counts the rounds started, so that a handler that outlives its round can be told apart. */
    synchronized int rounds() {
        return rounds;
    }

    /** Counts how often the messages have been forgotten, for {@link #holdFirst}. */
    synchronized int clears() {
        return clears;
    }

    /**
     * Holds the messages that were packed behind the first in one event, before every other message. The Bot API's
     * queue does not have them, so each is listed, aged and taken as a message the queue dropped.
     *
     * @param loadTurn    the turn Classic would have queued them, or null when the robot has not executed since
     * @param earlyTurn   the turn to date them by instead, or null
     * @param batch       what tells their age
     * @param clearsAtDue {@link #clears()} when the packed event was due. Nothing is held when the messages have been
     *                    forgotten since, because the robot cleared its events or a round started
     */
    synchronized void holdFirst(List<TeamMessageEvent> messages, Integer loadTurn, Integer earlyTurn, Batch batch,
                                int clearsAtDue) {
        if (clears != clearsAtDue) return;
        List<Held> rest = new ArrayList<>();
        for (TeamMessageEvent message : messages) {
            Held held = new Held(message);
            held.loadTurn = loadTurn;
            held.earlyTurn = earlyTurn;
            held.batch = batch;
            rest.add(held);
        }
        undispatched.addAll(0, rest);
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
        return takeNextDropped(readQueue, turn, turn);
    }

    /**
     * As {@link #takeNextDropped(Supplier, int)}, before an event the Bot API is dispatching now: takes
     * messages that arrived by turn {@code arrivedBy}, even though the robot has not executed since. Classic
     * loads every message that arrived since the robot's last execution in one step at its next execution and
     * delivers them in order, but the Bot API's dispatch loop carries on with later turns while the robot is
     * still in the handler where it stalled (AN-738, AN-741).
     *
     * <p>All those messages are dated {@code arrivedBy} before the first is taken, so the ones still held are
     * listed as pending meanwhile. Classic would date them at the robot's next execution, which comes no
     * earlier, so this dates them no later than Classic does, and typically earlier (the deviation register's
     * {@code recovered-team-message-dated-by-dispatched-message}). The date does not start their ageing, which
     * keeps measuring the robot's own clock, {@code turn}: they age from its next execution, as in Classic.
     *
     * @param arrivedBy the latest turn a message may have arrived in to be taken. One that arrived later waits,
     *                  even one the robot's execution has already loaded (AN-739)
     */
    synchronized Held takeNextDropped(Supplier<? extends Collection<? extends BotEvent>> readQueue, int turn,
                                      int arrivedBy) {
        if (undispatched.isEmpty()) return null;
        Set<BotEvent> stillQueued = identitySet(readQueue.get());
        for (Held held : undispatched) {
            int arrived = held.event.getTurnNumber();
            // Also one still queued, because the queue can drop it while an earlier message is handled.
            if (held.dateTurn() == null && arrived > turn && arrived <= arrivedBy) held.earlyTurn = arrivedBy;
        }
        for (Iterator<Held> iterator = undispatched.iterator(); iterator.hasNext(); ) {
            Held held = iterator.next();
            if (stillQueued.contains(held.event)) continue;
            if (held.isAgedAt(turn)) {
                iterator.remove();
                continue;
            }
            if (held.event.getTurnNumber() > arrivedBy) continue;
            if (held.dateTurn() == null) held.loadTurn = turn;
            iterator.remove();
            return held;
        }
        return null;
    }

    /**
     * The dropped messages Classic would list as pending at {@code turn}: queued by Classic, that
     * is loaded, or dated because they are being delivered now, and not yet aged. They stay held for delivery.
     */
    synchronized List<Held> peekDropped(Supplier<? extends Collection<? extends BotEvent>> readQueue, int turn) {
        if (undispatched.isEmpty()) return List.of();
        Set<BotEvent> stillQueued = identitySet(readQueue.get());
        List<Held> dropped = new ArrayList<>();
        for (Held held : undispatched) {
            if (stillQueued.contains(held.event)) continue;
            if (held.loadTurn == null && held.event.getTurnNumber() <= turn) held.loadTurn = turn;
            if (held.dateTurn() != null && !held.isAgedAt(turn)) dropped.add(held);
        }
        return dropped;
    }

    /** Forgets every message, as when the robot clears its events or a round starts. */
    synchronized void clear() {
        clears++;
        undispatched.clear();
    }

    private static Set<BotEvent> identitySet(Collection<? extends BotEvent> events) {
        Set<BotEvent> set = Collections.newSetFromMap(new IdentityHashMap<>());
        set.addAll(events);
        return set;
    }
}
