/*
 * Copyright (c) 2001-2026 Mathew A. Nelson and Robocode contributors
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * https://robocode.sourceforge.io/license/epl-v10.html
 *
 * Adapted for the Robocode API bridge from Classic Robocode 1.12.0's ThreadManager,
 * RobotFileSystemManager and HostingRobotProxy (the checks behind robocode.util's checked classes and the
 * punishment of a security violation). It stays under the Eclipse Public License v1.0.
 */
package dev.robocode.tankroyale.bridge.sandbox;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The checks behind the calls Classic rewrites in robot classes, in place of Classic's thread manager.
 * <p>
 * The bridge runs one robot per JVM, so there is one sandbox, and every thread in the JVM that runs robot code
 * belongs to that robot. The checks and their messages are Classic's: a robot may modify files only directly in its
 * data directory, read files only there or under its own root package directory, and use reflection only on its own
 * classes or on members Classic's verifier allows. A denied call punishes the robot as a security violation and
 * throws a {@link SecurityException}.
 */
public final class RobotSandbox {

    private static final RobotSandbox INSTANCE = new RobotSandbox();

    private volatile String robotName = "robot";
    private volatile ClassLoader robotClassLoader;
    private volatile RobotThreads robotThreads;
    private volatile File writableDirectory;
    private volatile File readableDirectory;
    private volatile Consumer<String> violationHandler;
    // A punishing violation that came before any handler was set, while the robot's classes were loaded and the robot
    // was created; Classic punishes it like any other
    private volatile boolean pendingPunishment;

    private final Set<String> securityViolations = new HashSet<>();

    private RobotSandbox() {
    }

    /** The robot's sandbox. */
    public static RobotSandbox get() {
        return INSTANCE;
    }

    /**
     * Sets up the sandbox for the robot.
     *
     * @param robotName          the robot's name, as Classic names it in messages, e.g. "sample.Corners 1.0".
     * @param robotClassLoader   the loader of the robot's classes.
     * @param writableDirectory  the robot's data directory.
     * @param readableDirectory  the robot's root package directory, or null when the robot has none on disk.
     */
    public void install(String robotName, ClassLoader robotClassLoader, File writableDirectory, File readableDirectory) {
        this.robotName = robotName;
        this.robotClassLoader = robotClassLoader;
        this.robotThreads = new RobotThreads(robotClassLoader);
        this.writableDirectory = writableDirectory;
        this.readableDirectory = readableDirectory;
    }

    /**
     * Sets what happens on the robot's first security violation, which Classic punishes by draining the robot's
     * energy. The handler gets the violation's message.
     */
    public void setViolationHandler(Consumer<String> violationHandler) {
        this.violationHandler = violationHandler;
    }

    /**
     * Whether the robot's first security violation came before a handler was set, as when its static initializer or
     * constructor breaks the sandbox while it loads. The answer is given once.
     */
    public boolean takePendingPunishment() {
        boolean pending = pendingPunishment;
        pendingPunishment = false;
        return pending;
    }

    /** Forgets the robot and its violations; package access for unit tests, which share the one sandbox. */
    void reset() {
        synchronized (securityViolations) {
            securityViolations.clear();
        }
        robotName = "robot";
        robotClassLoader = null;
        robotThreads = null;
        writableDirectory = null;
        readableDirectory = null;
        violationHandler = null;
        pendingPunishment = false;
    }

    /**
     * Makes the current thread the robot's run thread for a new round, as Classic's run thread: it gets the robot's class
     * loader as its context class loader, which every thread the robot starts inherits, and the robot's threads from
     * earlier rounds are interrupted and no longer counted.
     */
    public void beginRobotRound() {
        RobotThreads threads = robotThreads;
        if (threads != null) {
            threads.beginRound();
        }
    }

    /** Ends the robot's round; until the next round starts, the robot's threads are not counted. */
    public void endRobotRound() {
        RobotThreads threads = robotThreads;
        if (threads != null) {
            threads.endRound();
        }
    }

    /**
     * Classic's per-turn thread count: a robot with more than five threads besides its run thread is punished for a
     * security violation, and those threads are interrupted.
     */
    public void checkThreadCount() {
        RobotThreads threads = robotThreads;
        if (threads == null) {
            return;
        }
        List<Thread> overLimit = threads.threadsOverLimit();
        if (overLimit.isEmpty()) {
            return;
        }
        punishSecurityViolation(RobotThreads.TOO_MANY_THREADS);
        for (Thread thread : overLimit) {
            thread.interrupt();
        }
    }

    /** The number of distinct security violations so far. */
    public int getViolationCount() {
        synchronized (securityViolations) {
            return securityViolations.size();
        }
    }

    /** The robot's name as it appears in the sandbox's messages. */
    public String getRobotName() {
        return robotName;
    }

    // Checks called by robocode.util's checked classes

    public void checkRobotFileWrite(File file) {
        if (!isWritable(file.getPath())) {
            String message = "Preventing " + robotName + " from access: " + file
                    + ". You may only modify files in your own data directory: " + getWritableDirectory();

            punishSecurityViolation(message);
            throw new SecurityException(message);
        }
    }

    public void denyRobotSystemIn() {
        String message = "Preventing " + robotName + " from reading from System.in.";

        punishSecurityViolation(message);
        throw new SecurityException(message);
    }

    public void checkRobotFileRead(File file) {
        // For development purposes, allow read any file if override is set.
        if (System.getProperty("OVERRIDEFILEREADSECURITY", "false").equals("true")) {
            return;
        }
        String fileName = file.getPath();

        // isReadable() throws a SecurityException, if the file is in another robot's data directory
        if (!(isWritable(fileName) || isReadable(fileName))) {
            String message = "Preventing " + robotName + " from access: " + file
                    + ". You may only read files in your own root package directory.";

            punishSecurityViolation(message);
            throw new SecurityException(message);
        }
    }

    public void denyRobotFileAccess(Object target, String reason) {
        String message = "Preventing " + robotName + " from access: " + target + ". " + reason + ".";

        punishSecurityViolation(message);
        throw new SecurityException(message);
    }

    /**
     * Classic lets a robot stop only the threads of its own thread group. The bridge's robot owns its JVM, so it may
     * stop a thread of the thread group its calling thread belongs to, where the threads it starts are.
     */
    public void checkRobotThreadStop(Thread thread) {
        if (thread.getThreadGroup() == Thread.currentThread().getThreadGroup()) {
            return;
        }
        String message = "Preventing " + robotName + " from stopping: " + thread.getName();

        punishSecurityViolation(message);
        throw new SecurityException(message);
    }

    /** The loader of the robot's classes, or null before the robot is loaded; for the bridge's own use. */
    public ClassLoader findRobotClassLoader() {
        return robotClassLoader;
    }

    public ClassLoader getRobotClassLoader() {
        if (robotClassLoader == null) {
            throw new SecurityException("Thread " + Thread.currentThread().getName() + " is not a robot thread");
        }
        return robotClassLoader;
    }

    public boolean checkRobotReflection(Member member, boolean setAccessible) {
        Class<?> declaringClass = member.getDeclaringClass();

        if (robotClassLoader != null && declaringClass.getClassLoader() == robotClassLoader) {
            return true; // A member of the robot's own classes
        }
        boolean isConstructor = member instanceof Constructor;
        String name = isConstructor ? "<init>" : member.getName();

        if (!setAccessible && RobotClassVerifier.isHostMemberAllowed(declaringClass.getName().replace('.', '/'), name,
                getDescriptor(member), member instanceof Field)) {
            return false;
        }
        String message = "Preventing " + robotName + " from access: "
                + declaringClass.getName() + '.' + name + (setAccessible ? " cannot be made accessible" : "")
                + " (reflection)";

        punishSecurityViolation(message);
        throw new SecurityException(message);
    }

    /**
     * Reports a security violation as Classic does: each distinct message is printed once, and the first violation
     * punishes the robot.
     */
    public void punishSecurityViolation(String message) {
        boolean first;
        synchronized (securityViolations) {
            String key = message;

            if (key.startsWith("Preventing Thread-")) {
                key = key.replaceAll("\\d+", "X");
            }
            if (!securityViolations.add(key)) {
                return;
            }
            first = securityViolations.size() == 1;
        }
        System.out.println("SYSTEM: " + message);

        if (first) {
            Consumer<String> handler = violationHandler;
            if (handler != null) {
                handler.accept(message);
            } else {
                pendingPunishment = true;
            }
        }
    }

    // Classic's RobotFileSystemManager rules

    File getWritableDirectory() {
        return canonical(writableDirectory);
    }

    File getReadableDirectory() {
        return canonical(readableDirectory);
    }

    boolean isWritable(String fileName) {
        File allowedDirectory = getWritableDirectory();

        if (allowedDirectory == null) {
            return false;
        }
        File attemptedFile;
        try {
            attemptedFile = new File(fileName).getCanonicalFile();
        } catch (IOException e) {
            return false;
        }
        return attemptedFile.equals(allowedDirectory) || allowedDirectory.equals(attemptedFile.getParentFile());
    }

    boolean isReadable(String fileName) {
        File allowedDirectory = getReadableDirectory();
        if (allowedDirectory == null) {
            return false;
        }
        File attemptedFile;
        try {
            attemptedFile = new File(fileName).getCanonicalFile();
        } catch (IOException e) {
            return false;
        }
        if (attemptedFile.equals(allowedDirectory)) {
            return true; // recursive check
        }
        String parent = attemptedFile.getParent();
        String allowedPath = allowedDirectory.toString();

        if (parent != null && (parent.equals(allowedPath) || parent.startsWith(
                allowedPath.endsWith(File.separator) ? allowedPath : allowedPath + File.separator))) {
            String fs = attemptedFile.toString();
            int dataIndex = fs.indexOf(".data", allowedDirectory.toString().length());

            if (dataIndex >= 0) {
                if (isWritable(fileName) || attemptedFile.equals(getWritableDirectory())) {
                    return true;
                }
                @SuppressWarnings("removal")
                SecurityException denied = new java.security.AccessControlException(
                        "Preventing " + Thread.currentThread().getName() + " from access to: " + fileName
                                + ": You may not read another robot's data directory.");
                throw denied;
            }
            return true;
        }
        return false;
    }

    private static File canonical(File directory) {
        if (directory == null) {
            return null;
        }
        try {
            return directory.getCanonicalFile();
        } catch (IOException e) {
            return null;
        }
    }

    private static String getDescriptor(Member member) {
        if (member instanceof Field) {
            return getDescriptor(((Field) member).getType());
        }
        Class<?>[] parameterTypes;
        Class<?> returnType;

        if (member instanceof Method) {
            parameterTypes = ((Method) member).getParameterTypes();
            returnType = ((Method) member).getReturnType();
        } else {
            parameterTypes = ((Constructor<?>) member).getParameterTypes();
            returnType = void.class;
        }
        StringBuilder descriptor = new StringBuilder("(");

        for (Class<?> parameterType : parameterTypes) {
            descriptor.append(getDescriptor(parameterType));
        }
        return descriptor.append(')').append(getDescriptor(returnType)).toString();
    }

    private static String getDescriptor(Class<?> type) {
        if (type.isArray()) {
            return '[' + getDescriptor(type.getComponentType());
        }
        if (type.isPrimitive()) {
            if (type == void.class) return "V";
            if (type == boolean.class) return "Z";
            if (type == byte.class) return "B";
            if (type == char.class) return "C";
            if (type == short.class) return "S";
            if (type == int.class) return "I";
            if (type == long.class) return "J";
            if (type == float.class) return "F";
            return "D";
        }
        return 'L' + type.getName().replace('.', '/') + ';';
    }
}
