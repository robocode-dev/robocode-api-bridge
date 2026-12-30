---
id: AN-749
type: analysis
status: active
links: [CAP-010, SBX-004, API-009, TEAM-002]
carried-by: [REG-001]
title: The bridge agrees with Classic 1.14.0, and Classic now refuses an attack robot when it loads it
provenance: inferred
reversal-cost: low
---

# Classic 1.14.0 check

## Finding and consumer

The bridge needs no change for Classic 1.14.0. The published robot API has no member the runtime lacks, and the two-engine tests agree once one test accepts that Classic now refuses an attack robot already when it loads it. Two registered differences are gone in 1.14.0 and one is reduced. The consumers are the version of Classic's API the runtime is compared with, the deviation register, and the guide's compatibility limits.

## Conditions

The checks ran on 2026-12-30 on the maintainer's Windows 11 machine with the bridge at `241dedb`. Classic was the published `robocode-1.14.0-setup.jar` (SHA-256 `3679c460076b752ddc3e854cdb2ff5feefbb46b72cfd36d333dd0fcfaa9186a2`), unpacked into its own directory and run on Java 17. Tank Royale was the published 1.7.0 runner with the 1.5.0 Bot API. The harness refuses Classic versions its LiteRumble list does not name, so 1.14.0 was added to that list in a throwaway worktree only.

## Robot API

`ClassicApiCoverageTest` and the other runtime tests pass with `robocode.api` 1.14.0 as the reference instead of 1.12.0. Classic's class verifier and rewriter, which the bridge copies from 1.12.0, are the same in 1.14.0.

## Two-engine tests

The full suite ran once. Two tests failed.

**An attack robot is refused earlier.** `SandboxConformanceTest` expected `SocketAttack` to be stopped in a battle, as Classic 1.11.1 does. Classic 1.14.0 refuses it while loading it, with "Preventing tested.robots.SocketAttack from being loaded", and then reports that no such robot exists. Its release notes date that check to 1.11.2, and the bridge does the same. The harness now keeps the reason, which only Classic's own log holds, and the test accepts a battle that never started only from Classic and only with that reason. All of the class's tests pass on 1.14.0 and on 1.11.1.

**Team messages in the wrong order, once.** In one round of `StalledReceiverTeamMessageConformanceTest` on Tank Royale, message 1 arrived before message 0. All messages arrived, and the sender was late for one turn. It happened before the receiver's deliberate stall, so it is not the case AN-739 repaired. Thirteen later repeats with Classic 1.14.0 and three with 1.11.1 passed. The cause is not known, and because it did not reproduce it is not in the register.

## Registered differences

| Register entry | On Classic 1.14.0 |
|---|---|
| `bullets-on-one-line-collide` | Bullets on the same line collide, as on Tank Royale |
| `last-shot-below-smallest-bullet` | A robot with less than 0.1 energy cannot fire, as on Tank Royale |
| `classic-late-sender-message-loss-or-repeat` | A late sender's message is no longer repeated, but it can still be lost |

This is taken from Classic's release notes and its own tests for these fixes, not from new battles on the bridge. The entries stay open and name the versions, because older Classic versions still have the differences.

## Not done

The harness's list of Classic versions that LiteRumble accepts is out of date. It names 1.10.3, 1.11.0 and 1.11.1, while LiteRumble accepted 1.12.0 and 1.13.0 on 2026-12-30 and had an open pull request for 1.14.0. Changing the list also means replacing the maintainer's installed 1.11.1, and results measured before and after are then from different Classic versions.
