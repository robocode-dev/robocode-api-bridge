---
id: CH-047
type: change
status: open
links: [G-001, CAP-006, CRIT-006, REG-001, AN-738]
title: Deliver the team messages the bridge recovers before the newer ones the Bot API dispatches
---

# Recovered team messages come first

## Why

A team robot that stalls for several turns still receives every message sent to it, but under load not always in the order they were sent. `AN-738` traced it: when the stalled handler returns, the Bot API's dispatch loop carries on with the newest messages its queue still holds, while the older ones are held by the bridge. The bridge delivers a held message before the next one the Bot API dispatches, as its design says, but it skips a held message that arrived after the robot's last execution, because Classic has not queued such a message yet. After a stall that is every message of the stall, so the newest ones overtake the rest, and the older ones follow at the robot's next execution. Classic loads all pending messages at that next execution and delivers them in order.

The deviation register holds this as the open entry `stalled-receiver-team-messages-out-of-order`. The guide and the changelog's known limitations state it. This change removes the difference, so the entry closes and the two statements go.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode (`G-001`) by closing a register entry; no plan milestone covers it.

## What changes

- **A new criterion, `TEAM-005`,** in CAP-006's criteria: when the Bot API dispatches a team message, the robot first receives each older message the queue has dropped, in arrival order, and then that message. It is a unit criterion, proved at the level of the peer and the held-message bookkeeping, because the situation needs a stall at a precise moment and cannot be forced in a battle without load.
- **The bridge.** When the Bot API dispatches a team message of turn `T`, the peer takes back every held message of turn `T` or earlier that the queue no longer holds, whether or not the robot has executed since it arrived, and delivers it first. A message taken this way is stamped with turn `T`, which is the time Classic would give all of them when it loads them at the robot's next execution, and the message the Bot API dispatches carries `T` too. Held messages newer than `T` still wait for the robot's next execution. Events of other types and the aging of messages already loaded do not change.
- **Tests.** A positive unit test drives a stall, the Bot API's queue holding only the newest messages, and shows the older ones are delivered first, in order, once, and stamped alike. Negative unit tests show that a message newer than the dispatched one still waits for the next execution, that a message the queue still holds is never delivered by the bridge, and that a message Classic has aged out is still not delivered.
- **Documentation.** CAP-006's design says that a recovered message goes before any message the Bot API dispatches, and what time it carries. The register entry closes with this change and its test. The guide's sentence and the changelog's known limitation about the order are removed, and the changelog's unreleased entry says the order is fixed.

## Challenge

The assumption most likely to fail is that stamping the older messages with the dispatched message's turn is close enough to Classic. Classic stamps them with the turn of the robot's next execution, which the bridge cannot know while the Bot API is still dispatching. The dispatched message's turn is the newest turn any of them can have, so it never makes a message look older than Classic would, and it matches the time the newest message gets in the same step. The alternative was to keep the older messages until the next execution and hold back the newer ones from the Bot API's queue. The bridge has no safe way to take an event out of that queue. A second alternative was to leave the difference registered. The cheapest test of the assumption is the positive unit test, and the loaded repeat of the stalled-receiver probe from `AN-738`, which should show no out of order round. That repeat is evidence, not a gate, because it depends on the load. If it still shows reordering, the change is wrong or incomplete and goes back to the trace.

An implementation could meet the criterion and still fail a robot author if it delivered an older message before an event of another type that Classic would deliver first, or if it aged a recovered message differently. Both are left as they are: only the dispatch of a team message triggers the early delivery, and the aging check keeps measuring the robot's own clock.

## Identity allocation

`CH-047` was allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`. The change stays on a local branch and is not pushed.
