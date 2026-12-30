package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitWallEvent;
import dev.robocode.tankroyale.botapi.events.ScannedBotEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.Condition;
import robocode.CustomEvent;
import robocode.robotinterfaces.IAdvancedEvents;
import robocode.robotinterfaces.IAdvancedRobot;
import robocode.robotinterfaces.IBasicEvents;
import robocode.robotinterfaces.peer.IBasicRobotPeer;

import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Acceptance evidence for EVT-022: a custom event has the priority of its condition. The events go through the Bot API's
 * own queue, so these tests also fail when a Bot API upgrade no longer lets the bridge queue events of its own.
 */
class OwnEventsTest {

    private final List<String> handled = new ArrayList<>();
    /** What the robot does in the handler of an event, by the event's name; once each. */
    private final Map<String, Runnable> actions = new HashMap<>();
    private final List<CustomEvent> customEvents = new ArrayList<>();
    private QueueBot bot;
    private BotPeer peer;
    private Object internals;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        bot = new QueueBot();
        peer = new BotPeer(new EventRobot(), bot); // also gives every event class its default priority
        internals = BotApiTickHook.internals(bot);
        var queueField = internals.getClass().getDeclaredField("eventQueue");
        queueField.setAccessible(true);
        var clear = queueField.getType().getDeclaredMethod("clear"); // as the Bot API does when a round starts
        clear.setAccessible(true);
        clear.invoke(queueField.get(internals));
        invoke("setRunning", boolean.class, true);
    }

    @Test
    @DisplayName("EVT-022 positive: a turn's events come by priority, whatever order the conditions were added in")
    void testEVT022_UnitPositive_EventsComeByPriority() {
        for (int priority : new int[] {1, 99, 0, 50, 80, 11}) always("own" + priority, priority);

        turn(10, scan(10), missed(10));

        // By default a status has priority 99, a missed bullet 60 and a scan 10
        assertEquals(List.of("tick", "own99", "own80", "missed", "own50", "own11", "scan", "own1", "own0"), handled);
    }

    @Test
    @DisplayName("EVT-022 positive: custom events come by priority among events whose priorities the robot has changed")
    void testEVT022_UnitPositive_EventsComeByChangedPriorities() {
        always("own69", 69);
        always("own99", 99);
        always("own4", 4);
        peer.setEventPriority("ScannedRobotEvent", 90);
        peer.setEventPriority("BulletMissedEvent", 0);

        turn(10, missed(10), scan(10));

        assertEquals(List.of("tick", "own99", "scan", "own69", "own4", "missed"), handled);
    }

    @Test
    @DisplayName("EVT-022 positive: an engine event comes before a custom event of the same priority, and those in the order added")
    void testEVT022_UnitPositive_TheSamePriorityKeepsTheOrder() {
        always("first", 10);
        always("second", 10);

        turn(10, scan(10));

        assertEquals(List.of("tick", "scan", "first", "second"), handled);
    }

    @Test
    @DisplayName("EVT-022 positive: the priority is the one the condition has when it is true, from 0 to 99")
    void testEVT022_UnitPositive_ThePriorityIsReadWhenTheConditionIsTrue() {
        Condition changed = always("changed", 5);
        Condition low = always("low", 50);
        Condition high = always("high", 50);
        turn(10, scan(10));
        assertEquals(List.of("tick", "low", "high", "scan", "changed"), handled);

        handled.clear();
        customEvents.clear();
        changed.setPriority(30);
        low.setPriority(-7);
        high.setPriority(140);
        turn(11, scan(11));

        assertEquals(List.of("tick", "high", "changed", "scan", "low"), handled);
        assertEquals(List.of(99, 30, 0), priorities());
    }

    @Test
    @DisplayName("EVT-022 positive: a scan is handled inside a custom event of lower priority that makes a blocking call")
    void testEVT022_UnitPositive_AHigherEventComesInsideALowerCustomEvent() {
        always("own0", 0);
        actions.put("own0", () -> {
            turn(11, scan(11));
            handled.add("own0 goes on");
        });

        turn(10, scan(10));

        assertHandledFirst("tick", "scan", "own0", "tick", "scan", "own0 goes on");
    }

    @Test
    @DisplayName("EVT-022 negative: a custom event of lower priority waits for the handler of a higher one")
    void testEVT022_UnitNegative_ALowerCustomEventWaitsForAHigherHandler() {
        always("own5", 5);
        actions.put("scan", () -> {
            turn(11);
            handled.add("scan goes on");
        });

        turn(10, scan(10));

        assertHandledFirst("tick", "scan", "scan goes on", "own5");
    }

    @Test
    @DisplayName("EVT-022 positive: a custom event interrupts an interruptible handler of the same priority")
    void testEVT022_UnitPositive_ACustomEventInterruptsAnInterruptibleHandlerOfItsPriority() {
        Condition other = always("other", 40);
        boolean[] met = {false};
        peer.addCustomEvent(new Condition("restarts", 40) {
            @Override
            public boolean test() {
                return met[0];
            }
        });
        actions.put("other", () -> {
            peer.removeCustomEvent(other);
            met[0] = true;
            peer.setInterruptible(true);
            dispatch(tick(11)); // without a status, after which Bot APIs before 1.8.0 forget that the handler is interruptible
            handled.add("other goes on");
        });

        turn(10);
        turn(11);

        assertEquals(List.of("tick", "other", "tick", "restarts"), handled);
    }

    @Test
    @DisplayName("EVT-022 negative: a handler that is not interruptible goes on when an event of its priority comes")
    void testEVT022_UnitNegative_AHandlerThatIsNotInterruptibleGoesOn() {
        always("own40", 40);
        actions.put("own40", () -> {
            turn(11);
            handled.add("own40 goes on");
        });

        turn(10);

        assertHandledFirst("tick", "own40", "tick", "own40 goes on");
    }

    @Test
    @DisplayName("EVT-022 negative: setEventPriority for custom events does not move a condition's event")
    void testEVT022_UnitNegative_SetEventPriorityDoesNotChangeAConditionsPriority() {
        always("own80", 80);
        peer.setEventPriority("CustomEvent", 3);

        turn(10, scan(10));

        assertEquals(List.of("tick", "own80", "scan"), handled);
        assertEquals(3, peer.getEventPriority("CustomEvent"));
    }

    @Test
    @DisplayName("EVT-022 negative: a custom event left over when the round has ended is not handled by another thread")
    void testEVT022_UnitNegative_NoCustomEventIsHandledAfterTheRound() {
        always("own5", 5);
        actions.put("scan", () -> {
            // The Bot API's socket thread hands over what is left while the robot's thread is still in a handler
            Thread socket = new Thread(() -> {
                invoke("setRunning", boolean.class, false);
                resetPriorityOfHandler();
                invoke("dispatchEvents", int.class, 10);
            });
            socket.start();
            join(socket);
        });

        turn(10, scan(10));

        assertEquals(List.of("tick", "scan"), handled);
    }

    @Test
    @DisplayName("EVT-022 positive: the custom events of a turn are handled when the round ends meanwhile, as on Classic")
    void testEVT022_UnitPositive_CustomEventsOfTheLastTurnAreHandled() {
        always("own5", 5);
        actions.put("scan", () -> invoke("setRunning", boolean.class, false));

        turn(10, scan(10));

        assertEquals(List.of("tick", "scan", "own5"), handled);
    }

    @Test
    @DisplayName("EVT-022 positive: a condition added twice gives two events, and each removal takes one away")
    void testEVT022_UnitPositive_AConditionCanBeAddedTwice() {
        Condition condition = always("own5", 5);
        peer.addCustomEvent(condition);
        turn(10);
        assertEquals(List.of("tick", "own5", "own5"), handled);

        handled.clear();
        peer.removeCustomEvent(condition);
        turn(11);
        assertEquals(List.of("tick", "own5"), handled);

        handled.clear();
        peer.removeCustomEvent(condition);
        turn(12);
        assertEquals(List.of("tick"), handled);
    }

    @Test
    @DisplayName("EVT-022 negative: a priority changed while the event waits changes neither its place nor its own priority")
    void testEVT022_UnitNegative_ALaterPriorityDoesNotChangeAWaitingEvent() {
        Condition condition = always("own5", 5);
        always("own7", 7);
        actions.put("scan", () -> condition.setPriority(60));

        turn(10, scan(10));

        assertEquals(List.of("tick", "scan", "own7", "own5"), handled);
        assertEquals(List.of(7, 5), priorities());
    }

    @Test
    @DisplayName("EVT-022 positive: the robot finds a waiting custom event on its event list, with its own condition")
    void testEVT022_UnitPositive_AWaitingCustomEventIsListed() {
        Condition condition = always("own5", 5);
        List<CustomEvent> listed = new ArrayList<>();
        actions.put("scan", () -> peer.getAllEvents().stream().filter(event -> event instanceof CustomEvent)
                .forEach(event -> listed.add((CustomEvent) event)));

        turn(10, scan(10));

        assertEquals(1, listed.size());
        assertSame(condition, listed.get(0).getCondition());
        assertEquals(5, listed.get(0).getPriority());
        assertEquals(9, listed.get(0).getTime(), "Classic's time is one less than Tank Royale's turn");
    }

    /** The Bot API starts these events outside any handler from 1.8.0 on; before that the robot's thread has ended. */
    private void resetPriorityOfHandler() {
        try {
            var queueField = internals.getClass().getDeclaredField("eventQueue");
            queueField.setAccessible(true);
            var priority = queueField.getType().getDeclaredField("currentTopEventPriority");
            priority.setAccessible(true);
            priority.setInt(queueField.get(internals), Integer.MIN_VALUE);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void join(Thread thread) {
        try {
            thread.join();
        } catch (InterruptedException interrupted) {
            throw new AssertionError(interrupted);
        }
    }

    /** What is handled after these depends on whether the Bot API goes on with the newer turn's events at once. */
    private void assertHandledFirst(String... expected) {
        assertEquals(List.of(expected), handled.subList(0, Math.min(expected.length, handled.size())));
    }

    private List<Integer> priorities() {
        List<Integer> priorities = new ArrayList<>();
        customEvents.forEach(event -> priorities.add(event.getPriority()));
        return priorities;
    }

    private Condition always(String name, int priority) {
        Condition condition = new Condition(name, priority) {
            @Override
            public boolean test() {
                return true;
            }
        };
        peer.addCustomEvent(condition);
        return condition;
    }

    private void handle(String event) {
        handled.add(event);
        Runnable action = actions.remove(event);
        if (action != null) action.run();
    }

    /** What the Bot API does when the bot has sent its intent and the next tick comes. */
    private void turn(int turn, BotEvent... events) {
        TickEvent tick = tick(turn, events);
        invoke("addEventsFromTick", TickEvent.class, tick);
        dispatch(tick);
    }

    private void dispatch(TickEvent tick) {
        invoke("setTickEvent", TickEvent.class, tick);
        invoke("dispatchEvents", int.class, tick.getTurnNumber());
    }

    private static TickEvent tick(int turn, BotEvent... events) {
        BotState state = new BotState(false, 100, 50, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                null, null, null, null, null, null, null, false);
        return new TickEvent(turn, 1, state, List.of(), List.of(events));
    }

    private static BotEvent scan(int turn) {
        return new ScannedBotEvent(turn, 1, 2, 90, 150, 360, 5, 6);
    }

    private static BotEvent missed(int turn) {
        return new BulletHitWallEvent(turn, null);
    }

    /** Invokes the Bot API's method, and lets an interruption of a handler through as the Bot API itself does. */
    private void invoke(String name, Class<?> parameterType, Object argument) {
        try {
            var method = internals.getClass().getDeclaredMethod(name, parameterType);
            method.setAccessible(true);
            method.invoke(internals, argument);
        } catch (InvocationTargetException failure) {
            if (failure.getCause() instanceof Error) throw (Error) failure.getCause();
            throw new AssertionError(failure);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    /** A bot with the Bot API's real queue, which is never connected. */
    private final class QueueBot extends Bot {
        QueueBot() {
            super(BotInfo.builder().setName("queue").setVersion("1").addAuthor("test").build());
        }

        @Override
        public void onTick(TickEvent event) {
            handle("tick");
        }

        @Override
        public void onScannedBot(ScannedBotEvent event) {
            handle("scan");
        }

        @Override
        public void onBulletHitWall(BulletHitWallEvent event) {
            handle("missed");
        }

        @Override
        public void onCustomEvent(dev.robocode.tankroyale.botapi.events.CustomEvent event) {
            peer.dispatchCustomEvent(event);
        }
    }

    private final class EventRobot implements IAdvancedRobot {
        @Override
        public Runnable getRobotRunnable() {
            return null;
        }

        @Override
        public IBasicEvents getBasicEventListener() {
            return null;
        }

        @Override
        public IAdvancedEvents getAdvancedEventListener() {
            return (IAdvancedEvents) Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[] {IAdvancedEvents.class}, (proxy, method, args) -> {
                        if (method.getName().equals("onCustomEvent")) {
                            CustomEvent event = (CustomEvent) args[0];
                            customEvents.add(event);
                            handle(event.getCondition().getName());
                        }
                        return null;
                    });
        }

        @Override
        public void setPeer(IBasicRobotPeer peer) {
        }

        @Override
        public void setOut(PrintStream out) {
        }
    }
}
