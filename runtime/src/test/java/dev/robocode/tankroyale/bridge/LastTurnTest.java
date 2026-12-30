package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitWallEvent;
import dev.robocode.tankroyale.botapi.events.DeathEvent;
import dev.robocode.tankroyale.botapi.events.RoundEndedEvent;
import dev.robocode.tankroyale.botapi.events.ScannedBotEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import dev.robocode.tankroyale.botapi.events.WonRoundEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.AdvancedRobot;
import robocode.Condition;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Acceptance evidence for EVT-028 and EVT-030: a robot handles its death after the other events of its last turn, and a
 * winner that waits for a turn in onWin gets none of them, as on Classic. The events go through the Bot API's own queue,
 * which puts a death and a win ahead of the others.
 */
class LastTurnTest {

    private final List<String> handled = new ArrayList<>();
    /** What the robot does in the handler of an event, by the event's name; once each. */
    private final Map<String, Runnable> actions = new HashMap<>();
    private BotPeer peer;
    private Object internals;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        var bot = new QueueBot();
        peer = new BotPeer(new DyingRobot(), bot);
        internals = BotApiTickHook.internals(bot);
        var queueField = internals.getClass().getDeclaredField("eventQueue");
        queueField.setAccessible(true);
        var clear = queueField.getType().getDeclaredMethod("clear"); // as the Bot API does when a round starts
        clear.setAccessible(true);
        clear.invoke(queueField.get(internals));
        invoke("setRunning", boolean.class, true);
    }

    @Test
    @DisplayName("EVT-028 positive: the death comes after the turn's other events, whatever their priority")
    void testEVT028_UnitPositive_TheDeathComesLast() {
        always("own0", 0);

        turn(10, new DeathEvent(10), scan(10), missed(10));

        assertEquals(List.of("tick", "missed", "scan", "own0", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: a robot that makes a blocking call in its last turn dies at the call")
    void testEVT028_UnitPositive_ABlockingCallInTheLastTurnBringsTheDeath() {
        actions.put("missed", () -> {
            peer.sendTurn(() -> handled.add("waits"));
            handled.add("missed goes on");
        });

        turn(10, new DeathEvent(10), scan(10), missed(10));

        assertEquals(List.of("tick", "missed", "death@9", "waits"), handled.subList(0, 4));
        assertEquals(1, deaths());
    }

    @Test
    @DisplayName("EVT-028 positive: a robot that is destroyed during a blocking call in a handler dies at its next call")
    void testEVT028_UnitPositive_ADeathInsideAHandlerComesAtTheNextCall() {
        actions.put("scan", () -> {
            peer.sendTurn(() -> turn(11, new DeathEvent(11), missed(11)));
            handled.add("scan goes on");
            peer.sendTurn(() -> handled.add("waits"));
        });

        turn(10, scan(10));

        int goesOn = handled.indexOf("scan goes on");
        assertEquals(List.of("scan goes on", "death@10", "waits"), handled.subList(goesOn, goesOn + 3));
        assertEquals(1, deaths());
    }

    @Test
    @DisplayName("EVT-028 positive: a robot that clears its events in its last turn still dies")
    void testEVT028_UnitPositive_ClearingTheEventsKeepsTheDeath() {
        actions.put("missed", () -> peer.clearAllEvents());

        turn(10, new DeathEvent(10), scan(10), missed(10));

        assertEquals(List.of("tick", "missed", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: the robot finds the death that waits on its event list")
    void testEVT028_UnitPositive_TheWaitingDeathIsListed() {
        List<String> listed = new ArrayList<>();
        actions.put("missed", () -> peer.getAllEvents()
                .forEach(event -> listed.add(event.getClass().getSimpleName() + "@" + event.getTime())));

        turn(10, new DeathEvent(10), missed(10));

        assertEquals(List.of("DeathEvent@9"), listed);
    }

    @Test
    @DisplayName("EVT-028 positive: the death comes last when the Bot API hands over the last events after the round")
    void testEVT028_UnitPositive_TheDeathComesLastAfterTheRound() throws InterruptedException {
        TickEvent last = tick(10, new DeathEvent(10), scan(10));
        invoke("addEventsFromTick", TickEvent.class, last);
        invoke("setTickEvent", TickEvent.class, last);
        invoke("setRunning", boolean.class, false);

        Thread socket = new Thread(() -> invoke("dispatchEvents", int.class, 10));
        socket.start();
        socket.join();

        assertEquals(List.of("tick", "scan", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 negative: a robot that is not destroyed does not die, also when it makes blocking calls")
    void testEVT028_UnitNegative_ALivingRobotDoesNotDie() {
        actions.put("scan", () -> peer.sendTurn(() -> turn(11, missed(11))));

        turn(10, scan(10));
        turn(12, scan(12));

        assertEquals(0, deaths());
    }

    @Test
    @DisplayName("EVT-028 negative: a robot dies once, also when its onDeath makes a blocking call and the round ends")
    void testEVT028_UnitNegative_ARobotDiesOnce() {
        actions.put("death@9", () -> peer.sendTurn(() -> handled.add("waits")));

        turn(10, new DeathEvent(10), scan(10));
        peer.sendTurn(() -> turn(14, missed(14)));
        peer.dispatchRoundEnded(new RoundEndedEvent(1, 14, null));

        assertEquals(List.of("tick", "scan", "death@9", "waits"), handled.subList(0, 4));
        assertEquals(1, deaths());
    }

    @Test
    @DisplayName("EVT-030 positive: a winner whose onWin waits for a turn gets no more events of its last turn")
    void testEVT030_UnitPositive_NothingFollowsAnInterruptedVictoryDance() {
        always("own5", 5);
        actions.put("win@9", this::waitForATurnThatDoesNotCome);

        turn(10, scan(10), missed(10), new WonRoundEvent(10));

        assertEquals(List.of("win@9"), handled);
    }

    @Test
    @DisplayName("EVT-030 negative: a winner whose onWin makes no blocking call gets the other events after it")
    void testEVT030_UnitNegative_TheOtherEventsFollowAWinWithoutABlockingCall() {
        turn(10, scan(10), missed(10), new WonRoundEvent(10));

        assertEquals(List.of("win@9", "tick", "missed", "scan"), handled);
    }

    /** Ends a blocking call as the Bot API does when the round has ended. */
    private void waitForATurnThatDoesNotCome() {
        invoke("waitForNextTurn", int.class, 10);
    }

    private long deaths() {
        return handled.stream().filter(event -> event.startsWith("death")).count();
    }

    private void always(String name, int priority) {
        peer.addCustomEvent(new Condition(name, priority) {
            @Override
            public boolean test() {
                return true;
            }
        });
    }

    private void handle(String event) {
        handled.add(event);
        Runnable action = actions.remove(event);
        if (action != null) action.run();
    }

    /** What the Bot API does when the next tick comes. */
    private void turn(int turn, BotEvent... events) {
        TickEvent tick = tick(turn, events);
        invoke("addEventsFromTick", TickEvent.class, tick);
        invoke("setTickEvent", TickEvent.class, tick);
        peer.recordArrivedTick(tick);
        invoke("dispatchEvents", int.class, turn);
    }

    private static TickEvent tick(int turn, BotEvent... events) {
        boolean dead = List.of(events).stream().map(Object::getClass).collect(Collectors.toList()).contains(DeathEvent.class);
        BotState state = new BotState(false, dead ? -1 : 100, 50, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                null, null, null, null, null, null, null, false);
        return new TickEvent(turn, 1, state, List.of(), List.of(events));
    }

    private static BotEvent scan(int turn) {
        return new ScannedBotEvent(turn, 1, 2, 90, 150, 360, 5, 6);
    }

    private static BotEvent missed(int turn) {
        return new BulletHitWallEvent(turn, null);
    }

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
        public void onWonRound(WonRoundEvent event) {
            peer.dispatchWinEvent(event);
        }

        @Override
        public void onDeath(DeathEvent event) {
            peer.receiveDeathEvent(event);
        }
    }

    private final class DyingRobot extends AdvancedRobot {
        @Override
        public void onCustomEvent(robocode.CustomEvent event) {
            handle(event.getCondition().getName());
        }

        @Override
        public void onWin(robocode.WinEvent event) {
            handle("win@" + event.getTime());
        }

        @Override
        public void onDeath(robocode.DeathEvent event) {
            handle("death@" + event.getTime());
        }
    }
}
