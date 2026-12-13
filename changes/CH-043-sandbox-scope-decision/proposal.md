---
id: CH-043
type: change
status: open
links: [REG-001, IDR-007, AN-729, CAP-004, C-005, G-001]
title: Mark the missing robot sandbox as an open difference and correct the reason the corpus gave for it
---

# The robot sandbox is an open difference

## Why

The deviation register ([REG-001](../../docs/parity/deviation-register.md)) marks `raw-java-file-access-not-sandboxed` as deliberate, with [IDR-007](../../docs/decisions/IDR-007-fio-004-stays-draft-no-securitymanager.md) as its decision. The entry covers raw Java file access, threads, reflection and sockets, and IDR-007 decides only the file part. The maintainer first chose on 2026-12-13 to record a decision for the rest.

Writing that decision showed that its reason does not hold. The corpus said that Classic's sandbox rests on a `SecurityManager`, which JDK 24 removed, so the bridge cannot reproduce it. Classic 1.11.2 and later, which include the reference version 1.12.0, enforce the sandbox on JDKs without a `SecurityManager`: they verify a robot's bytecode before loading it, rewrite its file and reflective calls into checked ones, and count its threads every turn. The bridge does none of these, but nothing stops it. The maintainer then chose to record no decision, to mark the whole entry open, to correct the reason wherever the corpus gives it, and to leave porting Classic's mechanisms to a later change. The open questions record both choices.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode ([G-001](../../docs/goals/G-001-legacy-robots-behave-the-same-on-tank-royale.md)), which the deviation register reports against; no plan milestone covers it.

## What changes

- A new analysis, `AN-735`, records how Classic 1.11.2 and later enforce the sandbox without a `SecurityManager` and that the bridge has no counterpart.
- The register entry `raw-java-file-access-not-sandboxed` becomes open, cites `AN-735` beside `AN-729`, and loses its decision.
- `IDR-007` keeps its decision, that `FIO-004` stays in draft, and corrects its reason: the bridge does not yet confine raw file access as Classic does, rather than cannot. Its title changes to match.
- Every live carrier of the old reason is corrected: the architecture overview, CAP-004's README, criteria and design, `C-005`, `P-001`'s prose and its row for the dropped milestone `M-122`, and AN-729's consumer sentence.

The guide and the changelog already state the limit and tell users to run jars they trust; they do not change. No criterion, constraint rule, plan promise or code changes.

## Challenge

The assumption most likely to fail is that Classic's newer mechanisms are the sandbox the bridge should be measured against. The bridge's two-engine harness runs Classic on JDK 23 or older, where Classic may still use its `SecurityManager`, so the harness may never see the verifier. That does not change what Classic enforces: on either JDK a robot that writes a raw file, opens a socket or calls `setAccessible` is stopped, and on the bridge it is not, so the difference is real either way. The cheapest test was reading Classic's source for each mechanism, which `AN-735` records.

The credible alternative was the maintainer's first choice, a decision that the bridge does not reproduce the sandbox. It would keep the register's list of open differences shorter, but on a reason the reference version disproves, and a deliberate entry tells a reader the gap is settled when Classic shows how to close it.

An implementation could meet every line here and still fail the maintainer if a carrier of the old reason were missed, leaving one document saying the gap cannot be closed. The guard is the search the change made for the claim across `docs`, the guide and the changelog, which the handoff reports.

## Identity allocation

`CH-043`, `IDR-011` and `AN-735` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`. `IDR-011` was reserved for the decision the change first proposed and is not used.
