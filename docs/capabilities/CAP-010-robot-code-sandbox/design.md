---
id: DES-010
type: design
status: active
links: [CAP-010, IDR-012, IDR-013, PDR-010, ARCH-002, AN-735, AN-736]
title: Robot code sandbox — design
provenance: inferred
reversal-cost: low
---

# CAP-010 — design

## Where the robot's classes come from

The generated wrapper of every bot calls `RobotLauncher.load`, which creates a `RobotClassLoader` for the robot's class path: the bot directory, which holds the wrapper's rewritten copy of the main class, then the robot's jar, or the package root of a robot kept as class files. Nothing else is on it, so a robot in a jar cannot reach another robot's bot directory through its class path. A robot kept as class files shares its package root with the other robots there, as on Classic. The bot's own class path holds only the bridge and its libraries, so no robot class can be loaded around the loader.

`RobotClassLoader` is Classic 1.12.0's `RobotClassLoader` adapted to the bridge. It loads a class from the robot's class path before asking its parent, so a robot class is always rewritten and verified; it passes Java and the Robocode API to its parent; and it refuses every other class of the parent, which keeps the bridge's own classes, the Bot API and their libraries out of the robot's reach, as Classic keeps its engine out. Classes in `net.sf.robocode`, `robocode.control` and `javax.swing` are refused as Classic refuses them. A resource lookup through the loader finds nothing above a class path entry, as Classic's `ResourceTraversalAttack` tries with `/../`, and nothing in another robot's data directory, which a shared package root of robots kept as class files can hold. The loader decides by where the file is on disk, as Classic decides by its canonical path, so the case of the name or a trailing dot cannot get around it. The robot's own data directory and the data packaged with its main class stay readable, and so does every entry of the robot's jar.

## Rewrite, then verify

`RobotClassRewriter` and `RobotClassVerifier` are Classic 1.12.0's own classes, copied unchanged except for their package (`PDR-010`). The loader rewrites a class first and verifies the result, as Classic does: the verifier denies the constructors of the file stream classes that the rewriter has not already replaced, so a robot that constructs a supported `FileOutputStream` in code it never runs still loads.

Rewriting and verifying cost time, which matters in a robot's first turns (`AN-727`). So the launcher prepares the robot's own class files before the battle, those in its jar and in the bot directory, and keeps the results; a class loaded during a turn then costs only its definition. The package root of a robot kept as class files can hold any number of unrelated files, so its classes are prepared one by one as the robot loads them, as Classic prepares every class. A refused class is still refused only when the robot loads it, so a robot with refused classes it never uses runs, as on Classic.

## The checked classes

The rewritten calls go to Classic's checked classes in `robocode.util`, which are part of Classic 1.12.0's API jar and so belong to the frozen surface (`ARCH-002`). They are copied from Classic with one change: where Classic asks its thread manager to check a call, they ask `RobotSandbox`, the bridge's equivalent. `RobotSandbox` holds Classic's checks and messages: a robot may change files only directly in its data directory, read files there or under its root package directory, and use reflection on its own classes or on members the verifier allows.

A robot loaded from a jar has no root package directory under the bridge, because the bridge does not unpack jars as Classic's robot cache does, so such a robot may read only its data directory. A robot loaded from a class directory may read under the directory of its main class's first package.

Classic lets a robot stop only the threads of its own thread group. The bridge runs one robot per JVM, so a robot may stop a thread of its calling thread's group, where the threads it starts are.

## The thread limit

Classic counts the threads in the robot's own thread group as each turn begins, and a robot with more than five besides its run thread is punished for a security violation with "Robots are only allowed to create up to 5 threads!" and has those threads interrupted. On the bridge the robot runs on the thread the Bot API starts each round, in the JVM's main group next to the Bot API's HttpClient threads, and the Bot API refuses a turn sent from another thread, so the robot cannot have a group of its own (`IDR-013`).

`RobotThreads`, adapted from Classic's `RobotThreadManager`, counts by a mark instead. At the start of each round the run thread gets the robot's class loader as its context class loader, as Classic's run thread does, and `RobotLauncher` gives it to the thread that creates the robot while it creates it. Every thread inherits its creator's context class loader, so every thread the robot starts carries the mark, and the verifier refuses a robot class that reads or changes it. On JDK 19 and later a thread created without inheriting thread locals gets the system class loader instead, so a robot that creates its threads that way escapes the count (`IDR-013`). Before each turn the robot sends, through `execute()` or a blocking call's `go()`, the sandbox counts the live threads in the run thread's group that carry the mark, leaving out the run thread and threads named as the JDK's HttpClient names its threads, which on JDK 11 and 17 can inherit the mark from a send on the robot's thread. More than five is a violation, punished as any other.

Classic interrupts a robot's threads when its round ends and, when any outlives the round, moves the robot to a new thread group, so threads that outlive a round never count again. The bridge interrupts them when the next round starts, and leaves out those that still run. Between a round's end and the next round's start it counts nothing, because the Bot API starts the next run thread in that time, and on JDK 11 and 17 that thread can carry the mark before it is the run thread. Threads the robot starts while it is created for the first round belong to that round.

## A violation disables the robot

Classic prints each distinct violation once as a `SYSTEM:` message, throws a `SecurityException` to the robot, and on the robot's first violation drains its energy, which disables it for that round. A robot whose classes cannot be loaded is kept in the battle and drained every round. Tank Royale gives a bot no way to set its own energy, so the bridge disables the robot instead: before each turn it clears every distance and angle the robot has left, a blocking move or turn spends one turn standing still instead of starting, and it refuses to fire. A violation while the robot loads, in its static initializer or constructor, comes before the robot's peer exists; the sandbox keeps it, and the robot is disabled in the first round. The robot's code keeps running and receiving events, as on Classic, and its energy stays where it was, which the deviation register records.

A robot whose main class is refused is replaced by a `DisabledRobot`, which does nothing; the bot joins the battle, prints Classic's "Could not load" message once and "Skipping robot" every round, and stands still.

## Team messages

The bridge deserializes a team message's object when it arrives. The robot's message classes are loaded only by the robot's class loader, so deserialization resolves classes through that loader, and through the bridge's own only for the bridge's message envelope and primitive types; a message cannot name any other class the loader keeps from the robot.
