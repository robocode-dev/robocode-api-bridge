/*
 * Copyright (c) 2001-2026 Mathew A. Nelson and Robocode contributors
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * https://robocode.sourceforge.io/license/epl-v10.html
 *
 * Adapted for the Robocode API bridge from Classic Robocode 1.12.0's RobotThreadManager (the per-turn thread
 * count and the context class loader of the robot's run thread). It stays under the Eclipse Public License v1.0.
 */
package dev.robocode.tankroyale.bridge.sandbox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Classic's limit on a robot's threads: a robot may have up to five threads besides its run thread, and one with more
 * is punished for a security violation every turn and its extra threads are interrupted.
 * <p>
 * Classic counts the threads in the robot's own thread group. On the bridge the robot runs on the thread the Tank
 * Royale Bot API starts each round, in the JVM's main group next to the Bot API's own threads, and the Bot API refuses
 * a turn sent from any other thread, so the robot cannot have a group of its own. The robot's threads are told apart by
 * the mark Classic also gives them: the robot's run thread has the robot's class loader as its context class loader,
 * and every thread inherits its creator's. Classic's verifier refuses a robot class that reads or changes a context
 * class loader, so a robot cannot change the mark of a thread it has. From JDK 19 on, a thread created without
 * inheriting thread locals gets the system class loader instead, so such a thread escapes the count.
 */
final class RobotThreads {

    /** The number of threads a robot may have besides its run thread, as on Classic. */
    static final int MAX_THREADS = 5;

    static final String TOO_MANY_THREADS = "Robots are only allowed to create up to " + MAX_THREADS + " threads!";

    // The JDK's HttpClient, which the Bot API uses, creates its threads without inheriting thread locals, which on JDK
    // 11 and 17 still gives them their creator's context class loader (on JDK 24 and 25 it does not), so a worker that
    // a send from the robot's thread starts can carry the robot's mark
    private static final String HTTP_CLIENT_THREAD_PREFIX = "HttpClient-";

    private final ClassLoader robotClassLoader;
    private volatile Thread runThread;
    // Whether the run thread's round is on. Between a round's end and the next round's start the Bot API starts the next
    // run thread, which on JDK 11 and 17 can carry the robot's mark before it is the run thread, so nothing is counted
    private volatile boolean roundOn;
    // Threads of earlier rounds: Classic interrupts them when a round ends and, when any outlives the round, moves the
    // robot to a new thread group, so they never count again
    private final Set<Thread> earlierThreads = Collections.newSetFromMap(new WeakHashMap<>());

    RobotThreads(ClassLoader robotClassLoader) {
        this.robotClassLoader = robotClassLoader;
    }

    /**
     * Makes the current thread the robot's run thread for a new round: it gets the robot's class loader as its context
     * class loader, as on Classic, and from the second round on, the robot's threads from earlier rounds are
     * interrupted and no longer counted.
     */
    void beginRound() {
        Thread thread = Thread.currentThread();
        thread.setContextClassLoader(robotClassLoader);
        boolean firstRound = runThread == null;
        runThread = thread;
        roundOn = true;
        if (firstRound) {
            return; // threads the robot started while it was created for the first round belong to that round
        }
        List<Thread> earlier = robotThreads(thread);
        synchronized (earlierThreads) {
            earlierThreads.addAll(earlier);
        }
        for (Thread t : earlier) {
            t.interrupt();
        }
    }

    /** Ends the run thread's round, as the round ends; the next round's run thread is not counted before it starts. */
    void endRound() {
        roundOn = false;
    }

    /**
     * Counts the robot's threads besides its run thread, and returns them when there are more than Classic allows, or
     * an empty list when there are not or no round is on.
     */
    List<Thread> threadsOverLimit() {
        Thread thread = runThread;
        if (thread == null || !roundOn) {
            return Collections.emptyList();
        }
        List<Thread> threads = robotThreads(thread);
        return threads.size() > MAX_THREADS ? threads : Collections.emptyList();
    }

    // The live threads in the run thread's group that carry the robot's mark, leaving out the run thread, the Bot API's
    // HttpClient threads and the robot's threads from earlier rounds
    private List<Thread> robotThreads(Thread thread) {
        ThreadGroup group = thread.getThreadGroup();
        if (group == null) {
            return Collections.emptyList(); // the run thread has ended
        }
        Thread[] threads = new Thread[group.activeCount() + 10];
        int count = group.enumerate(threads);

        List<Thread> robotThreads = new ArrayList<>();
        synchronized (earlierThreads) {
            for (int i = 0; i < count; i++) {
                Thread t = threads[i];
                if (t != thread && t.isAlive() && t.getContextClassLoader() == robotClassLoader
                        && !t.getName().startsWith(HTTP_CLIENT_THREAD_PREFIX) && !earlierThreads.contains(t)) {
                    robotThreads.add(t);
                }
            }
        }
        return robotThreads;
    }
}
