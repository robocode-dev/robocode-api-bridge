---
id: AN-729
type: analysis
status: active
links: [CAP-004, FIO-004, IDR-007, C-005, P-001, M-155]
title: The bridge confines the Classic file APIs but not a robot's raw Java file, thread, reflection or socket access
provenance: inferred
reversal-cost: low
---

# Raw Java file access under the bridge

## Finding and consumer

Classic Robocode runs every robot under a `SecurityManager` that refuses file writes that do not go through `RobocodeFileOutputStream`, whatever the path. Its security policy also restricts the robot's threads, reflection and sockets; this analysis takes that part from the architecture overview, which scopes those gaps out, and does not probe it. `IDR-007` cites that scoping as context, but its decision covers only file writes. The bridge confines only the Classic file APIs: `getDataFile` and `getDataDirectory` resolve inside the robot's data directory, and the data quota and the five-stream limit apply to `RobocodeFileOutputStream`. A robot that opens `java.io.FileOutputStream` or `FileInputStream` directly, starts threads, uses reflection or opens sockets is not stopped. A robot that Classic would stop with an `AccessControlException` therefore runs on under the bridge.

The consumer is the deviation register (`M-155`), which recorded this difference as deliberate under `IDR-007`; `AN-735` later found that Classic from 1.11.2 on enforces the sandbox without a `SecurityManager`, so the entry is now open, and the guide's compatibility limits, which tell users to run only jars they trust.

## Observation

For file writes, `IDR-007` records the probe that settles it. Classic's own attack robot `tested.robots.FileOutputStreamAttack` calls `getDataFile("test")` and then opens a raw `java.io.FileOutputStream` on the returned file. Run on both engines, Classic throws the `AccessControlException` its test `TestFileOutputStreamAttack` expects, and the bridge does not. Classic's `RobocodeSecurityPolicy.impliesRobotFileWrite` grants a write only when it comes from `ThreadManager.createRobotFileStream`, so the block does not depend on the path.

The bridge's confinement sits in `RobotData.resolve` and `RobotData.resolveAndCreate`, which every data-file call goes through. Reading the runtime shows no `SecurityManager` and nothing that intercepts `java.io`, `java.nio.file`, `Thread`, reflection or `java.net` calls that bypass those methods.

## Why it stays

JDK 24 removed `SecurityManager`, and the bridge runs robots on current JDKs, so the mechanism Classic depends on is not available. A custom `FileSystemProvider` or bytecode instrumentation of robot jars could close part of the gap; `IDR-007` keeps that as separately scoped work.

## Limits

This analysis restates the probe `IDR-007` records rather than running a new one, and the thread, reflection and socket part rests on reading the code, not on a probe. It does not measure how many rumble robots use raw file, thread, reflection or socket access, so it does not say how often the difference changes a battle.
