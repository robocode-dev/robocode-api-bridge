---
id: PDR-008
type: decision
status: verified
author: agent
accepted-by: [Flemming N. Larsen]
links: [REG-001, P-001, M-155, CAP-007, PDR-001, PDR-003]
title: Close a register entry only when a test proves the fix in every supported release, and keep an unexplained one-engine robot error open
---

# PDR-008 — When the deviation register calls a difference closed

## Decision

The deviation register ([`REG-001`](../parity/deviation-register.md)) calls a difference between Classic and the bridge closed only when it is resolved for every user, on every Tank Royale release the bridge supports. Three rules follow.

1. **A fix needs a test.** An entry is closed only when it names the change that fixed the difference and at least one test whose assertions check the fixed behaviour. A difference that a commit fixed but no test proves stays open, and the entry names the fix. Writing that test is ordinary regression work that closes the entry.
2. **An upstream fix covers only the releases that have it.** A difference fixed in a Tank Royale release stays open while an older Tank Royale release the bridge supports still has it, and its user-facing limit names the release that fixes it. It closes when the oldest supported release has the fix and a bridge test proves the behaviour.
3. **A robot's own error is not the end of a diagnosis.** When a robot's own code fails on one engine only and nobody has located what the engines deliver differently, the difference is open. It is classified as the robot's own fault, with no difference recorded, only when the same fault occurs on both engines.

## Why

The register exists so that the project and its users can trust what it says is resolved. A fix without a test can regress unnoticed, and an old bug that returns would then be invisible because the register calls it closed. Users run the bridge with any Tank Royale release it supports, from the minimum the guide names, not only the newest, so a fix they do not have is not resolved for them. A robot's code is always where the failing frame is, so blaming the robot whenever its frame fails would hide every case where the engines feed it different input; a fault that only one engine provokes points to an input the engines deliver differently.

## Alternatives not chosen

Closing an entry on the fixing commit alone would make the register agree with the commit history, but it would treat an unproven fix as resolved, and the register would stop showing which fixes rest on evidence. Closing an upstream difference when the newest Tank Royale release has the fix would match the latest release but misstate the limits of users on older supported releases. Classifying every failure in a robot's own code as the robot's fault would shrink the open list, which is the failure the register is meant to prevent.

## Consequences

The open list includes fixes that are only waiting for a test, so the number of open entries is not a count of unfixed bugs; each such entry names its fix. HARN-009 enforces the first rule by refusing a closed entry that names no existing test. The second and third rules are applied by whoever classifies an analysis or writes an entry, and are checked in review.

## Approval

Flemming N. Larsen explicitly approved this decision in the 2026-12-11 collaboration, after accepting the change that recorded it.
