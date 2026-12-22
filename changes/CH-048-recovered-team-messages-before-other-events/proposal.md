---
id: CH-048
type: change
status: open
links: [G-001, CAP-006, CRIT-006, REG-001, IDR-001, AN-741]
title: Deliver recovered team messages before any newer event the Bot API dispatches, and list them as pending meanwhile
---

# Recovered team messages before other events

## Why

`AN-741` recorded two ways a stalled team robot still sees its recovered team messages differently from Classic. A newer event of another type, such as a scan, can reach it before the messages the bridge recovers. And while the handler of a recovered message runs, `getMessageEvents()` and `getAllEvents()` do not list the other recovered messages. The register holds them as the open entries `newer-event-before-recovered-team-messages` and `recovered-team-message-siblings-not-pending`.

Classic loads everything a robot missed at its next execution, gives it all that execution's time, and orders events of the same time by priority (`EventManager.addImpl`, `Event.compareTo`). Messages have priority 75 by default and scans 10, so the messages come first, and each handler sees the rest as pending.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode (`G-001`) by closing two register entries.

## What changes

- **Two new criteria.** `TEAM-006`: a dropped message goes before any event of message priority or lower whose turn is the message's or later. `TEAM-007`: while one recovered message is handled, the others being delivered with it are listed as pending, and a blocking call in that handler does not lose them. `TEAM-005` keeps its meaning.
- **The bridge.** Before an event of turn `T` that is not a team message, the peer delivers the dropped messages of turn `T` or earlier, as it already does before a team message, and still delivers every message the robot's own execution has loaded. Before delivering the first, it dates all of them. The date is kept apart from the turn that ageing is measured from.
- **IDR-001.** Its exception names only a dispatched team message as the trigger. It is widened to any dispatched event of message priority or lower. This needs the maintainer's approval, which the acceptance of this change gives or withholds.
- **Documentation.** CAP-006's design, the register's two entries, and the changelog's unreleased entry. `AN-741` gains the two smaller differences found while preparing this change, and the register an open entry for each.

## Challenge

`AN-741` sketched both repairs, and each sketch was wrong in one respect. Passing the dispatched turn for every event would also apply `AN-739`'s rule, that messages newer than the dispatched one wait, to a scan, and so hold back messages the robot has loaded, which Classic delivers before the scan. Stamping the other messages as loaded at the dispatched turn would age them from that turn: a handler that blocks until the robot's clock has passed it by two turns would then lose them. The assumption most likely to fail is therefore that dating a message early changes nothing else. The cheapest test is a unit test whose first handler blocks across several turns; if a message is lost there, the design is wrong.

The alternative was to deliver every dropped message before the first event of the stall, whatever its turn, which is Classic's exact order. It would give a message a date earlier than its own arrival, or deliver an event dated before the message ahead of it. The bridge keeps to turn order, which is the Bot API's own, and the remaining difference is registered.

An implementation could meet both criteria and still fail a robot author by delivering a message twice or by changing the order for a robot that never stalls. The tests cover the first. The second cannot arise, because nothing is delivered unless the queue has dropped it.

## Identity allocation

`CH-048` was allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`. The change stays on a local branch and is not pushed.
