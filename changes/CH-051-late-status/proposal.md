---
id: CH-051
type: change
status: open
links: [G-001, CAP-001, CRIT-001, REG-001]
title: Give a robot every status and the right time when an older event waits
---

# Every status and the right time while an older event waits

## Why

A robot can make blocking calls in an event handler. When an older event of the same priority waits meanwhile, it stands first in the queue, and the events of the new turn stay behind it, in Classic as in the Bot API. The status of the turn is one of them, so it reaches the robot late.

The bridge treats a late status as one that belongs to a turn the robot was too slow for, and drops it. It also moves the robot's clock only when a status arrives, so `getTime()` can show the turn before, or the one before that. Classic delivers the late status and shows the current time at once.

A trace of a `JuniorRobot` on 2026-12-28 showed up to 16 turns in a row without a status. A `JuniorRobot` fires from its status, so it lost those shots. With a trial repair, `MyFirstJuniorRobot` went from about -26% to -4% of its score in Classic, with three battles of each. Every robot that reads `getTime()` after a blocking call in a handler can read the wrong time.

The change is plan-less. It serves behavioural fidelity to Classic Robocode (`G-001`).

## What changes

- **Status and time (`EVT-019`, new, Unit).** The robot gets one status for each turn it has executed into, also when the status comes late, and the late status shows the state of its own turn. `getTime()` and `getOthers()` show the turn the robot is in as soon as the call returns. Turns the robot was too slow for still give no status.
- **A two-engine measurement (`EVT-020`, new, Integration).** One probe robot makes blocking calls in its scan handler on both engines and counts the calls after which the time stood still and the turns without a status.
- **Documentation.** CAP-001's criteria and design, the register, the observable-surface map and the changelog.

## Challenge

The assumption most likely to fail is that the bridge can tell the turn a robot has executed into from one it was too slow for. The Bot API does not say. The bridge notes the turn when a call that sends a turn first gives control back, through a handler or by returning. A turn that arrives in the instant between can be taken for it, and the robot then loses that one status, as it does today.

The alternative is to hand every tick to the robot as a status. A robot that is too slow would then get several statuses for one execution, which Classic never does.

An implementation could meet the criteria and still fail a robot author if other values lagged as well. The other getters read the Bot API's current state directly, so they are not late.

## Identity allocation

`CH-051`, `EVT-019` and `EVT-020` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`. The change stays on a local branch and is not pushed.
