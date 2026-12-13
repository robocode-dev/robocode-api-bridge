---
id: CH-043
type: change
status: open
links: [REG-001, IDR-007, AN-729, CAP-004, C-005, G-001]
title: Record the decision not to sandbox robot threads, reflection and sockets
---

# A decision for the rest of Classic's sandbox

## Why

The deviation register ([REG-001](../../docs/parity/deviation-register.md)) marks `raw-java-file-access-not-sandboxed` as deliberate, with [IDR-007](../../docs/decisions/IDR-007-fio-004-stays-draft-no-securitymanager.md) as its decision. The entry covers raw Java file access, threads, reflection and sockets. IDR-007 decides only the file part: it keeps `FIO-004` in draft because Classic blocks a raw file write with a `SecurityManager` the bridge cannot have. Threads, reflection and sockets are scoped out only in the architecture overview's prose, which IDR-007 quotes as context. [PDR-008](../../docs/decisions/PDR-008-deviation-register-judgment-rules.md) makes an entry deliberate only through a decision, so three quarters of this entry are deliberate without one. A direct correction to [AN-729](../../docs/analysis/AN-729-raw-java-file-access-is-not-sandboxed.md) in `7033dc5` exposed the gap.

The maintainer chose on 2026-12-13 to record a decision rather than split the entry and leave the rest as an open difference.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode ([G-001](../../docs/goals/G-001-legacy-robots-behave-the-same-on-tank-royale.md)), which the deviation register reports against; no plan milestone covers it.

## What changes

- A new implementation decision, `IDR-011`: the bridge does not reproduce Classic's restrictions on a robot's threads, reflection and sockets. Classic enforces them through its `SecurityManager` and security policy, which JDK 24 removed and current JDKs cannot run, the same reason IDR-007 gives for file writes. The bridge states the limit to users instead, who are told to run only jars they trust. Reproducing part of it by other means, such as bytecode instrumentation of robot jars, is a separate change if ever wanted.
- The register entry `raw-java-file-access-not-sandboxed` names both decisions.
- The architecture overview and CAP-004's README cite `IDR-011` for threads, reflection and sockets, and `IDR-007` for raw file access.
- AN-729's consumer sentence names both decisions.

The guide and the changelog already state the limit, without identities, and do not change. No criterion, constraint or code changes.

## Challenge

The assumption most likely to fail is that the `SecurityManager`'s removal is the whole reason the rest of the sandbox cannot be kept. Threads, reflection and sockets could in part be limited without it: a robot jar's bytecode could be rewritten to route `Thread` construction, `setAccessible` or socket creation through checks, as the wrapper already rewrites run loops. The credible alternative is therefore to leave the difference open as a gap that could still be closed, by splitting the entry. The cheapest test is to ask whether such rewriting is wanted at all: it changes robot bytecode beyond what the bridge must rewrite to run a robot, and a rewrite that misses a path is a sandbox that looks closed and is not. The decision records that the bridge does not attempt it now and says what would reopen it: a confirmed robot in the collection that harms its host through one of these paths.

An implementation could meet every line of this change and still fail the maintainer if the decision read as a claim that the limit is harmless. The guard is that the decision states the risk the user carries and keeps the user-facing warning as the remedy.

## Identity allocation

`CH-043` and `IDR-011` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
