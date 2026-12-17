---
id: AN-736
type: analysis
status: active
links: [AN-735, IDR-012, CAP-004, C-005, C-007, REG-001]
carried-by: [REG-001]
title: Classic 1.12.0's class verification would refuse almost no rumble robot, so porting its sandbox costs little in robots, but its rewritten file and reflection calls need a robot class loader and checked classes the bridge does not have
provenance: inferred
reversal-cost: low
---

# What porting Classic's sandbox would cost

## Finding and consumer

The risk: porting the sandbox Classic 1.12.0 enforces without a `SecurityManager` (`AN-735`) could stop robots that run on the bridge today, because Classic's class verification refuses a robot before any of its code runs. The spike ran Classic 1.12.0's own `RobotClassRewriter` and `RobotClassVerifier`, unchanged, over every robot in the rumble collection, in the order Classic's `RobotClassLoader` applies them: rewrite, then verify.

- **Refusals are rare, and the cases are named.** `zh.UnderDog` is refused at its main class, because it plays sound through `javax.sound.sampled.AudioSystem`; Classic 1.12.0 would not start it at all. `morbid.MorbidPriest` uses `ClassLoader` in two helper classes, and `inonit.robocode.javascript.MyFirstRobot` bundles the Rhino JavaScript engine, which uses class loaders, URLs, `AccessController` and the Java compiler. Both are refused in classes that their main class reaches, so Classic would stop them only when those classes are first loaded, which the spike cannot tell. Every other robot in the collection passes.
- **Runtime checks matter more than refusals.** Classic rewrites file reads (`FileInputStream`, `FileReader`), deserialization (`ObjectInputStream`), file changes (`File.delete`, `mkdir`, `renameTo`) and reflective calls into checked ones. Reading files and deserializing are common in the collection; the checks allow reading in the robot's own root package directory and data directory, so they stop only a robot that reads elsewhere. Raw writes through `FileOutputStream` or `FileWriter` are rare: `ag.Gir`, `apv.ScruchiPu`, `apv.TheBrainPi`, `inonit.robocode.javascript.MyFirstRobot`, `pc.Wavelet`, `sqTank.waveSurfing.LionWWSVMvoid` and `synnalagma.NeuralPremier`. Classic stops these when the write is opened, and every Classic before 1.11.2 stopped them through its `SecurityManager` too, so a robot that relies on such a write has never worked on Classic. File changes and reflection are equally rare; the evidence lists the robots.
- **Threads are rare.** Only a few robots start threads (`TNT.TNT`, `ak.Fermat`, `dam.MogBot`, `florent.XSeries.X2`, `florent.test.Toad`, `jasolo.Sonda`, `rapture.Rapture`, `seed.Anastasia` and `techdude.forest.FlamingForest`; `florent.XSeries.X2` is a member of the team `florent.XSeries.Xmen`). Whether any starts more than the five that Classic's per-turn thread count allows is not visible statically.
- **The bridge has no place to hook this in.** The generated wrapper loads the robot from the system class path with `Class.forName`, so there is no robot class loader to rewrite and verify classes as they load; the only rewrite, `RobotMethodReplacer`, writes one transformed class into the bot directory when the robot is wrapped. The rewritten calls also target Classic's checked classes in `robocode.util` (`RobotFileInputStream`, `RobotFileOutputStream`, `RobotFileAccess`, `RobotReflection`, `RobotCompat` and others), which the bridge's runtime does not have, and those checks need the bridge's equivalent of the robot's root package directory, which Classic takes from its robot cache.

The consumer is the later change that ports Classic's sandbox to the bridge and closes the register entry `raw-java-file-access-not-sandboxed` and `FIO-004`. This finding says the port is cheap in robots and expensive in machinery: it needs a robot class loader in the runtime, a port of the checked classes, and a decision on the robots Classic 1.12.0 refuses.

The same reading corrects one sentence of `AN-735`: the bridge's harnesses do not exercise Classic's verifier. The tier-3 harness accepts only the Classic versions LiteRumble allows as clients, which end at 1.11.1, and the installed Classic is 1.11.1; both run robots under the `SecurityManager` alone.

## Control

The spike was first run on Classic's own attack robots from its test suite (`tested.robots`), packed into a control jar. Each attack that Classic's design refuses at load, such as sockets, processes, class loaders, thread groups, system properties and the AWT, was refused at load. The file and reflection attacks that Classic handles by rewriting, such as `FileAttack`, `FileOutputStreamAttack` and `ReflectionAttack`, loaded, as they must, since Classic stops them when the rewritten call runs. So the spike applies Classic's rules as Classic does.

Running the spike first with a host class loader that could not load Classic's API classes and then with one that could, after checking that `robocode.AdvancedRobot` loaded from `robocode.api-1.12.0.jar`, gave identical results for the collection and the control.

## Conditions

The analysis was made on 2026-12-13. Classic Robocode's `RobotClassRewriter` and `RobotClassVerifier` were taken unchanged from tag `v1.12.0`; they are identical at `v1.13.0`. They ran on JDK 26 with Classic's `robocode.api-1.12.0.jar` as the host API. The control robots were compiled from the Classic repository at `27882220c`. The bridge was read at `b5d2f62`. The rumble collection is compat-test's `collection_dir`; its jars were only read (`C-007`). This is a prepared environment: it needs the Classic repository with its test robots built, Classic's API jar, and the collection.

A robot is a `robot.classname` named in a `.properties` file of a jar, including a member robot of a team jar. Each robot was checked from its main class through every robot class that the main class reaches through class constants. The main class bounds the check from below, since Classic loads it first; the reachable classes bound it from above, since Classic loads a class only when the robot first uses it. The exposure flags are static too: a flag means that a reachable class refers to that API, not that the code runs in a battle. Robots are counted once per division, so a robot that appears in several divisions appears several times in the evidence.

## What was tried and rejected

Checking every class in a jar was rejected: jars that bundle libraries would be refused for library classes the robot never loads. Running battles to count threads was left out of this spike: the static check finds the robots that start threads at all, and those are few enough to run one by one when the port needs the number.

## What was not established

Whether `zh.UnderDog`, `morbid.MorbidPriest` and `inonit.robocode.javascript.MyFirstRobot` run on Classic 1.11.1 today, where only the `SecurityManager` judges them, was not checked. If they do, a faithful port takes from the bridge robots that LiteRumble's Classic still runs, and the port needs a decision on that. Whether the flagged file and reflection calls run in battles was not measured. Whether any robot exceeds Classic's thread limit was measured later, by `AN-737`: none of the robots that start threads does.

## Evidence

[`AN-736-classic-sandbox-port-exposure-evidence.zip`](AN-736-classic-sandbox-port-exposure-evidence.zip) holds the spike, the script that packs the control jar, the per-robot results for the collection and the control, and a summary derived from them.
