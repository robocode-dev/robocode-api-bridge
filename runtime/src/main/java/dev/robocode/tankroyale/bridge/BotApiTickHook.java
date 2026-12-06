package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BaseBot;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Subscribes to the Bot API's internal notice that a tick has arrived, which it publishes on its
 * socket thread before the bot's own thread handles the tick.
 *
 * <p>The Bot API offers no public hook at that moment, and the bridge needs one to keep team
 * messages the Bot API's event queue would discard (see {@link HeldTeamMessages}). The path is
 * package-private in the Bot API the bridge embeds: {@code BaseBot.baseBotInternals}, its
 * {@code getInstantEventHandlers()}, their {@code onNextTurn} handler, and its
 * {@code subscribe(Consumer, int)}.
 *
 * <p>To tell which messages the queue dropped, the bridge also reads the queue's event list,
 * {@code BaseBotInternals.eventQueue.events}, directly. The Bot API's public
 * {@code BaseBot.getEvents()} cannot serve: it first removes every old event against the newest
 * tick, so calling it from inside the Bot API's own dispatch loop would discard events that loop
 * was still going to deliver.
 *
 * <p>{@code HeldTeamMessagesTest.botApiStillOffersTheTickHook} and
 * {@code HeldTeamMessagesTest.botApiQueueCanBeReadWithoutAgingIt} fail when a Bot API upgrade
 * changes either path, and should the hook still fail at run time, the bridge warns once and runs
 * as before, without the protection.
 */
final class BotApiTickHook {

    /** Above the Bot API's own subscription, so the record is made before the bot's thread wakes. */
    static final int PRIORITY = 1000;

    private static volatile boolean warned;

    private BotApiTickHook() {
    }

    /**
     * Subscribes {@code onTickArrived} and returns a reader of the bot's queued events that never
     * removes any; returns null, after one warning, when the Bot API does not allow either.
     */
    static Supplier<List<BotEvent>> subscribe(BaseBot bot, Consumer<TickEvent> onTickArrived) {
        try {
            Supplier<List<BotEvent>> queueReader = queueReader(bot);
            Object handler = onNextTurnHandler(bot);
            Method subscribe = handler.getClass().getDeclaredMethod("subscribe", Consumer.class, int.class);
            subscribe.setAccessible(true);
            subscribe.invoke(handler, onTickArrived, PRIORITY);
            return queueReader;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            if (!warned) {
                warned = true;
                System.err.println("Robocode API bridge: team messages to a robot that falls several turns behind"
                        + " may be lost, because the bridge cannot reach this Tank Royale Bot API's tick notice or event queue: " + failure);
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
        Object internals = internals(bot);
        Field queueField = internals.getClass().getDeclaredField("eventQueue");
        queueField.setAccessible(true);
        Object queue = queueField.get(internals);
        Field eventsField = queue.getClass().getDeclaredField("events");
        eventsField.setAccessible(true);
        List<BotEvent> events = (List<BotEvent>) eventsField.get(queue);
        return () -> {
            synchronized (events) {
                return new ArrayList<>(events);
            }
        };
    }

    /** The Bot API's internal state object of the bot; package access for the shape test. */
    static Object internals(BaseBot bot) throws ReflectiveOperationException {
        Field internalsField = BaseBot.class.getDeclaredField("baseBotInternals");
        internalsField.setAccessible(true);
        return internalsField.get(bot);
    }

    /** The Bot API's {@code onNextTurn} handler of the bot; package access for the shape test. */
    static Object onNextTurnHandler(BaseBot bot) throws ReflectiveOperationException {
        Object internals = internals(bot);
        Method handlersGetter = internals.getClass().getDeclaredMethod("getInstantEventHandlers");
        handlersGetter.setAccessible(true);
        Object handlers = handlersGetter.invoke(internals);
        Field onNextTurn = handlers.getClass().getDeclaredField("onNextTurn");
        onNextTurn.setAccessible(true);
        return onNextTurn.get(handlers);
    }
}
