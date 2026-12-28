---
id: AN-744
type: analysis
status: active
links: [CAP-001, EVT-019, EVT-020, CAP-008, CAP-007, AN-731, AN-742]
carried-by: [REG-001]
title: The bridge dropped a status that came late and let the robot's clock stand still, and the Bot API answers some turns twice after blocking calls in a handler
provenance: inferred
reversal-cost: low
---

# Late statuses and a clock that stands still

## Finding and consumer

A robot that makes blocking calls in an event handler gets the status of a new turn late when an older event waits before it in the queue. Classic delivers the late status, and its clock shows the new turn at once. The bridge dropped the status, and its clock moved only when a status arrived. The repair in the bridge removes both differences. With Bot API versions up to 1.7.0 such a robot can still miss a few turns, because the Bot API sometimes sends two answers in one turn. The consumer is the deviation register, which gains a closed entry for the first and an open entry for the second.

## Conditions

The battles ran on 2026-12-28 on the maintainer's Windows 11 machine, with Classic 1.12.0 on Java 17. The probe robot, `LateStatusProbe`, scans in every turn and makes two blocking calls in its scan handler, so a newer scan always waits in the queue. It fights a copy of itself and reports after turn 150. The runner was a local build of Tank Royale's main branch. Three Bot APIs were compared: the published 1.5.0, a local build of the same main branch, and the published 1.5.0 with only `EventQueue.class` replaced by one that goes on to the newest turn a handler has waited for. Tank Royale has that repair on its main branch, but 1.7.0 does not.

## Observations

Before the repair, the probe got between 4 and 19 statuses in 150 turns through the bridge and its clock stood still over up to two calls. On Classic it got a status for every turn except the ones a skipped turn cost, and the clock moved over every call.

After the repair, the clock moved over every call on both engines. The turns without a status, apart from the last two that still wait in the queue and a turn that passed before the robot's thread had started:

| Bot API | Reports | Reports with a missing turn | Most missing in one report |
|---|---|---|---|
| local build of main | 24 | 0 | 0 |
| published 1.5.0 | 50 | 11 | 2 |
| published 1.5.0 with the queue repair alone | 50 | 0 | 0 |

Classic also loses statuses in this situation, up to two for each skipped turn.

## Cause

Classic's and the Bot API's queues sort events by turn first and by priority second. A scan that waits behind a running scan handler stands before everything from later turns, including their statuses. A late status is therefore ordinary.

The bridge told a late status from the status of a turn the robot was too slow for by comparing its turn with the current one, so it dropped every late status as a skipped turn. The repair notes each turn the robot executes into and delivers one status for each.

The remaining loss is in the Bot API. `BaseBot.go()` reads the turn, dispatches the events that still wait and then sends the answer for the turn it read. Up to 1.7.0 the queue stops at the turn a dispatch began with, so events can still wait after a handler has made blocking calls. The next `go()` dispatches them, their handlers make blocking calls of their own, and the outer `go()` then sends an answer for a turn that is long past. A log of the queue and the answers shows it: one robot sent 16264 answers in 14510 turns, some of them for a turn several turns back. The log also shows turns that end about 0.1 ms after they began, before the robot has sent an answer in them. That fits a server that takes the extra answers for the next turn; the server itself was not logged. The next tick is then there before the robot has acted, and the robot can miss the short turn altogether. The bridge gives it no status for a turn it missed, as for any turn the robot did not take part in.

With the queue repair fewer events should wait when `go()` is called, and no turn went missing; the answers were not logged in those battles. The order in `go()` itself is unchanged on Tank Royale's main branch, so a handler that blocks inside its first dispatch could still cause one.

One differential-observer run (`HARN-012`) with the published Bot API, made while a second test suite ran beside it, showed scans, missed shots and wall hits a turn late. Three runs with the same Bot API on a quiet computer showed none, so nothing is concluded from it.

## What the right clock changed for a win or a death

A win or a death is handled before the other events of the last turn (`AN-731`). It also used to come a turn early on the robot's clock, because the status had not moved the clock yet. The clock is now right, so the difference is one of order only: `onDeath` runs before `onHitByBullet` of the same turn, where Classic runs it after.

## Consequence for robots

A `JuniorRobot` fires from its status, so it lost shots. With three battles of each, a trial of the repair took `MyFirstJuniorRobot` from about -26% to -4% of its Classic score, together with the repair of its curves. Any robot that reads `getTime()` after a blocking call in a handler could read a time one or two turns old.
