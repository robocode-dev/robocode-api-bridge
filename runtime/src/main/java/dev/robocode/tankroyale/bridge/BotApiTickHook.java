package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BaseBot;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.BulletFiredEvent;
import dev.robocode.tankroyale.botapi.events.TeamMessageEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Reaches the Bot API internals the bridge needs to keep team messages the Bot API's event queue
 * would discard (see {@link HeldTeamMessages}), to know of a death as soon as it arrives, and to give each of the
 * robot's custom events its own priority (see {@link OwnEvents}), and to stop the robot's thread when a round ends. The
 * Bot API offers no public way to do any of it.
 *
 * <ul>
 *     <li>Its internal notice that a tick has arrived, published on its socket thread before the
 *     bot's own thread handles the tick: {@code BaseBot.baseBotInternals}, its
 *     {@code getInstantEventHandlers()}, their {@code onNextTurn} handler and its
 *     {@code subscribe(Consumer, int)}.</li>
 *     <li>The queue's event list, {@code BaseBotInternals.eventQueue.events}, read directly. The
 *     public {@code BaseBot.getEvents()} cannot serve: it first removes every old event against the
 *     newest tick, so calling it from inside the Bot API's own dispatch loop would discard events
 *     that loop was still going to deliver.</li>
 *     <li>The queue's current event and its priority, {@code EventQueue.currentTopEvent} and
 *     {@code currentTopEventPriority}, so that a message the bridge delivers itself runs as one the
 *     queue dispatched: no event of the same or lower priority is dispatched inside its handler,
 *     and an interruptible handler is interrupted as the queue would interrupt it.</li>
 *     <li>{@code BaseBotInternals.stopThread()}, to stop the robot's thread before its handlers for the end of a round
 *     and a battle. The Bot API calls it itself right after them.</li>
 *     <li>{@code BaseBotInternals.execute(int)} and {@code thread}, to take a turn in a handler without handing over
 *     waiting events first.</li>
 *     <li>The queue's {@code addEvent(BotEvent)} and its {@code botEventHandlers.eventHandlerMap}, to queue and handle
 *     events of a class the Bot API does not know.</li>
 * </ul>
 *
 * <p>The tests {@code HeldTeamMessagesTest.botApiStillOffersTheTickHook},
 * {@code botApiQueueCanBeReadWithoutAgingIt} and {@code botApiDispatchContextCanBeRaised}, {@code OwnEventsTest}, {@code HandlerTurnTest} and {@code RoundEndThreadTest} fail
 * when a Bot API upgrade changes any of these, and should they still fail at run time, the bridge
 * warns once and runs as before, without the protection.
 */
final class BotApiTickHook {

    /** Above the Bot API's own subscription, so the record is made before the bot's thread wakes. */
    static final int PRIORITY = 1000;

    private static volatile boolean warned;
    private static volatile boolean warnedOfOwnEvents;
    private static volatile boolean warnedOfStop;
    private static volatile boolean warnedOfHandlerTurns;

    private BotApiTickHook() {
    }

    /** What the bridge holds of the Bot API once the hook is in place. */
    static final class Access {
        final Supplier<List<BotEvent>> queuedEvents;
        final DispatchContext dispatchContext;

        Access(Supplier<List<BotEvent>> queuedEvents, DispatchContext dispatchContext) {
            this.queuedEvents = queuedEvents;
            this.dispatchContext = dispatchContext;
        }
    }

    /** The priority context in which the Bot API dispatches events. */
    interface DispatchContext {

        /** The priority of the event whose handler is running, or {@link Integer#MIN_VALUE} for none. */
        int currentPriority();

        /** Runs {@code handler} as the handler of {@code event}, dispatched at {@code priority}. */
        void runAs(BotEvent event, int priority, Runnable handler);
    }

    /**
     * Subscribes {@code onTickArrived} and returns the access the bridge needs; returns null, after
     * one warning, when the Bot API does not allow it.
     */
    static Access subscribe(BaseBot bot, Consumer<TickEvent> onTickArrived) {
        try {
            Supplier<List<BotEvent>> queueReader = queueReader(bot);
            DispatchContext dispatchContext = dispatchContext(bot);
            Object handler = onNextTurnHandler(bot);
            Method subscribe = handler.getClass().getDeclaredMethod("subscribe", Consumer.class, int.class);
            subscribe.setAccessible(true);
            subscribe.invoke(handler, onTickArrived, PRIORITY);
            return new Access(queueReader, dispatchContext);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            if (!warned) {
                warned = true;
                System.err.println("Robocode API bridge: team messages to a robot that falls several turns behind"
                        + " may be lost, and a robot in a team may count a dead teammate late, because the"
                        + " bridge cannot reach this Tank Royale Bot API's tick notice"
                        + " or event queue: " + failure);
            }
            return null;
        }
    }

    /**
     * Returns the way to queue the robot's custom events, each at its own priority, and its death, with
     * {@code onOwnEvent} as their handler. Returns null, after one warning, when the Bot API does not allow it.
     */
    static OwnEvents ownEvents(BaseBot bot, Consumer<BotEvent> onOwnEvent) {
        try {
            Object queue = eventQueue(bot);
            Method addEvent = queue.getClass().getDeclaredMethod("addEvent", BotEvent.class);
            addEvent.setAccessible(true);
            Object botEventHandlers = accessible(queue.getClass().getDeclaredField("botEventHandlers")).get(queue);
            @SuppressWarnings("unchecked")
            var handlers = (Map<Class<?>, Object>)
                    accessible(botEventHandlers.getClass().getDeclaredField("eventHandlerMap")).get(botEventHandlers);
            var eventHandler = Class.forName(queue.getClass().getPackageName() + ".EventHandler").getDeclaredConstructor();
            eventHandler.setAccessible(true);
            Object handler = eventHandler.newInstance();
            Method subscribe = handler.getClass().getDeclaredMethod("subscribe", Consumer.class);
            subscribe.setAccessible(true);
            subscribe.invoke(handler, onOwnEvent);
            return new OwnEvents(bot, queue, addEvent, handlers, handler);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            if (!warnedOfOwnEvents) {
                warnedOfOwnEvents = true;
                System.err.println("Robocode API bridge: a robot's custom events all have the same priority and its death"
                        + " comes before the other events of the turn, because the bridge cannot reach this Tank Royale Bot API's event queue: " + failure);
            }
            return null;
        }
    }

    /**
     * Returns the Bot API's own way to stop the robot's thread, which waits up to a second for it to finish. Returns one
     * that does nothing, after one warning, when the Bot API does not allow it.
     */
    static Runnable threadStopper(BaseBot bot) {
        try {
            Object internals = internals(bot);
            Method stopThread = internals.getClass().getDeclaredMethod("stopThread");
            stopThread.setAccessible(true);
            return () -> {
                try {
                    stopThread.invoke(internals);
                } catch (ReflectiveOperationException failure) {
                    throw new IllegalStateException("Could not stop the robot's thread", failure);
                }
            };
        } catch (ReflectiveOperationException | RuntimeException failure) {
            if (!warnedOfStop) {
                warnedOfStop = true;
                System.err.println("Robocode API bridge: a robot's onRoundEnded and onBattleEnded can run while its other code"
                        + " still runs, because the bridge cannot stop this Tank Royale Bot API's bot thread: " + failure);
            }
            return () -> { };
        }
    }

    /** Returns the way to take a turn for a running handler, or null, after one warning, when the Bot API does not allow it. */
    static HandlerTurns handlerTurns(BaseBot bot) {
        try {
            return new HandlerTurns(bot);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            if (!warnedOfHandlerTurns) {
                warnedOfHandlerTurns = true;
                System.err.println("Robocode API bridge: an event can interrupt a handler before its turn, and a robot can get"
                        + " events that are two turns old, because the bridge cannot reach this Tank Royale Bot API's turns: " + failure);
            }
            return null;
        }
    }

    /**
     * Reads a copy of the bot's queued events under the queue's own lock, without removing old
     * ones as {@code BaseBot.getEvents()} does; package access for the shape test.
     */
    @SuppressWarnings("unchecked")
    static Supplier<List<BotEvent>> queueReader(BaseBot bot) throws ReflectiveOperationException {
        Object queue = eventQueue(bot);
        List<BotEvent> events = (List<BotEvent>) accessible(queue.getClass().getDeclaredField("events")).get(queue);
        return () -> {
            synchronized (events) {
                return new ArrayList<>(events);
            }
        };
    }

    /** The bot's queue dispatch context; package access for the shape test. */
    static DispatchContext dispatchContext(BaseBot bot) throws ReflectiveOperationException {
        Object queue = eventQueue(bot);
        Field priority = accessible(queue.getClass().getDeclaredField("currentTopEventPriority"));
        Field topEvent = accessible(queue.getClass().getDeclaredField("currentTopEvent"));
        String internalPackage = queue.getClass().getPackageName();
        Class<?> interruption = Class.forName(internalPackage + ".EventInterruption");
        Method setInterruptible = interruption.getDeclaredMethod("setInterruptible", Class.class, boolean.class);
        setInterruptible.setAccessible(true);
        Class<?> interrupted = Class.forName(internalPackage + ".ThreadInterruptedException");
        return new QueueDispatchContext(queue, priority, topEvent, setInterruptible, interrupted);
    }

    /** The Bot API's {@code onNextTurn} handler of the bot; package access for the shape test. */
    static Object onNextTurnHandler(BaseBot bot) throws ReflectiveOperationException {
        Object internals = internals(bot);
        Method handlersGetter = internals.getClass().getDeclaredMethod("getInstantEventHandlers");
        handlersGetter.setAccessible(true);
        Object handlers = handlersGetter.invoke(internals);
        return accessible(handlers.getClass().getDeclaredField("onNextTurn")).get(handlers);
    }

    /** The Bot API's internal state object of the bot; package access for the shape test. */
    static Object internals(BaseBot bot) throws ReflectiveOperationException {
        return accessible(BaseBot.class.getDeclaredField("baseBotInternals")).get(bot);
    }

    /** Whether the Bot API has thrown the error to end a blocking call that has no turn to wait for. */
    static boolean isEndOfBlockingCall(Error error) {
        return error.getClass().getName().equals(BaseBot.class.getPackageName() + ".internal.ThreadInterruptedException");
    }

    private static Object eventQueue(BaseBot bot) throws ReflectiveOperationException {
        Object internals = internals(bot);
        return accessible(internals.getClass().getDeclaredField("eventQueue")).get(internals);
    }

    private static Field accessible(Field field) {
        field.setAccessible(true);
        return field;
    }

    /**
     * Mirrors what the Bot API's {@code EventQueue} does around each dispatch: it raises its current
     * priority to the event's, swallows the interruption of an interruptible handler, clears the
     * event's interruptible flag and restores the previous priority. It runs on whichever thread the
     * Bot API dispatches on: the bot's own thread, or the socket thread when the Bot API flushes a
     * round's last events, possibly while a stalled bot thread is still ending. That is the queue's
     * own threading for these fields, which the bridge inherits rather than changes.
     */
    private static final class QueueDispatchContext implements DispatchContext {
        private final Object queue;
        private final Field priority;
        private final Field topEvent;
        private final Method setInterruptible;
        private final Class<?> interrupted;

        QueueDispatchContext(Object queue, Field priority, Field topEvent, Method setInterruptible, Class<?> interrupted) {
            this.queue = queue;
            this.priority = priority;
            this.topEvent = topEvent;
            this.setInterruptible = setInterruptible;
            this.interrupted = interrupted;
        }

        @Override
        public int currentPriority() {
            try {
                return priority.getInt(queue);
            } catch (IllegalAccessException failure) {
                throw new IllegalStateException(failure);
            }
        }

        @Override
        public void runAs(BotEvent event, int eventPriority, Runnable handler) {
            try {
                int oldPriority = priority.getInt(queue);
                Object oldTopEvent = topEvent.get(queue);
                priority.setInt(queue, eventPriority);
                topEvent.set(queue, event);
                try {
                    handler.run();
                } catch (Error error) {
                    if (!interrupted.isInstance(error)) throw error;
                } finally {
                    setInterruptible.invoke(null, event.getClass(), false);
                    priority.setInt(queue, oldPriority);
                    topEvent.set(queue, oldTopEvent);
                }
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException(failure);
            }
        }
    }

    /** Takes a turn for the handler that is running, without handing over events before the turn. */
    static final class HandlerTurns {
        private final DispatchContext context;
        private final Object internals;
        private final List<BotEvent> events;
        private final Field thread;
        private final Method execute;

        @SuppressWarnings("unchecked")
        HandlerTurns(BaseBot bot) throws ReflectiveOperationException {
            context = dispatchContext(bot);
            internals = internals(bot);
            Object queue = eventQueue(bot);
            events = (List<BotEvent>) accessible(queue.getClass().getDeclaredField("events")).get(queue);
            thread = accessible(internals.getClass().getDeclaredField("thread"));
            execute = internals.getClass().getDeclaredMethod("execute", int.class);
            execute.setAccessible(true);
        }

        /** Whether one of the robot's handlers is running. */
        boolean isHandlerRunning() {
            return context.currentPriority() != Integer.MIN_VALUE;
        }

        /** Whether this is the robot's thread. The Bot API's {@code go()} ends a call on another one before it sends a turn. */
        boolean isRobotsThread() {
            try {
                return thread.get(internals) == Thread.currentThread();
            } catch (IllegalAccessException failure) {
                throw new IllegalStateException(failure);
            }
        }

        /** Takes the reports of the bullets the robot has fired out of the queue. */
        List<BulletFiredEvent> takeFiredBullets() {
            var fired = new ArrayList<BulletFiredEvent>();
            synchronized (events) {
                events.removeIf(event -> event instanceof BulletFiredEvent && fired.add((BulletFiredEvent) event));
            }
            return fired;
        }

        /**
         * Drops the events that are two turns old in the turn after the given one, except the critical ones and the team
         * messages, whose age {@link HeldTeamMessages} looks after. Returns what it has dropped.
         */
        List<BotEvent> dropOldEvents(int turn) {
            var dropped = new ArrayList<BotEvent>();
            synchronized (events) {
                events.removeIf(event -> event.getTurnNumber() < turn && !event.isCritical()
                        && !(event instanceof TeamMessageEvent) && dropped.add(event));
            }
            return dropped;
        }

        /** Ends the given turn and hands over the events of the next one. */
        void take(int turn) {
            try {
                execute.invoke(internals, turn);
            } catch (InvocationTargetException failure) {
                if (failure.getCause() instanceof Error) throw (Error) failure.getCause();
                if (failure.getCause() instanceof RuntimeException) throw (RuntimeException) failure.getCause();
                throw new IllegalStateException(failure.getCause());
            } catch (IllegalAccessException failure) {
                throw new IllegalStateException(failure);
            }
        }
    }

    /** A dispatch context for a stub bot in unit tests, which has no Bot API queue. */
    static final class LocalDispatchContext implements DispatchContext {
        private int priority = Integer.MIN_VALUE;

        @Override
        public int currentPriority() {
            return priority;
        }

        @Override
        public void runAs(BotEvent event, int eventPriority, Runnable handler) {
            int oldPriority = priority;
            priority = eventPriority;
            try {
                handler.run();
            } finally {
                priority = oldPriority;
            }
        }
    }
}
