---
id: IDR-012
type: decision
status: inferred
author: agent
accepted-by: []
links: [CAP-010, CAP-004, C-005, REG-001, AN-735, AN-736, IDR-013]
supersedes: [IDR-007]
title: The bridge sandboxes robot code by Classic 1.12.0's rules, with no exceptions
---

# IDR-012 — The bridge sandboxes robot code by Classic 1.12.0's rules, with no exceptions

## Decision

The bridge rewrites and verifies every robot class by Classic 1.12.0's rules, with Classic's own rewriter and verifier, and refuses exactly what Classic 1.12.0 refuses. It makes no exception for a robot that LiteRumble's Classic, 1.11.1, still runs. A refused robot is disabled as Classic disables it (`CAP-010`).

This also closes what `IDR-007` kept open: a raw `java.io` file stream is stopped irrespective of its path, as Classic stops it, so `FIO-004` is proven and `IDR-007` is spent.

## Context

Classic 1.12.0 is the bridge's reference version. It sandboxes robots without a `SecurityManager` by rewriting each robot class as it loads and verifying the result against an allowlist ([AN-735](../analysis/AN-735-classic-sandbox-without-securitymanager.md)). LiteRumble's client still runs Classic 1.11.1, which has only the `SecurityManager` and lets some robots through that 1.12.0 refuses. [AN-736](../analysis/AN-736-classic-sandbox-port-exposure.md) loaded the rumble collection through Classic 1.12.0's verifier and named every robot it refuses.

## Why this way

The bridge's promise is that a robot behaves as on Classic, and Classic means the reference version. An exception list for robots LiteRumble still runs would be a second rule set the bridge invents and maintains, and it would drift from Classic's with every Classic release. Copying Classic's code keeps the rule set Classic's own, so a later Classic release can be followed by copying again.

## Alternatives not chosen

Following 1.11.1, the rumble's version, would keep every rumble robot running, but 1.11.1's rules are its `SecurityManager`, which JDK 24 removed, so the bridge could not reproduce them on every JDK it supports. Following 1.12.0 with a list of exceptions for the rumble robots it refuses keeps those robots running at the cost described above. Verifying every class when the bridge builds the bot, instead of when the robot loads it, needs no class loader but refuses robots for code they never reach, which Classic does not.

## Consequences

The robots Classic 1.12.0 refuses and LiteRumble's Classic runs do not run on the bridge. Their refusals are of the kind the sandbox exists for: `zh.UnderDog`, for one, plays sound through `javax.sound`, which would sound on the machine of whoever runs the battle. The deviation register records their refusal as a deliberate difference under this decision, and `AN-736` names the robots. A robot is disabled rather than drained, because Tank Royale gives a bot no way to set its energy; the register lists that as an open difference. Classic's per-turn thread limit came in a later change, which counts the robot's threads as `IDR-013` describes.

## Approval

Flemming N. Larsen chose on 2026-12-13 to follow Classic 1.12.0 exactly, with no exceptions, before `CH-044` was proposed.
