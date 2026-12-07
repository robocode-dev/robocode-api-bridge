---
id: AN-725
type: analysis
status: active
links: [CAP-006, TEAM-002, AN-724, P-001, M-155]
title: A team robot that stalls for three or more Tank Royale turns loses the team messages sent meanwhile, where Classic Robocode keeps them
provenance: inferred
reversal-cost: low
---

# A stalled receiver loses team messages

## Finding and consumer

[AN-724](AN-724-tank-royale-1-6-0-standing-check.md) inferred from code that a robot falling more than two turns behind can miss team messages on Tank Royale. A deliberate stall reproduces it. A robot whose turn processing stalls long enough to skip three or more Tank Royale turns loses the team messages that arrived during the first of those turns, so it does not receive the same messages as on Classic Robocode, which [TEAM-002](../capabilities/CAP-006-team-robot-support/criteria.md) requires. Classic delivers every message after the same stall.

The consumer is the choice of where to correct it, in the bridge or in the Tank Royale Bot API, and the bridge's deviation register (P-001, M-155).

## Mechanism

Classic Robocode collects a robot's team messages in the robot's own queue (`RobotPeer.teamMessages`) when its teammates send them. When the robot next executes, Classic first discards the outdated events of turns it was not woken for (`RobotPeer.checkSkippedTurn`), and only then reads out the team messages and turns each into a message event at the current time (`TeamRobotProxy.loadTeamMessages`). The messages therefore survive any stall that does not disable the robot.

Once loaded, a team message ages like any other non-critical event. `EventManager.addImpl` stamps an added event with the robot's current time, and `BasicRobotProxy.executeImpl` loads the team messages immediately before `EventManager.processEvents`, so a loaded message carries the time of that execution. `processEvents` begins with `eventQueue.clear(getTime() - MAX_EVENT_STACK)`, where `MAX_EVENT_STACK` is 2, and `EventQueue.clear` removes every non-critical event whose time is at or before that limit. A message the robot has not handled within two of its own turns after loading is therefore discarded, as happens when the robot stays busy in a handler of the same or higher priority across further executions. The robot's time stands still while it is stalled, so the stall itself ages nothing. `loadTeamMessages` also catches a message that cannot be deserialized, prints it to the robot's console and goes on with the next. These references are to the classic source at commit `27882220c`.

The Tank Royale Bot API adds a tick's team messages to the bot's event queue when the tick arrives and removes non-critical events older than two turns whenever another tick arrives and before it dispatches (`EventQueue.MAX_EVENT_AGE` and `removeOldEvents`). A team message is not critical. The bridge receives team messages only through that queue, through `onTeamMessage` and `getAllEvents()`, and the Bot API offers no public hook that runs when a tick arrives. The Java, Python and TypeScript Bot APIs at 1.5.0 all age events by two turns.

## Observations

The probe team holds a sender that broadcasts one numbered message each turn from turn 10 to turn 59 and then an end marker with the number sent, and a droid receiver that sleeps once in its first status callback at turn 20 or later, then reports any gap and the number received. Both teams of a battle are this team. The runs took place on 2026-12-06 on the maintainer's Windows 11 machine, with bridge 1.0.0 built at `336f73f` (its runtime and command jars, with the Bot API 1.5.0 it embeds) and the published Tank Royale 1.6.0 runner from Maven Central, SHA-256 `4050d0e8a24fe24de7f6c8fd2d944abab122e38d3e25000410a05e8ac1ac6fd5`.

| Engine | Stall | Turn timeout | Rounds | Skipped turns per receiver and round | Rounds with a lost message |
|---|---|---|---|---|---|
| Classic | 30 ms | Classic's own | 3 | 3 to 6 | none |
| Classic | 120 ms | Classic's own | 5 | 25 to 29 | none |
| Tank Royale | 30 ms | 30 ms | 3 | 0 or 1 | none |
| Tank Royale | 30 ms | 3 ms | 3 | 2 to 10 | the one with 10 skips |
| Tank Royale | 120 ms | Tank Royale's default | 5 | 3 or 4 | 8 of 10 receiver rounds |

With the 3 ms timeout, the receiver that skipped 10 turns missed the four messages sent in turns 19 to 22 and received the next one, sent in turn 23, at turn 24. With the default timeout, a 120 ms stall cost one message in most rounds. On Classic every message arrived in every round, also after 29 skipped turns.

The probe sources were kept outside the repository for this investigation; the correction adds a conformance probe of this shape as regression evidence for TEAM-002.

## Limits

Only Windows was exercised. The stall is a sleep in a status handler, standing in for a garbage-collection pause, a slow robot or host load. Classic disables a robot after more than 30 consecutive skipped turns, so a probe that must pass on Classic has to keep its stall below that, and on this machine a 120 ms stall came close.
