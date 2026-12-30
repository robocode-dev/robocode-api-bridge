---
id: AN-750
type: analysis
status: active
links: [CAP-001, EVT-022, EVT-023, EVT-024, CAP-007, IDR-001]
carried-by: [REG-001]
title: Every custom event had the same priority on the bridge, so robots that act in one of low priority never saw their enemy
provenance: inferred
reversal-cost: low
---

# The priority of custom events

## Finding and consumer

Classic gives a custom event the priority of its condition. The bridge gave all of them the Bot API's one priority for custom events, 80, and the robot got them in the order it had added them. The bridge now follows Classic, which explains some of the largest score gaps in the LiteRumble sweep. The consumer is the deviation register, which gains a closed entry.

## Conditions

The battles ran on 2026-12-30 on the maintainer's Windows 11 machine, with Classic 1.14.0, the Battle Runner of Tank Royale 1.7.0 and Bot API 1.5.0. Each robot fought a copy of itself in one battle on each engine, so the numbers show large gaps closing and not how small the remaining ones are. The arm before the change also held the bridge's adaptation to Tank Royale 1.8.0, which the arm after it does not.

## What went wrong

`cs.Nene` has no loop in `run()`. It adds a condition of priority 0 that is always true, and moves, aims and calls `execute()` in the event's handler. On Classic every other event may come inside that handler. At priority 80, scans, hits and messages had to wait until the handler returned, which it does not.

`EventOrderProbe` prints the order in which a turn's events come. It adds conditions of priority 1, 99, 0, 50, 80 and 11, in that order. Before the change they came in that order on the bridge, all at the place of priority 80. Now both engines give the same orders.

| Robot | Before | After |
|---|---|---|
| Nene | -94% | +1% |
| Test0 | -96% | -3% |
| Horizon | -86% | -2% |
| Polyphemos | -28% | -5% |

## Which priorities robots change

A search of the classes of the collection's one-on-one, melee and team robots shows what the tests have to cover:

- Few robots change the priority of the engine's events. Most of those raise scans, usually to 90, 98 or 99, and many of them raise bullet hits on the robot to 85. Others move missed bullets, bullet hits, wall hits and robot collisions up or down, some to 0.
- Fewer still give a condition a priority of its own, with values from 0 to 99.
- `setInterruptible` is rarer yet.

The search finds only numbers written in the code, so a priority a robot calculates is missed.

`setEventPriority` gives the same order on both engines for the event classes robots name most, and both keep the changes for the rounds that follow. The review found differences around it, which the same change removes. Classic also takes the name of a class with its package, keeps the priority from 0 to 99, leaves system events alone and reports a class it does not know. The bridge stopped the robot with an exception for the first and the last, and passed the others on.

Classic also keeps a list of conditions, so a condition the robot adds twice gives two events in a turn, and each removal takes away one. The bridge kept each condition once.

`Event.setPriority` ignored every priority within the limits. It now sets the priority until the robot has received the event, as on Classic. One small difference remains: the bridge takes an event with a time for a received one, so a robot that makes an event itself has to set the priority before the time. The bridge's `setTime` already worked that way, and no event a robot makes itself reaches the queue.

## What remains

With Bot APIs before 1.8.0, a handler that the robot has made interruptible is not interrupted when a status comes first, because the Bot API's queue then forgets which event it is handling. That is part of a limitation the register already holds, and it goes away with Tank Royale 1.8.0.

## Disposition

Fixed in the bridge by queuing custom events with a class for each priority. A place for the priority in Tank Royale's own conditions was considered, but only robots written for Classic need it.
