package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.BotResults;
import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.events.GameEndedEvent;
import dev.robocode.tankroyale.botapi.events.RoundEndedEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import dev.robocode.tankroyale.botapi.events.WonRoundEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.AdvancedRobot;
import robocode.BattleEndedEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for EVT-031: the robot's code has stopped when it is told that the round or the battle has ended.
 * The robot's thread is the one the Bot API holds, and the Bot API's own code stops it.
 */
class RoundEndThreadTest {

    private final List<String> handled = new ArrayList<>();
    private final CountDownLatch working = new CountDownLatch(1);
    private BotPeer peer;
    private Object internals;
    private Thread robotThread;
    private volatile Runnable whenWon;
    private double energyAtRoundEnd;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        var bot = new Bot(BotInfo.builder().setName("end").setVersion("1").addAuthor("test").build()) { };
        peer = new BotPeer(new EndingRobot(), bot);
        internals = BotApiTickHook.internals(bot);
        invoke("setMyId", Integer.class, 1);
        BotState state = new BotState(false, 100, 50, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                null, null, null, null, null, null, null, false);
        invoke("setTickEvent", TickEvent.class, new TickEvent(10, 1, state, List.of(), List.of()));
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        if (robotThread != null) robotThread.join(5000);
    }

    @Test
    @DisplayName("EVT-031 positive: a robot at work in its last turn has finished when onRoundEnded is called")
    void testEVT031_UnitPositive_TheRobotHasStoppedWhenTheRoundEnds() throws Exception {
        startWork();

        peer.dispatchRoundEnded(new RoundEndedEvent(1, 10, null));

        assertEquals(List.of("work done", "round ended"), handled);
    }

    @Test
    @DisplayName("EVT-031 positive: a robot at work has finished when onBattleEnded is called")
    void testEVT031_UnitPositive_TheRobotHasStoppedWhenTheBattleEnds() throws Exception {
        startWork();

        peer.dispatchBattleEnded(gameEnded());

        assertEquals(List.of("work done", "battle ended"), handled);
    }

    @Test
    @DisplayName("EVT-031 positive: an endless loop that no error ends stops at once, and onRoundEnded reads the robot's energy")
    void testEVT031_UnitPositive_AnEndlessLoopEndsBeforeTheWait() throws Exception {
        start(() -> {
            peer.beginRoundThread();
            working.countDown();
            while (peer.getEnergy() >= 0) Thread.onSpinWait(); // what the wrapper makes of while (true)
            handle("loop left");
        });
        long start = System.nanoTime();

        peer.dispatchRoundEnded(new RoundEndedEvent(1, 10, null));

        assertEquals(List.of("loop left", "round ended"), handled);
        assertEquals(100, energyAtRoundEnd);
        assertTrue(System.nanoTime() - start < TimeUnit.MILLISECONDS.toNanos(900), "the bridge waited for the loop");
    }

    @Test
    @DisplayName("EVT-031 negative: a handler that still runs when the round has ended reads the robot's energy, not the end of its loop")
    void testEVT031_UnitNegative_AHandlerDoesNotReadTheEndOfTheLoop() throws Exception {
        double[] energy = new double[2];
        start(() -> {
            peer.beginRoundThread();
            working.countDown();
            while (peer.getEnergy() >= 0) Thread.onSpinWait();
            whenWon = () -> energy[0] = peer.getEnergy();
            peer.dispatchWinEvent(new WonRoundEvent(10));
            energy[1] = peer.getEnergy();
        });

        peer.dispatchRoundEnded(new RoundEndedEvent(1, 10, null));

        assertEquals(100, energy[0]);
        assertEquals(-1, energy[1]);
    }

    @Test
    @DisplayName("EVT-031 negative: a robot whose code has already stopped is told once of each, and is not interrupted in it")
    void testEVT031_UnitNegative_AStoppedRobotIsToldOnceAndNotInterrupted() throws Exception {
        start(working::countDown);
        robotThread.join(5000);

        peer.dispatchRoundEnded(new RoundEndedEvent(1, 10, null));
        peer.dispatchBattleEnded(gameEnded());

        assertEquals(List.of("round ended", "battle ended"), handled);
    }

    /** Lets the robot's thread calculate for a while without a blocking call, as in a turn it is slow in. */
    private void startWork() throws Exception {
        start(() -> {
            working.countDown();
            long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(200);
            while (System.nanoTime() < end) Thread.onSpinWait();
            handle("work done");
        });
    }

    /** Starts the thread the Bot API runs the robot on, and waits until it is at work. */
    private void start(Runnable code) throws Exception {
        robotThread = new Thread(code);
        var thread = internals.getClass().getDeclaredField("thread");
        thread.setAccessible(true);
        thread.set(internals, robotThread);
        invoke("setRunning", boolean.class, true);
        robotThread.start();
        assertTrue(working.await(5, TimeUnit.SECONDS));
    }

    private void invoke(String name, Class<?> parameterType, Object argument) throws ReflectiveOperationException {
        var method = internals.getClass().getDeclaredMethod(name, parameterType);
        method.setAccessible(true);
        method.invoke(internals, argument);
    }

    private static GameEndedEvent gameEnded() {
        return new GameEndedEvent(1, new BotResults(1, 50, 10, 60, 12, 2, 1, 135, 1, 0, 0));
    }

    private void handle(String event) {
        synchronized (handled) {
            handled.add(Thread.currentThread().isInterrupted() && event.endsWith("ended") ? event + " interrupted" : event);
        }
    }

    private final class EndingRobot extends AdvancedRobot {
        @Override
        public void onRoundEnded(robocode.RoundEndedEvent event) {
            energyAtRoundEnd = peer.getEnergy();
            handle("round ended");
        }

        @Override
        public void onWin(robocode.WinEvent event) {
            whenWon.run();
        }

        @Override
        public void onBattleEnded(BattleEndedEvent event) {
            handle("battle ended");
        }
    }
}
