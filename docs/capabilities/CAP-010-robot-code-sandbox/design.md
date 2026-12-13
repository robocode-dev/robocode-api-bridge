---
id: DES-010
type: design
status: active
links: [CAP-010, IDR-012, PDR-010, ARCH-002, AN-735, AN-736]
title: Robot code sandbox — design
provenance: inferred
reversal-cost: low
---

# CAP-010 — design

## Where the robot's classes come from

The generated wrapper of every bot calls `RobotLauncher.load`, which creates a `RobotClassLoader` for the robot's class path: the bot directory, which holds the wrapper's rewritten copy of the main class, then the robot's class directories and jar. The bot's own class path holds only the bridge and its libraries, so no robot class can be loaded around the loader.

`RobotClassLoader` is Classic 1.12.0's `RobotClassLoader` adapted to the bridge. It loads a class from the robot's class path before asking its parent, so a robot class is always rewritten and verified; it passes Java and the Robocode API to its parent; and it refuses every other class of the parent, which keeps the bridge's own classes, the Bot API and their libraries out of the robot's reach, as Classic keeps its engine out. Classes in `net.sf.robocode`, `robocode.control` and `javax.swing` are refused as Classic refuses them.

## Rewrite, then verify

`RobotClassRewriter` and `RobotClassVerifier` are Classic 1.12.0's own classes, copied unchanged except for their package (`PDR-010`). The loader rewrites a class first and verifies the result, as Classic does: the verifier denies the constructors of the file stream classes that the rewriter has not already replaced, so a robot that constructs a supported `FileOutputStream` in code it never runs still loads.

Rewriting and verifying cost time, which matters in a robot's first turns (`AN-727`). So the launcher prepares the robot's own class files before the battle, those in its jar and in the bot directory, and keeps the results; a class loaded during a turn then costs only its definition. The class path also holds the bot directory's parent directories, which a robot kept as class files needs for its package root; they can hold any number of unrelated files, so their classes are prepared one by one as the robot loads them, as Classic prepares every class. A refused class is still refused only when the robot loads it, so a robot with refused classes it never uses runs, as on Classic.

## The checked classes

The rewritten calls go to Classic's checked classes in `robocode.util`, which are part of Classic 1.12.0's API jar and so belong to the frozen surface (`ARCH-002`). They are copied from Classic with one change: where Classic asks its thread manager to check a call, they ask `RobotSandbox`, the bridge's equivalent. `RobotSandbox` holds Classic's checks and messages: a robot may change files only directly in its data directory, read files there or under its root package directory, and use reflection on its own classes or on members the verifier allows.

A robot loaded from a jar has no root package directory under the bridge, because the bridge does not unpack jars as Classic's robot cache does, so such a robot may read only its data directory. A robot loaded from a class directory may read under the directory of its main class's first package.

Classic lets a robot stop only the threads of its own thread group. The bridge runs one robot per JVM, so a robot may stop a thread of its calling thread's group, where the threads it starts are.

## A violation disables the robot

Classic prints each distinct violation once as a `SYSTEM:` message, throws a `SecurityException` to the robot, and on the robot's first violation drains its energy, which disables it for that round. A robot whose classes cannot be loaded is kept in the battle and drained every round. Tank Royale gives a bot no way to set its own energy, so the bridge disables the robot instead: before each turn it clears every distance and angle the robot has left, and it refuses to fire. The robot's code keeps running and receiving events, as on Classic, and its energy stays where it was, which the deviation register records.

A robot whose main class is refused is replaced by a `DisabledRobot`, which does nothing; the bot joins the battle, prints Classic's "Could not load" message once and "Skipping robot" every round, and stands still.

## Team messages

The bridge deserializes a team message's object when it arrives. The robot's message classes are loaded only by the robot's class loader, so deserialization resolves classes through that loader first and through the bridge's own for the bridge's message envelope.
