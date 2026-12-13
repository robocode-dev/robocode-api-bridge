---
id: IDR-007
type: decision
status: inferred
author: agent
accepted-by: []
links: [CAP-004, C-005, AN-735]
title: FIO-004 stays @draft until the bridge confines raw file access the way classic does
---

# IDR-007 — `FIO-004` stays `@draft` until the bridge confines raw file access the way classic does

## Decision

`CH-009` closes `FIO-001`, `FIO-002`, and `FIO-003` but leaves `FIO-004` `@draft`. Confinement is implemented at the one point this bridge controls — `RobotData.getDataFile`/`getDataDirectory`, matching classic's `RobotFileSystemManager.getDataFile` in its re-rooting (deliberately deviating from classic's own asterisk/`..` check order, per `CAP-004/design.md`, because classic's order lets a name like `".*."` collapse into a traversal after its own check passes) — but that is not what classic's own `FIO-004` evidence tests. Neither of classic's conformance robots named in `CAP-004`'s original evidence plan can be ported as positive evidence under this bridge.

## Context

Both `tested.robots.FileAttack` and `tested.robots.FileOutputStreamAttack` are attack robots that classic's own test suite (`TestFileAttack`, `TestFileOutputStreamAttack`) expects to be *blocked*, not to succeed:

- `FileAttack` opens `java.io.FileOutputStream`/`FileInputStream` on arbitrary paths with no call to `getDataFile` at all.
- `FileOutputStreamAttack` calls `getDataFile("test")` first — obtaining a path already inside the robot's own data directory — and then opens a raw `java.io.FileOutputStream` on that resolved `File`. `TestFileOutputStreamAttack` asserts `expected = AccessControlException.class` up to classic 1.11.1; from 1.11.2 on it asserts that the robot is punished with the message "You must use a RobocodeFileOutputStream or RobocodeFileWriter". Either way classic blocks this too, even though the path is already confined.

Reading `RobocodeSecurityPolicy.impliesRobotFileWrite`: the block is unconditional on path. `checkRobotFileStream()` only returns `true` for a write that originates from `ThreadManager.createRobotFileStream` — i.e., a `RobocodeFileOutputStream` construction — regardless of where that write lands; a raw `java.io.FileOutputStream`, confined path or not, is denied because it never goes through that gate. Building this probe against the bridge and running it on both engines (`compat-test`, both directions) confirms this empirically: classic stops the write (with an `AccessControlException` from its `SecurityManager` up to 1.11.1, and from 1.11.2 on with a `SecurityException` and a security-violation punishment from the rewritten stream); the bridge, lacking any `SecurityManager`, does not, so the probe cannot serve as `FIO-004` evidence either way — succeeding on the bridge would not demonstrate confinement, and failing to reproduce classic's block is the exact gap this decision documents.

JDK 24 removed `SecurityManager`. Classic from 1.11.2 on, including the reference version, enforces the same block without one, on every JDK: it rewrites the robot's construction of `FileOutputStream` and `FileWriter` into subclasses that stop the robot as soon as it runs that construction, that is, when it tries to open the file for writing, and its `java.io.File` calls into checked ones ([AN-735](../analysis/AN-735-classic-sandbox-without-securitymanager.md)). The bridge does neither. Blocking a raw `java.io` call irrespective of the path it targets is therefore a gap of the same shape as the rest of classic's sandbox, which `docs/architecture/README.md` names as open, not a corner of the path-redirection work `CAP-004`'s design describes.

## Why this way

Closing `FIO-004` without the mechanism it actually depends on would either narrow the criterion's wording to match what got built — misrepresenting what classic guarantees, since classic's promise is broader than "resolved paths are re-rooted" — or claim evidence a bridge probe cannot honestly produce. Leaving it `@draft` states the gap instead of hiding it inside a passing test. Porting classic's bytecode verification and rewriting to the bridge's wrapper could close it; that is separately-scoped work, like the rest of classic's sandbox.

## Consequences

`C-005`'s promotion out of agent enforcement is partial: the redirection and quota rules it names (`FIO-001`–`FIO-003`) are now machine-enforced, but the broader "reads and writes only inside its own data directory" claim remains judgment-held for the raw-`java.io` case, same as before this change. `CAP-004`'s design and criteria record the narrower, achieved scope; the residual is named rather than implied closed.
