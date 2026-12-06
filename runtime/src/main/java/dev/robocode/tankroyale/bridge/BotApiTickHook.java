package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BaseBot;
import dev.robocode.tankroyale.botapi.events.TickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Consumer;

/**
 * Subscribes to the Bot API's internal notice that a tick has arrived, which it publishes on its
 * socket thread before the bot's own thread handles the tick.
 *
 * <p>The Bot API offers no public hook at that moment, and the bridge needs one to keep team
 * messages the Bot API's event queue would discard (see {@link HeldTeamMessages}). The path is
 * package-private in the Bot API the bridge embeds: {@code BaseBot.baseBotInternals}, its
 * {@code getInstantEventHandlers()}, their {@code onNextTurn} handler, and its
 * {@code subscribe(Consumer, int)}. {@code BotApiTickHookTest} fails when a Bot API upgrade
 * changes that path, and should the hook still fail at run time, the bridge warns once and runs
 * as before, without the protection.
 */
final class BotApiTickHook {

    /** Above the Bot API's own subscription, so the record is made before the bot's thread wakes. */
    static final int PRIORITY = 1000;

    private static volatile boolean warned;

    private BotApiTickHook() {
    }

    /** Subscribes {@code onTickArrived}; returns false, after one warning, when the Bot API does not allow it. */
    static boolean subscribe(BaseBot bot, Consumer<TickEvent> onTickArrived) {
        try {
            Object handler = onNextTurnHandler(bot);
            Method subscribe = handler.getClass().getDeclaredMethod("subscribe", Consumer.class, int.class);
            subscribe.setAccessible(true);
            subscribe.invoke(handler, onTickArrived, PRIORITY);
            return true;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            if (!warned) {
                warned = true;
                System.err.println("Robocode API bridge: team messages to a robot that falls several turns behind"
                        + " may be lost, because this Tank Royale Bot API has no tick hook: " + failure);
            }
            return false;
        }
    }

    /** The Bot API's {@code onNextTurn} handler of the bot; package access for the shape test. */
    static Object onNextTurnHandler(BaseBot bot) throws ReflectiveOperationException {
        Field internalsField = BaseBot.class.getDeclaredField("baseBotInternals");
        internalsField.setAccessible(true);
        Object internals = internalsField.get(bot);
        Method handlersGetter = internals.getClass().getDeclaredMethod("getInstantEventHandlers");
        handlersGetter.setAccessible(true);
        Object handlers = handlersGetter.invoke(internals);
        Field onNextTurn = handlers.getClass().getDeclaredField("onNextTurn");
        onNextTurn.setAccessible(true);
        return onNextTurn.get(handlers);
    }
}
