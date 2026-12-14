---
id: AN-735
type: analysis
status: active
links: [CAP-004, C-005, IDR-012, AN-729, REG-001]
carried-by: [REG-001, IDR-012]
title: Classic enforces its robot sandbox without a SecurityManager by verifying and rewriting robot bytecode and counting robot threads, which the bridge does not
provenance: inferred
reversal-cost: low
---

# Classic's sandbox without a SecurityManager

## Finding and consumer

The bridge's records said that Classic's sandbox for raw file access, threads, reflection and sockets rests on a `SecurityManager`, which JDK 24 removed, so the bridge cannot reproduce it (`IDR-007`, `AN-729`, the architecture overview, `C-005`, CAP-004). That is true of Classic up to 1.11.1. It is not true of Classic 1.11.2 and later, which include the bridge's reference version, 1.12.0. Those releases enforce the sandbox by other means, which they apply on every JDK whenever Robocode's security is on, and so also on JDK 24 and later, where no `SecurityManager` exists:

- **Bytecode verification.** `RobotClassVerifier` checks every robot class before the robot's class loader defines it (`RobotClassLoader`). A class may use only classes from listed packages, and none of a list of denied members. A class that breaks either rule is refused with a `SecurityException`, so the robot does not load. `java.net` is not a listed package, so a robot that opens a socket is refused. The denied members include every `setAccessible` in `java.lang.reflect`, and any constructor of the file stream classes that the rewriter below has not already replaced.
- **Bytecode rewriting.** `RobotClassRewriter` rewrites a robot's calls to the `java.io.File` methods that read or change files, and its reflective calls such as `Method.invoke` and `Field.get`, into calls that first check whether the robot may do that (`robocode.util.RobotFileAccess`, `robocode.util.RobotReflection`). It replaces the construction of `FileInputStream`, `FileReader` and `ObjectInputStream` with checking subclasses, and the construction of `FileOutputStream` and `FileWriter` with subclasses whose constructors stop the robot, so the robot is stopped when it tries to open the file for writing. A robot that holds such a write in code it never runs therefore still loads and runs, as it did under the `SecurityManager`. The rewrite runs before the verification.
- **A per-turn thread count.** `RobotThreadManager.checkThreadCount` counts the threads in the robot's thread group every turn. A robot with more than five besides its run thread has its energy drained and is punished for a security violation, and its extra threads are interrupted.

Classic introduced all three in `f35392b24` and `6c4aa7c55` (2026-10-30, released in 1.11.2), the first under security advisory GHSA-h2ch-39mm-r68h. The bridge does none of them: it has no class verification, rewrites only robots' endless run loops, and does not count threads.

The consumer is the deviation register: its entry `raw-java-file-access-not-sandboxed` was deliberate under `IDR-007` on the reason this finding contradicts, so it becomes open. `IDR-007`'s reason is corrected to match. Porting Classic's verifier, rewriter and thread count to the bridge is left to a later change.

## Conditions

The analysis was made on 2026-12-13 by reading the Classic Robocode source at `27882220c` on its main branch, the tags that contain the two commits (`v1.11.2`, `v1.12.0`, `v1.13.0`), and the bridge's runtime and wrapper at `7033dc5`. No battle was run and no attack robot was tried against either engine.

## What was not established

Classic 1.12.0 applies the verifier and rewriter on JDKs older than 24 too, alongside the `SecurityManager` (`RobotClassVerifier`'s documentation says so, and `RobotClassLoader` gates both only on Robocode's security setting). There, for a raw `FileOutputStream` or `FileWriter`, the rewritten constructor stops the robot before the stream is opened, so the `SecurityManager` never sees the write. The bridge's harnesses exercise neither: they run Classic 1.11.1, the newest version LiteRumble accepts as a client, which has only the `SecurityManager` (`AN-736`). Which mechanism stops the access that is not rewritten, such as threads beyond the limit, was not established. How many rumble robots would be refused by Classic's verifier, and so could not run on Classic 1.12.0 on a current JDK, was not measured. That number matters to a port: a verifier that refuses a robot Classic of its own day accepted would stop a robot from running at all.
