package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BaseBot;
import dev.robocode.tankroyale.botapi.events.BotEvent;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Puts the robot's custom events on the Bot API's event queue, each at the priority of its condition, as Classic does.
 * The queue then orders them among the other events, also inside the handler of another event, and lets them interrupt
 * and be interrupted.
 */
final class OwnEvents {

    private static final int MAX_PRIORITY = 99;
    private static final int DEFAULT_PRIORITY = 80;

    private final BaseBot bot;
    private final Object queue;
    private final Method addEvent;
    private final Map<Class<?>, Object> handlers;
    private final Object handler;
    /** The event class of each priority the robot has used. */
    private final Map<Integer, Constructor<? extends OwnEvent>> classes = new HashMap<>();

    /**
     * @param handlers the queue's event handlers by event class
     * @param handler  the Bot API's event handler for every class of these events
     * @throws ReflectiveOperationException when a class of its own cannot be made, which shows here and not in a battle
     */
    OwnEvents(BaseBot bot, Object queue, Method addEvent, Map<Class<?>, Object> handlers, Object handler)
            throws ReflectiveOperationException {
        this.bot = bot;
        this.queue = queue;
        this.addEvent = addEvent;
        this.handlers = handlers;
        this.handler = handler;
        eventClass(DEFAULT_PRIORITY);
    }

    /** Queues the event of a condition that is true in the given turn. */
    void add(robocode.Condition condition, int turnNumber) {
        int priority = Math.max(0, Math.min(MAX_PRIORITY, condition.getPriority()));
        try {
            addEvent.invoke(queue, eventClass(priority).newInstance(turnNumber, condition));
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not queue a custom event", failure);
        }
    }

    @SuppressWarnings("unchecked")
    private Constructor<? extends OwnEvent> eventClass(int priority) throws ReflectiveOperationException {
        var known = classes.get(priority);
        if (known != null) return known;
        var eventClass = new OwnEventLoader().load();
        bot.setEventPriority((Class<BotEvent>) (Class<?>) eventClass, priority);
        handlers.put(eventClass, handler);
        Constructor<? extends OwnEvent> constructor = eventClass.getConstructor(int.class, robocode.Condition.class);
        classes.put(priority, constructor);
        return constructor;
    }

    /** Loads {@link OwnEventOfPriority} once more, as a class of its own. */
    private static final class OwnEventLoader extends ClassLoader {

        OwnEventLoader() {
            super(OwnEvent.class.getClassLoader());
        }

        Class<? extends OwnEvent> load() throws ClassNotFoundException {
            Class<?> original = OwnEventOfPriority.class;
            try (var in = original.getResourceAsStream(original.getSimpleName() + ".class")) {
                if (in == null) throw new ClassNotFoundException(original.getName());
                byte[] code = in.readAllBytes();
                return defineClass(original.getName(), code, 0, code.length).asSubclass(OwnEvent.class);
            } catch (IOException failure) {
                throw new ClassNotFoundException(original.getName(), failure);
            }
        }
    }
}
