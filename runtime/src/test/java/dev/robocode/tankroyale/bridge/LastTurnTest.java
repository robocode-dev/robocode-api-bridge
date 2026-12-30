package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.BulletState;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitBulletEvent;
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
        invoke("setMyId", Integer.class, 1);
        invoke("setRunning", boolean.class, true);
    }

    @Test
    @DisplayName("EVT-028 positive: the death comes after the turn's other events, whatever their priority")
    void testEVT028_UnitPositive_TheDeathComesLast() {
        always("own0", 0);

        turn(10, new DeathEvent(10), scan(10), crossed(10));

        assertEquals(List.of("crossed", "scan", "own0", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: a blocking call in the last turn brings the death, and no other event follows")
    void testEVT028_UnitPositive_ABlockingCallInTheLastTurnBringsTheDeath() {
        always("own5", 5);
        actions.put("crossed", () -> {
            peer.sendTurn(this::waitForATurnThatDoesNotCome);
            handled.add("crossed goes on");
        });

        turn(10, new DeathEvent(10), scan(10), crossed(10));

        assertEquals(List.of("crossed", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: a robot that is destroyed during a blocking call in a handler gets the hit first and dies at its next call")
    void testEVT028_UnitPositive_ADeathInsideAHandlerComesAtTheNextCall() {
        actions.put("scan", () -> {
            peer.sendTurn(() -> turn(11, new DeathEvent(11), crossed(11)));
            handled.add("scan goes on");
            peer.sendTurn(this::waitForATurnThatDoesNotCome);
        });

        turn(10, scan(10));
        invoke("dispatchEvents", int.class, 11); // what the Bot API hands over when the round has ended

        assertEquals(List.of("scan", "crossed", "scan goes on", "death@10"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: a robot that clears its events in its last turn still dies")
    void testEVT028_UnitPositive_ClearingTheEventsKeepsTheDeath() {
        actions.put("crossed", () -> peer.clearAllEvents());

        turn(10, new DeathEvent(10), scan(10), crossed(10));

        assertEquals(List.of("crossed", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: a robot that wins and is destroyed in one turn dies, also when onWin clears its events")
    void testEVT028_UnitPositive_ClearingTheEventsInOnWinKeepsTheDeath() {
        actions.put("win@9", () -> peer.clearAllEvents());

        turn(10, new DeathEvent(10), scan(10), new WonRoundEvent(10));

        assertEquals(List.of("win@9", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: a robot too slow for its last turn dies when the round ends its victory dance")
    void testEVT028_UnitPositive_AnInterruptedVictoryDanceKeepsTheDeath() {
        actions.put("win@9", this::waitForATurnThatDoesNotCome);

        turn(10, new DeathEvent(10), scan(10), new WonRoundEvent(10));

        assertEquals(List.of("win@9", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: the robot finds the death that waits on its event list")
    void testEVT028_UnitPositive_TheWaitingDeathIsListed() {
        List<String> listed = new ArrayList<>();
        actions.put("crossed", () -> peer.getAllEvents()
                .forEach(event -> listed.add(event.getClass().getSimpleName() + "@" + event.getTime())));

        turn(10, new DeathEvent(10), crossed(10));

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

        assertEquals(List.of("scan", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 negative: a robot that is not destroyed does not die, also when it makes blocking calls")
    void testEVT028_UnitNegative_ALivingRobotDoesNotDie() {
        actions.put("scan", () -> peer.sendTurn(() -> turn(11, crossed(11))));

        turn(10, scan(10));
        turn(12, scan(12));

        assertEquals(List.of("scan", "crossed", "scan"), handled);
    }

    @Test
    @DisplayName("EVT-028 negative: a dead robot dies once and is told nothing more, not even of a later turn")
    void testEVT028_UnitNegative_NothingFollowsTheDeath() {
        actions.put("death@9", () -> peer.sendTurn(this::waitForATurnThatDoesNotCome));

        turn(10, new DeathEvent(10), scan(10));
        turn(14, crossed(14));
        peer.dispatchRoundEnded(new RoundEndedEvent(1, 14, null));

        assertEquals(List.of("scan", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 negative: a later turn that comes before the robot has handled its last one is not told at all")
    void testEVT028_UnitNegative_ALaterTurnDoesNotComeBeforeTheDeath() {
        arrive(tick(10, new DeathEvent(10), scan(10)));
        arrive(tick(11, crossed(11)));

        invoke("dispatchEvents", int.class, 11);

        assertEquals(List.of("scan", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-028 positive: when nobody has energy left, the death comes last after the round")
    void testEVT028_UnitPositive_TheDeathOfASpentRobotComesLast() {
        TickEvent last = tick(10, 0, scan(10), crossed(10));
        arrive(last);
        peer.dispatchRoundEnded(new RoundEndedEvent(1, 10, null));
        handled.add("round ended");

        invoke("dispatchEvents", int.class, 10); // what the Bot API hands over when the round has ended

        assertEquals(List.of("round ended", "crossed", "scan", "death@9"), handled);
    }

    @Test
    @DisplayName("EVT-030 positive: a winner whose onWin waits for a turn gets no more events of its last turn")
    void testEVT030_UnitPositive_NothingFollowsAnInterruptedVictoryDance() {
        always("own5", 5);
        actions.put("win@9", this::waitForATurnThatDoesNotCome);

        turn(10, scan(10), crossed(10), new WonRoundEvent(10));

        assertEquals(List.of("win@9"), handled);
    }

    @Test
    @DisplayName("EVT-030 negative: a winner whose onWin makes no blocking call gets the other events after it")
    void testEVT030_UnitNegative_TheOtherEventsFollowAWinWithoutABlockingCall() {
        turn(10, scan(10), crossed(10), new WonRoundEvent(10));

        assertEquals(List.of("win@9", "crossed", "scan"), handled);
    }

    /** Ends a blocking call as the Bot API does when the round has ended. */
    private void waitForATurnThatDoesNotCome() {
        invoke("waitForNextTurn", int.class, 10);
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
        arrive(tick(turn, events));
        invoke("dispatchEvents", int.class, turn);
    }

    private void arrive(TickEvent tick) {
        invoke("addEventsFromTick", TickEvent.class, tick);
        invoke("setTickEvent", TickEvent.class, tick);
        peer.recordArrivedTick(tick);
    }

    private static TickEvent tick(int turn, BotEvent... events) {
        boolean dead = List.of(events).stream().map(Object::getClass).collect(Collectors.toList()).contains(DeathEvent.class);
        return tick(turn, dead ? -1 : 100, events);
    }

    private static TickEvent tick(int turn, double energy, BotEvent... events) {
        BotState state = new BotState(false, energy, 50, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                null, null, null, null, null, null, null, false);
        return new TickEvent(turn, 1, state, List.of(), List.of(events));
    }

    private static BotEvent scan(int turn) {
        return new ScannedBotEvent(turn, 1, 2, 90, 150, 360, 5, 6);
    }

    private static BotEvent crossed(int turn) {
        return new BulletHitBulletEvent(turn, new BulletState(3, 1, 1.5, 100, 200, 10, null),
                new BulletState(4, 2, 2.5, 101, 201, 190, null));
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
        public void onScannedBot(ScannedBotEvent event) {
            peer.dispatchScannedRobotEvent(event);
        }

        @Override
        public void onBulletHitBullet(BulletHitBulletEvent event) {
            peer.dispatchBulletHitBulletEvent(event);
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
        public void onScannedRobot(robocode.ScannedRobotEvent event) {
            handle("scan");
        }

        @Override
        public void onBulletHitBullet(robocode.BulletHitBulletEvent event) {
            handle("crossed");
        }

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
