---
id: DES-004
type: design
status: active
links: [CAP-004, IDR-002, IDR-012, CAP-010, ARCH-002, C-005]
title: Robot file I/O sandboxing — design
provenance: verified
---

# CAP-004 — design

## What existed before this capability

`RobocodeFileOutputStream` and `RobocodeFileWriter` are reproduced in the frozen `robocode.*` surface with their classic signatures. Before `CH-009`, `RobotData.getDataFile` resolved a robot-supplied name with `java.nio.file.Path#resolve`, which returns an absolute argument unchanged rather than re-rooting it — the opposite of classic's redirection. The documented 200000-byte data directory size cap was documented only.

`getDataDirectory` was already changed, ahead of this capability, to resolve through the same robot data lookup `getDataFile` uses, so the two agree about where the robot's directory is (`IDR-002`). That removed a disagreement; it did not add confinement.

## The design that is implemented

One resolution point, used by everything that reaches the filesystem through it: `RobotData.getDataFile`, matching classic's `RobotFileSystemManager.getDataFile` rather than inventing a new scheme.

- Asterisks are stripped from the supplied name **first**.
- `..` anywhere in the *stripped* name is then rejected with a `java.security.AccessControlException` ("no relative path allowed") — classic's own `AdvancedRobotProxy.getDataFile` throws the same exception for the same reason, so a robot that already handles it on classic behaves the same way here. Classic itself checks `..` on the raw name *before* its `RobotFileSystemManager.getDataFile` strips asterisks, which lets a name like `".*."` collapse into `".."` after passing the check — a real escape in classic. This design deliberately checks the stripped name instead: `C-005`'s safety rationale (untrusted jars, run unmodified) permits the bridge to be stricter than classic here, and no legitimate robot's behavior depends on encoding a traversal past an asterisk.
- The remaining name is merged against the data directory with `new File(directory, name)` — `java.io.File`'s merge, not `java.nio.file.Path#resolve` — because `File`'s system-dependent handling of a root-relative or drive-relative child is what re-roots it inside the parent instead of overriding it. A true drive-letter-absolute name (`C:\...` on Windows) is not re-rooted by this merge in classic either; matching classic's own mechanism exactly, warts included, is the fidelity-correct choice over inventing a stronger guarantee classic does not make.
- `RobocodeFileOutputStream`'s `String` constructor opens whatever path it is given verbatim (`new FileOutputStream(fileName, append)`), matching classic's `ThreadManager.createRobotFileStream`. It does **not** call `getDataFile` again: a `File` obtained from `getDataFile` is already resolved, and re-resolving an already-absolute path through the same `File`-merge logic re-roots it under itself, corrupting the path. This was the first shape this change's implementation took, and the conformance run against both engines is what surfaced it (see `FileRedirectionConformanceTest`'s history in `CH-009`).

The quota is enforced at the same layer regardless of how a stream's path was obtained: `RobotData` tracks bytes charged against the 200000-byte cap (seeded from the existing data directory's contents at startup, matching classic's `initializeQuota`), and `RobocodeFileOutputStream.write` charges each write before performing it, closing the stream and raising the same `IOException` message classic raises when the charge would exceed the cap. The charge happens before the underlying write, so a write that itself then fails (disk full, I/O error) leaves those bytes charged against the quota anyway; this matches classic's own `RobotFileOutputStream.write` ordering and is not worth a second code path to reverse for a fault a robot's data-directory write essentially never hits in practice.

`RobotData` also tracks the five simultaneously open robot file streams that classic's `RobotFileSystemManager` permits. Construction reserves a slot after the underlying file opens, refusal uses classic's `SecurityException` message, and closing releases the slot exactly once so a later stream can open.

**The robot is not told about redirection.** Classic redirects silently, and a robot that discovers it has been redirected — by an exception, or by reading back a path — behaves differently from the robot that ran on classic.

## What this design does not cover, and why

Classic also blocks a raw `java.io.FileOutputStream`/`FileInputStream` unconditionally on path — even one already confined to the robot's own data directory — through a JVM `SecurityManager` and, from classic 1.11.2 on, also by verifying and rewriting robot bytecode, which works on JDKs without one (`AN-735`). Both of classic's own `FIO-004` evidence robots (`FileAttack`, `FileOutputStreamAttack`) depend on that block, not on path resolution, so this design's resolver cannot satisfy `FIO-004` alone. The robot code sandbox (`CAP-010`) rewrites a robot's raw file streams into Classic's checked ones, which refuse them as Classic does, and `SandboxConformanceTest` proves `FIO-004` with both robots on both engines.

## Evidence

`FileRedirectionConformanceTest` (`FIO-001`, `FIO-002`), `FileQuotaConformanceTest` (`FIO-003`), and `FileStreamLimitConformanceTest` (`FIO-005`) run probes on both engines under `ARCH-003`'s conformance tier, giving `C-005` machine enforcement for the redirection, quota, and stream-limit rules. `SandboxConformanceTest` (`FIO-004`) covers the raw-`java.io` case through `CAP-010`.
