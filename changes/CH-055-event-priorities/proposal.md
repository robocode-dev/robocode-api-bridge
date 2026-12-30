---
id: CH-055
type: change
status: open
links: [P-001, CAP-001, IDR-001]
title: Give each custom event the priority of its condition
---

On Classic a robot gives each custom condition its own priority, and the event of the condition is handled at that priority among the turn's other events. On the bridge they all have priority 80, and the robot gets them in the order it added them. A robot such as `cs.Nene`, which does everything in a custom event of priority 0, then never sees its enemy while it acts. No milestone names this change. It serves the parity campaign, and the maintainer asked for it on 2026-12-30, with good tests of the priorities robots change most often.

## The rule

Classic makes an event with the priority the condition has when it is true, kept within 0 to 99. It sorts the events by time and then by priority. A handler lets in only events of higher priority, and one of the same priority when it is interruptible. `setEventPriority("CustomEvent", ...)` does not change the priority of a condition.

The Bot API gives a priority to a class of events and has one class for all custom events. The bridge therefore queues these events itself, with a class of its own for each priority. The Bot API's queue then does the rest, as it does for every other event. If a later Bot API does not let the bridge do so, the bridge warns once and works as today.

`setEventPriority` and `getEventPriority` also follow Classic's rules for names and limits: a class name with its package, priorities from 0 to 99, system events that keep theirs, and a message for an unknown class where the bridge threw an exception.

`Event.setPriority` in the runtime also ignored every priority within the limits. That is corrected, because `CustomEvent` depends on it. `getAllEvents()` gives a custom event with the robot's own condition and not with a copy.

## How it is checked

- Unit tests with the Bot API's real queue: the order in a turn, events that come during a handler of lower or higher priority, an interruptible handler, a priority changed later or outside the limits, and the end of a round.
- A probe on both engines that sets the priorities robots in the LiteRumble collection change most often, and adds custom events before, between and after them.
- A probe on both engines that acts in a custom event of priority 0.
- Robots with a large difference in score that use priorities are measured before and after.

## What could go wrong

- **Assumption most likely to fail:** that the Bot API's queue treats a class it does not know as it treats its own. The unit tests run its real queue and fail when an upgrade changes that.
- **Alternative:** keep these events in the bridge and deliver them between the others. That repeats the queue's rules in every handler, which is what this capability's design warns against.
- **Alternative:** give conditions a priority in Tank Royale's Bot APIs. It would be the same change in four languages for something only old robots need.

## Identities

The identities were reserved through the repository's shared allocator on the remote. The change itself stays local until the maintainer accepts it.
