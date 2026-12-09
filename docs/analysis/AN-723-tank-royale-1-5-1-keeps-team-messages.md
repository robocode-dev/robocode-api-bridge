---
id: AN-723
type: analysis
status: active
links: [CAP-006, C-002, AN-721, AN-722, AN-726]
title: The Tank Royale 1.5.1 candidate keeps every team message when robots skip turns, where 1.5.0 loses some
provenance: inferred
reversal-cost: low
---

# Team messages with the Tank Royale 1.5.1 candidate

## Finding and consumer

A team message sent through the bridge could be lost with Tank Royale 1.5.0 and older when the sending robot was too slow for a turn and its next intent reached the server first: the server replaced the stored intent's team messages with the next intent's list. This analysis originally said that Classic Robocode never loses a team message; [AN-726](AN-726-classic-late-sender-repeats-or-loses-team-messages.md) later found that Classic can lose or repeat the team messages of a sender that is late for a turn. The cause was corrected in Tank Royale (its CH-122) for the 1.5.1 release, and the bridge's guide and changelog name the loss as a limitation of 1.5.0 and older.

This record shows, before Tank Royale 1.5.1 is published, that the correction holds through the bridge. Its consumer is the maintainer's decision to publish Tank Royale 1.5.1, and later the bridge's deviation register (P-001, M-155), where the loss is a closed entry once 1.5.1 is published. It follows the repository rule that a new Tank Royale 1.x release is checked against the bridge, using a local build of the release candidate as that rule allows.

## Conditions

All runs took place on 2026-12-05 on the maintainer's Windows 11 machine, which was idle for the runs, with the bridge at `e0b4f80` and Maven Central's Tank Royale Bot API 1.5.0 (SHA-256 `a7d0229942111376a9fc645b8622d71258a4ad31ed9ffea1d4a15249bb45dfdc`). The 1.5.1 candidate runner was built from Tank Royale `main` at `35dab9a71`, the content intended for 1.5.1, with SHA-256 `06a556176014d3269bf743a4a0894bcd5b0de6986a1b34057392394fcba8b68b`. The published 1.5.0 runner had SHA-256 `c61e3d32c6af1de2c27572f37a09c794417833f523515953c96878ebaab58bc3`.

## Observations

**Two-engine conformance.** The full tier-2 suite ran three times in sequence with the 1.5.1 candidate runner. All three passed all 47 tests with none skipped. The blocking team-message test (TEAM-002) had lost messages in a part of the full runs with the published 1.5.0 runner. Passing runs alone do not show the correction, because a run in which no robot skips a turn cannot lose a message.

**Forced skipped turns.** To make skipped turns certain, the blocking team-message battle of TEAM-002 was run on its own through the compatibility harness with a Tank Royale turn timeout of 3 ms (`--turn-timeout-micros 3000`) for 10 rounds. Each battle holds two teams, each sending 8 phases of messages per round, so 160 messages are due. The probe records each message as delivered on the next turn, delivered late after a skipped turn, or an error for a missing, duplicated or misordered message, and records every skipped turn. The battles alternated between the runners:

| Run | Runner | Skipped turns | Next turn | Late | Lost or out of order |
|---|---|---|---|---|---|
| 0 | 1.5.1 candidate | 43 | 154 | 6 | 0 |
| 1 | published 1.5.0 | 43 | 140 | 5 | 10 |
| 1 | 1.5.1 candidate | 25 | 156 | 4 | 0 |
| 2 | published 1.5.0 | 34 | 147 | 5 | 7 |
| 2 | 1.5.1 candidate | 35 | 152 | 8 | 0 |
| 3 | published 1.5.0 | 32 | 154 | 6 | 0 |
| 3 | 1.5.1 candidate | 35 | 156 | 4 | 0 |

With the 1.5.1 candidate every one of the 160 messages arrived in each of the four battles, despite 25 to 43 skipped turns. With the published 1.5.0 runner messages were lost in two of three battles: the receiver missed, for example, both messages sent from the sender's status handler in turn 17, after which every later message of that round was out of order. A message delayed by a skipped turn arrives late on both runners, as it does in Classic Robocode.

## Limits

Only Windows was exercised, with one probe battle and a few runs per runner. The forced 3 ms turn timeout is far below Tank Royale's default and exists only to make skipped turns certain. The candidate runner is a local build; the evidence carries over to the published 1.5.1 runner only if it is built from the same Tank Royale revision, which the standing release check confirms after publication.
