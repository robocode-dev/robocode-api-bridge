package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.bridge.sandbox.RobotSandbox;
import dev.robocode.tankroyale.bridge.sandbox.SandboxTestAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Acceptance evidence for SBX-005: a robot with more than five threads besides its run thread is stopped as Classic
 * 1.12.0 stops it, before the next turn it sends.
 * <p>
 * Each test runs the robot's run thread in a thread group of its own, as the Bot API's thread runs in the JVM's main
 * group, and starts real threads from it, which carry the robot's class loader as the threads a robot starts do.
 */
class RobotThreadLimitTest {

    private static final String TOO_MANY = "Robots are only allowed to create up to 5 threads!";

    private final ByteArrayOutputStream console = new ByteArrayOutputStream();
    private PrintStream originalOut;
    private final List<String> violations = new ArrayList<>();
    private final List<Thread> started = new ArrayList<>();
    private final List<Thread> idle = new ArrayList<>();
    private volatile boolean stopIgnoring;
    private ClassLoader robotLoader;
    // The run threads of all rounds share one group, as the Bot API's threads share the JVM's main group
    private final ThreadGroup runGroup = new ThreadGroup("robot-run");

    @BeforeEach
    void setUp() {
        SandboxTestAccess.reset();
        robotLoader = new URLClassLoader(new URL[0], getClass().getClassLoader());
        RobotSandbox.get().install("test.Threads 1.0", robotLoader, new File("Threads.data").getAbsoluteFile(), null);
        RobotSandbox.get().setViolationHandler(violations::add);
        originalOut = System.out;
        System.setOut(new PrintStream(console, true, StandardCharsets.UTF_8));
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        System.setOut(originalOut);
        stopIgnoring = true;
        for (Thread thread : started) {
            thread.interrupt();
            thread.join(5000);
        }
        for (Thread thread : idle) {
            thread.interrupt();
            thread.join(5000);
        }
        SandboxTestAccess.reset();
    }

    @Test
    @DisplayName("SBX-005 positive: a robot with six threads besides its run thread is stopped and its threads are interrupted")
    void testSBX005_UnitPositive_SixThreadsStopTheRobotAndAreInterrupted() throws Exception {
        List<Thread> threads = onRunThread(() -> {
            RobotSandbox.get().beginRobotRound();
            List<Thread> robotThreads = startSleepers(6);
            RobotSandbox.get().checkThreadCount();
            return robotThreads;
        });

        assertEquals(List.of(TOO_MANY), violations);
        assertTrue(console.toString(StandardCharsets.UTF_8).contains("SYSTEM: " + TOO_MANY), console::toString);
        for (Thread thread : threads) {
            thread.join(5000);
            assertFalse(thread.isAlive(), thread.getName() + " was not interrupted");
        }
    }

    @Test
    @DisplayName("SBX-005 positive: the turn a robot with too many threads sends, by execute() or a blocking call, is sent standing still")
    void testSBX005_UnitPositive_TooManyThreadsStopTheRobotBeforeItsNextTurn() throws Exception {
        RecordingBot bot = RecordingBot.create();
        BotPeer peer = new BotPeer(new StubRobot(), bot.asBot());

        List<String> executeCalls = onRunThread(() -> {
            peer.beginRoundRun();
            RobotSandbox.get().beginRobotRound();
            startSleepers(6);
            bot.clear();
            peer.setMove(100);
            peer.execute();
            return bot.calls().stream().map(Object::toString).collect(Collectors.toList());
        });
        assertTrue(peer.isDisabled(), "the robot is disabled for the rest of the round");
        int go = executeCalls.indexOf("go[]");
        assertTrue(go > 0 && executeCalls.subList(0, go).lastIndexOf("setForward[0.0]") > executeCalls.indexOf("setForward[100.0]"),
                executeCalls.toString());

        SandboxTestAccess.reset();
        RobotSandbox.get().install("test.Threads 1.0", robotLoader, new File("Threads.data").getAbsoluteFile(), null);
        RecordingBot blockingBot = RecordingBot.create();
        BotPeer blockingPeer = new BotPeer(new StubRobot(), blockingBot.asBot());
        List<String> blockingCalls = onRunThread(() -> {
            blockingPeer.beginRoundRun();
            RobotSandbox.get().beginRobotRound();
            startSleepers(6);
            blockingBot.clear();
            blockingPeer.prepareTurnSentByGo();
            return blockingBot.calls().stream().map(Object::toString).collect(Collectors.toList());
        });
        assertTrue(blockingPeer.isDisabled(), "a blocking call's turn counts the threads too");
        assertTrue(blockingCalls.containsAll(List.of(
                "setForward[0.0]", "setTurnRight[0.0]", "setTurnGunRight[0.0]", "setTurnRadarRight[0.0]")), blockingCalls.toString());
    }

    @Test
    @DisplayName("SBX-005 negative: a robot with five threads besides its run thread is not stopped")
    void testSBX005_UnitNegative_FiveThreadsAreAllowed() throws Exception {
        List<Thread> threads = onRunThread(() -> {
            RobotSandbox.get().beginRobotRound();
            List<Thread> robotThreads = startSleepers(5);
            RobotSandbox.get().checkThreadCount();
            return robotThreads;
        });

        assertEquals(List.of(), violations);
        assertFalse(console.toString(StandardCharsets.UTF_8).contains("SYSTEM:"), console::toString);
        assertTrue(threads.stream().allMatch(Thread::isAlive), "the robot's threads go on running");
    }

    @Test
    @DisplayName("SBX-005 negative: threads that do not carry the robot's class loader, and the Bot API's HttpClient threads, are not counted")
    void testSBX005_UnitNegative_ThreadsWithoutTheMarkAndHttpClientThreadsAreNotCounted() throws Exception {
        onRunThread(() -> {
            RobotSandbox.get().beginRobotRound();
            ClassLoader other = new URLClassLoader(new URL[0], getClass().getClassLoader());
            for (int i = 0; i < 6; i++) {
                Thread unmarked = sleeper("bridge-" + i);
                unmarked.setContextClassLoader(other);
                start(unmarked);
            }
            startSleepers(5);
            start(sleeper("HttpClient-1-Worker-7"));
            RobotSandbox.get().checkThreadCount();
            return null;
        });

        assertEquals(List.of(), violations);
    }

    @Test
    @DisplayName("SBX-005 negative: the robot's threads from an earlier round are interrupted when the next round starts and not counted again")
    void testSBX005_UnitNegative_ThreadsOfAnEarlierRoundAreNotCountedAgain() throws Exception {
        CountDownLatch interrupted = new CountDownLatch(6);
        onRunThread(() -> {
            RobotSandbox.get().beginRobotRound();
            for (int i = 0; i < 6; i++) {
                start(interruptIgnorer("earlier-" + i, interrupted));
            }
            return null;
        });

        List<Thread> newRound = onRunThread(() -> {
            RobotSandbox.get().beginRobotRound();
            List<Thread> robotThreads = startSleepers(5);
            RobotSandbox.get().checkThreadCount();
            return robotThreads;
        });

        assertTrue(interrupted.await(5, TimeUnit.SECONDS), "the earlier round's threads were interrupted");
        assertEquals(List.of(), violations, "the earlier round's threads, still running, are not counted");
        assertTrue(newRound.stream().allMatch(Thread::isAlive));
    }

    @Test
    @DisplayName("SBX-005 negative: between a round's end and the next round's start, a thread the Bot API starts for the next round is not counted")
    void testSBX005_UnitNegative_TheNextRoundsRunThreadIsNotCountedBeforeItsRoundStarts() throws Exception {
        BotPeer peer = new BotPeer(new StubRobot(), RecordingBot.create().asBot());
        onRunThread(() -> {
            peer.beginRoundRun();
            RobotSandbox.get().beginRobotRound();
            startSleepers(5);
            peer.endRound();
            // On JDK 11 and 17 the Bot API's next run thread can inherit the robot's class loader before its round starts
            start(sleeper("Thread-next"));
            RobotSandbox.get().checkThreadCount();
            return null;
        });

        assertFalse(peer.isDisabled(), "the robot with five threads of its own is not stopped at the round's end");
        assertFalse(console.toString(StandardCharsets.UTF_8).contains(TOO_MANY), console::toString);
    }

    // A run thread for one round, in the test's group; it stays alive until the test ends, as the run thread does
    // during its round
    private <T> T onRunThread(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Thread runThread = new Thread(runGroup, () -> {
            try {
                result.set(work.call());
            } catch (Throwable t) {
                failure.set(t);
            }
            done.countDown();
            try {
                Thread.sleep(Long.MAX_VALUE);
            } catch (InterruptedException ignored) {
                // the test ended
            }
        }, "run");
        idle.add(runThread);
        runThread.start();
        assertTrue(done.await(10, TimeUnit.SECONDS), "the run thread finished its work");
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
        return result.get();
    }

    private List<Thread> startSleepers(int count) {
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            threads.add(start(sleeper("robot-" + i)));
        }
        return threads;
    }

    private Thread start(Thread thread) {
        started.add(thread);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static Thread sleeper(String name) {
        return new Thread(() -> {
            try {
                Thread.sleep(Long.MAX_VALUE);
            } catch (InterruptedException ignored) {
                // stop when interrupted
            }
        }, name);
    }

    // A robot thread that notes an interrupt and goes on running, as one that swallows it does
    private Thread interruptIgnorer(String name, CountDownLatch interrupted) {
        return new Thread(() -> {
            boolean noted = false;
            while (!stopIgnoring) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    if (!noted) {
                        noted = true;
                        interrupted.countDown();
                    }
                }
            }
        }, name);
    }
}
