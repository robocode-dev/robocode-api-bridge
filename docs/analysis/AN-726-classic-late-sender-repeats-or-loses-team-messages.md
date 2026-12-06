---
id: AN-726
type: analysis
status: active
links: [CAP-006, TEAM-002, AN-725, P-001, M-155]
title: Classic Robocode can lose or repeat the team messages of a sender that is late for a turn
provenance: inferred
reversal-cost: low
---

# A late sender in Classic Robocode

## Finding and consumer

When a Classic Robocode team robot is late for a turn, Classic can lose some of the team messages it sends around that turn and deliver another one twice. Tank Royale 1.6.0 through the bridge delivered every message in the same situation. The consumer is the parity plan's deviation register (P-001, M-155), where this is a candidate entry in which the bridge differs from Classic by being more reliable, and the stalled-receiver probe of CH-035, which reports a round whose sender was late separately and accepts it on Classic only.

## Observation

On 2026-12-06, in the first of two full two-engine conformance runs on the maintainer's Windows 11 machine, the first version of CH-035's stalled-receiver probe failed on Classic. Its sender broadcast one numbered message per turn from turn 10. In the first round Classic reported that the sender skipped turn 11, while the sender was still starting up. Its receiver did not receive message 0, received message 16 twice, did not receive message 17, and received 47 of the 48 messages the sender reported sending. The second full run passed. The probe's messages were then moved to turns 30 to 79, past the round's first turns, and the following runs passed until a later full run failed on Classic the same way, with the sender late for turn 31. The probe's sender now reports how many turns of its window it was late for, and the receiver reports a round with a missing or repeated message from a late sender as such rather than as a loss.

## Mechanism, read from Classic's source

Each turn Classic takes the robot's most recent commands (`RobotPeer.performLoadCommands`, `currentCommands = commands.get()`) and dispatches the team messages they hold to the teammates (`RobotPeer` update, `currentCommands.getTeamMessages()`). A robot that has not handed over new commands for that turn leaves the previous commands in place, with the messages already dispatched from them, so they can be dispatched again; messages handed over in commands that a later hand-over replaces before Classic reads them are never dispatched. This explanation fits the observed repeat and losses but was not confirmed by a deliberate experiment.

## Limits

Two failing rounds were observed, on one machine: one at the start of the first round, where Classic's sender was cold, and one later in a round. The second run's detailed output was not kept. Whether real team robots in the LiteRumble collection are affected was not examined.
