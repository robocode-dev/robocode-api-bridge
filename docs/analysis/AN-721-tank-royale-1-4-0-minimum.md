---
id: AN-721
type: analysis
status: active
links: [P-002, M-153, CAP-009, CAP-006, IDR-010, C-002, AN-720, C-007]
title: The 1.0.0 jar on the Tank Royale 1.5.0 Bot API passes conformance and runner battles with Tank Royale 1.4.0
provenance: inferred
reversal-cost: low
---

# Tank Royale 1.4.0 evidence for 1.0.0

## Finding and consumer

The maintainer asked whether 1.0.0, built on the Tank Royale 1.5.0 Bot API, can also support Tank Royale 1.4.0. [The managed-bot-root decision](../decisions/IDR-010-stage-collections-in-a-managed-bot-root.md) requires refreshed startup and team evidence when the minimum changes. This record provides that evidence for lowering the minimum to 1.4.0 before the publication milestone of [the distribution plan](../plans/P-002-build-distribution-and-bot-acquisition.md).

Between 1.4.0 and 1.5.0 the protocol schemas changed only the description of the colour format. The Java Bot API changed only how it reads and writes colour text. The server changed when scans happen within a turn and stopped scanning dead bots. The runner changed how it finds team members and reports bots that exit by themselves. None of these touches the messages the bridge depends on. Tank Royale 1.3.x and older lack the handshake fields, the bot-name map and the batched team messages that 1.4.0 introduced, so they remain unsupported; that exclusion rests on the protocol comparison and was not exercised.

With the published Tank Royale 1.4.0 runner and the 1.5.0 Bot API, the full two-engine conformance suite passes, and a jar from the change completes solo and grouped-team battles. That satisfies [the requirement that the Bot API and the server be compatible](../constraints/C-002-bot-api-protocol-compatibility.md) for this pair. It does not establish Classic parity, and it does not authorize publication.

## How intermittent failures were resolved first

The first full runs with the 1.4.0 runner did not pass. EVT-005 failed in three of four, while full runs with the 1.5.0 runner failed only team-message tests, and several did so under heavy host load. The isolated EVT-005 test passed eight times out of eight on both runners. The failures were two races in the bridge plus one over-strict probe, not a protocol difference:

- The Bot API queues a tick as soon as it arrives. A robot whose first turn ran out before `run()` started could see a pending status at the start of `run()`, which Classic never allows because it creates a status only when the robot executes. Commit `93dabc4` hides ticks from the event lists until the round's first `execute()`.
- In the same situation the robot's thread could start after turn 2 had arrived, and the bridge then skipped the start status because it required turn 1. Commit `346f180` delivers it once per round at Classic time zero whatever the current turn.
- The blocking team-message probe treated a message delayed by a skipped turn as a bridge fault. Commit `93dabc4` makes it record skipped turns and accept a late delivery only when the battle recorded one.

EVT-005 failed more often with the 1.4.0 runner, but no server change between 1.4.0 and 1.5.0 explains it, and both failure forms are timing races that either server can trigger. Each fix has a unit test that fails without it.

## Conditions

All runs took place on 2026-12-03 on the prepared Windows 11 Pro 10.0.26300 host used for [the 1.5.0 evidence](AN-720-tank-royale-1-5-0-walkthrough.md), with Eclipse Temurin JDK 25.0.1. The published `robocode-tankroyale-runner-1.4.0.jar` had SHA-256 `02f6d1d8e9346a4aeae1b91e7abb278c98ac1f1d30c605f867758566f5f327cf`, the same jar [the 1.4.0 Gir investigation](AN-018-gir-time-can-advance-before-status.md) used. Maven Central's `robocode-tankroyale-bot-api-1.5.0.jar` had SHA-256 `a7d0229942111376a9fc645b8622d71258a4ad31ed9ffea1d4a15249bb45dfdc`.

The jar was built from revision `6fd323c` with no uncommitted changes. Its SHA-256 was `a7858750026e2aa89f8b1fe82a7c4caf484f319069a5f79fd489ba216a48503d`, and `--version` reported Bot API 1.5.0 and Tank Royale minimum 1.4.0. The sample robot jars kept their hashes, so [the read-only collection rule](../constraints/C-007-rumble-jars-are-read-only.md) held. No game was running on the host during these runs.

## Observations

**Unit and package tests.** The runtime and command tests passed on the candidate, including the command test that expects minimum 1.4.0 and the two new EVT-005 unit tests. Their output is not in the archive.

**Two-engine conformance.** The suite ran three times in sequence. Both runs with the 1.4.0 runner passed all 47 tests with none skipped. The control run with the 1.5.0 runner failed one test: in one round of the blocking team-message battle on Tank Royale, the two messages the sender sends from its status handler never reached the receiver, and every later message was reported out of order. This failure is not attributable to the 1.4.0 server, since it occurred with 1.5.0. It may be a bridge defect in team messages sent from an event handler during blocking movement, and a bridge race would affect either server; it is investigated before the publication milestone.

**Runner battles.** The jar wrapped the four sample jars into each of two bot roots, with four imports and no failures each. With the published 1.4.0 runner, whose server reported version 1.4.0:

- A 10-round Walls vs SpinBot battle ended 1076 to 194 points, with bullet damage 466 and 128.
- Two MyFirstTeam entries ended 14049 to 12714, with bullet damage 6308 and 5751, so the droids fired.

The GUI was not exercised with 1.4.0. The installed GUI is 1.5.0, and the runner embeds the same 1.4.0 server the GUI would start.

[The evidence archive](AN-721-tank-royale-1-4-0-minimum.zip) holds the jar hash, version output, commands, wrap logs, runner results, the conformance logs and summary, and the control failure. Its SHA-256 is `fb8a93d8ec708d7ceb8747e05069fe6a5d609f344c6d5059eb45a84acb19fecd`.

## Limits

Only Windows was exercised, on a prepared host, with sample robots for 10 rounds per battle. The 1.3.x exclusion is a protocol judgment, not a tested result. Two clean conformance runs reduce, but do not rule out, remaining timing races.
