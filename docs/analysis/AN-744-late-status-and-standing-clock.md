---
id: AN-744
type: analysis
status: active
links: [CAP-001, EVT-019, EVT-020, CAP-008, AN-742]
carried-by: [REG-001]
title: The bridge dropped a status that came late and let the robot's clock stand still, and the Bot API can still lose a few such statuses
provenance: inferred
reversal-cost: low
---

# Late statuses and a clock that stands still

## Finding and consumer

A robot that makes blocking calls in an event handler gets the status of a new turn late when an older event waits before it in the queue. Classic delivers the late status, and its clock shows the new turn at once. The bridge dropped the status, and its clock moved only when a status arrived. The repair in the bridge removes both differences. With Bot API versions up to 1.7.0, a few of these statuses are still lost in the Bot API's queue. The consumer is the deviation register, which gains a closed entry for the first and an open entry for the second.

## Conditions

The battles ran on 2026-12-28 on the maintainer's Windows 11 machine, with Classic 1.12.0 on Java 17. The probe robot, `LateStatusProbe`, scans in every turn and makes two blocking calls in its scan handler, so a newer scan always waits in the queue. It fights a copy of itself and reports after turn 150. The runner was a local build of Tank Royale's main branch. Two Bot APIs were compared: the published 1.5.0 and a local build of the same main branch, whose repair lets a robot go on only when the Bot API has counted the turn.

## Observations

Before the repair, the probe got between 4 and 19 statuses in 150 turns through the bridge and its clock stood still over up to two calls. On Classic it got a status for every turn except the ones a skipped turn cost, and the clock moved over every call.

After the repair, the clock moved over every call on both engines. The turns without a status, apart from the last two that still wait in the queue:

| Bot API | Reports | Reports with a lost status | Most lost in one report |
|---|---|---|---|
| local build with the repair | 24 | 0 | 0 |
| published 1.5.0 | 24 | 4 | 3 |

Classic also loses statuses in this situation, up to two for each skipped turn.

## Cause

Classic's and the Bot API's queues sort events by turn first and by priority second. A scan that waits behind a running scan handler stands before everything from later turns, including their statuses. A late status is therefore ordinary.

The bridge told a late status from the status of a turn the robot was too slow for by comparing its turn with the current one, so it dropped every late status as a skipped turn. The repair notes each turn the robot executes into and delivers one status for each.

The remaining loss is in the Bot API. Up to 1.7.0 it stores a new tick before it puts the tick's events in the queue, and `go()` can return in between. Those events then come one dispatch later than they should. The queue drops events more than two turns old, and the probe already keeps them for two turns, so one more turn drops them. The comparison above supports this explanation, but no lost status was traced through the queue.

## Consequence for robots

A `JuniorRobot` fires from its status, so it lost shots. With three battles of each, a trial of the repair took `MyFirstJuniorRobot` from about -26% to -4% of its Classic score, together with the repair of its curves. Any robot that reads `getTime()` after a blocking call in a handler could read a time one or two turns old.
