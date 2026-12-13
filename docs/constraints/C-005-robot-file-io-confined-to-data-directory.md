---
id: C-005
type: constraint
status: active
links: [CAP-004, CAP-010]
title: A robot reads and writes only inside its own data directory
source: Classic Robocode's robot sandbox, which every rumble robot was written against
enforcement: machine
provenance: verified
---

# C-005 — A robot reads and writes only inside its own data directory

Classic Robocode confines all robot file I/O reached through `getDataFile`/`getDataDirectory` to the robot's own data directory. A robot that names a root-relative path through that surface does not fail; the engine re-roots that path inside the robot's data directory and the write lands there. A true drive-letter-absolute name (`C:\...` on Windows) is a narrower case: neither classic's own merge nor this bridge's re-roots it, and both fail the write rather than redirecting or escaping (`CAP-004/design.md` has the detail). Classic separately blocks a raw `java.io` call that bypasses the `getDataFile` surface entirely, confined path or not: through a JVM `SecurityManager` and, from 1.11.2 on, also by verifying and rewriting robot bytecode on every JDK (`AN-735`).

## Why this binds rather than merely being desirable

Robots depend on the redirection. A robot that writes to a root path is not attempting to escape — it is a robot whose author relied on the engine to place the file, because under classic the engine always did. Running it without the redirection turns working code into a robot that throws on every save, and one such bot in the collection produced access-denied errors in the thousands during a single battle before `CH-009`.

It is also a safety rule, and the safety and fidelity readings point the same way. Classic sandboxes robot I/O because robot jars are downloaded from the internet and run unmodified. The bridge runs the same untrusted jars, on the same machines.

Note which direction the parity argument runs here. `G-001` says classic is right by definition; the bridge is not free to be *more* permissive than classic because permissiveness looks harmless in a battle report. A robot that successfully writes outside its data directory produces no error at all, so nothing in the current instrument would ever report it.

**Checked by:** `FileRedirectionConformanceTest` (`FIO-001`, `FIO-002`) and `FileQuotaConformanceTest` (`FIO-003`), run under `ARCH-003`'s conformance tier on both engines, for the redirection and quota rules `RobotData.getDataFile`/`getDataDirectory` and `RobocodeFileOutputStream` enforce; and `SandboxConformanceTest` (`FIO-004`) for a raw `java.io` call, which the robot code sandbox (`CAP-010`) rewrites into Classic's checked calls and refuses as Classic 1.12.0 does.
