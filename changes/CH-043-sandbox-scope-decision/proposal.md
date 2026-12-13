---
id: CH-043
type: change
status: open
links: [REG-001, IDR-007, AN-729, CAP-004, C-005, G-001]
title: Record the decision not to sandbox robot reflection and sockets, and register the missing thread limit as open
---

# A decision for the rest of Classic's sandbox

## Why

The deviation register ([REG-001](../../docs/parity/deviation-register.md)) marks `raw-java-file-access-not-sandboxed` as deliberate, with [IDR-007](../../docs/decisions/IDR-007-fio-004-stays-draft-no-securitymanager.md) as its decision. The entry covers raw Java file access, threads, reflection and sockets. IDR-007 decides only the file part: it keeps `FIO-004` in draft because Classic blocks a raw file write with a `SecurityManager` the bridge cannot have. Threads, reflection and sockets are scoped out only in the architecture overview's prose, which IDR-007 quotes as context. [PDR-008](../../docs/decisions/PDR-008-deviation-register-judgment-rules.md) makes an entry deliberate only through a decision, so three quarters of this entry are deliberate without one. A direct correction to [AN-729](../../docs/analysis/AN-729-raw-java-file-access-is-not-sandboxed.md) in `7033dc5` exposed the gap.

The maintainer chose on 2026-12-13 to record a decision. Writing it showed that the reason does not hold for threads: since 1.11.2, Classic counts a robot's threads every turn without a `SecurityManager`, drains the energy of a robot with more than five besides its run thread, and interrupts the extra threads. The bridge's reference Classic is 1.12.0. The maintainer then chose to narrow the decision to reflection and sockets and to register the thread limit as an open difference, to be fixed in a later change with its own criterion.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode ([G-001](../../docs/goals/G-001-legacy-robots-behave-the-same-on-tank-royale.md)), which the deviation register reports against; no plan milestone covers it.

## What changes

- A new implementation decision, `IDR-011`: the bridge does not reproduce Classic's refusal of a robot's reflective access and sockets. Classic refuses them only through its `SecurityManager` and security policy, which JDK 24 removed, the same reason IDR-007 gives for file writes, and Classic itself no longer refuses them on JDK 24 or later. The bridge states the limit to users instead, who are told to run only jars they trust.
- A new analysis, `AN-735`, records the thread limit Classic enforces every turn and the bridge does not.
- The register entry `raw-java-file-access-not-sandboxed` names both decisions and no longer covers threads. A new open entry, `robot-thread-limit-not-enforced`, covers the thread limit.
- The architecture overview and CAP-004's README cite `IDR-011` for reflection and sockets, `IDR-007` for raw file access, and name the thread limit as an open difference.
- AN-729's consumer sentence names both decisions and the open thread entry.

The guide and the changelog already state the limit, without identities, and do not change. No criterion, constraint or code changes.

## Challenge

The assumption most likely to fail was that the `SecurityManager`'s removal is the whole reason the rest of the sandbox cannot be kept. The cheapest test was to read how Classic enforces each restriction today, and it failed for threads, which is why the change was narrowed. For reflection and sockets it holds, though a robot jar's bytecode could still be rewritten to route `setAccessible` or socket creation through checks, as the wrapper already rewrites run loops. The decision does not attempt that: it would rewrite robot code beyond what the bridge needs to run a robot, Classic itself no longer refuses these on current JDKs, and a rewrite that misses a path is a sandbox that looks closed and is not. It says what would reopen it: a confirmed robot in the collection that harms its host through one of these paths.

An implementation could meet every line of this change and still fail the maintainer if the decision read as a claim that the limit is harmless. The guard is that the decision states the risk the user carries and keeps the user-facing warning as the remedy.

## Identity allocation

`CH-043`, `IDR-011` and `AN-735` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
