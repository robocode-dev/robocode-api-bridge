---
id: CAP-010
type: capability
status: active
links: [G-001, CAP-004, C-005, IDR-012, IDR-013, PDR-010, ARCH-002, AN-735, AN-736]
goal: G-001
title: Robot code sandbox
provenance: inferred
reversal-cost: low
---

# CAP-010 — Robot code sandbox

Classic Robocode 1.12.0 keeps robot code inside a sandbox without a `SecurityManager`. It rewrites every robot class as it loads, turning file, reflection and similar calls into calls that check what the robot may do, and then verifies the class against an allowlist, refusing one that uses anything else (`AN-735`). This capability is that sandbox in the bridge: a class loader for the robot's classes that rewrites and verifies them with Classic's own code, the checked classes the rewritten calls go to, and the punishment Classic gives a robot that breaks the rules.

## Why it exists as its own capability

The bridge used to load robots from the system class path, where a robot could write files anywhere, open sockets, start processes and use reflection on anything. `CAP-004` confines the Classic file APIs only. Classic stops the rest, and the bridge's robots are Classic's robots, so a robot that Classic stops must be stopped here too, and a robot that Classic runs must run. The bridge follows Classic 1.12.0's rules exactly (`IDR-012`).

## What it covers

- Loading every robot class through the robot class loader, which rewrites and then verifies it as Classic does, and keeps the bridge's own classes and libraries out of the robot's reach.
- Classic's checked classes in `robocode.util`, with the checks behind them: a robot may change files only directly in its data directory, read files only there or under its root package directory, and use reflection only on its own classes or on members Classic's verifier allows.
- Classic's per-turn thread limit, which stops a robot with more than five threads besides its run thread. The Bot API owns the thread the robot runs on and its thread group, so the bridge tells the robot's threads apart by the class loader they inherit from it (`IDR-013`).
- Classic's response to a violation: a `SYSTEM:` message, a `SecurityException` to the robot, and a disabled robot.

## What it does not cover

Draining a disabled robot's energy, as Classic does. Tank Royale gives a bot no way to set its energy, and the deviation register lists the difference as open.

## Status

`active`. `SBX-001` to `SBX-006` are proven. The code copied from Classic keeps its EPL 1.0 license (`PDR-010`).
