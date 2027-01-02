---
id: IDR-001
type: decision
status: verified
author: agent
accepted-by: [Flemming N. Larsen]
links: [CAP-001, ADR-001]
title: Route robot events through the Bot API's event queue rather than dispatching them in the bridge, except team messages the queue discarded or the bridge packed together, the turns handlers take, and hits of bullets the robot has not got yet
---

# IDR-001 — Route robot events through the Bot API's event queue

## Decision

The bridge does not dispatch events. `BotPeer`'s bot implementation overrides the Bot API's own handler methods, and each override converts the Tank Royale event and hands it to the robot. Priority ordering, interruptibility, and the thread interruption used to pre-empt a running handler are the Bot API's behaviour, used as it ships.

Three exceptions are bounded by name.

**Team messages.** The Bot API's queue discards non-critical events more than two turns after they arrive, while Classic keeps a robot's team messages aside until the robot next executes, then queues them and discards them two of the robot's own turns later ([AN-725](../analysis/AN-725-stalled-receiver-loses-team-messages.md)). The bridge therefore delivers a team message the queue discarded undispatched, as Classic would deliver it: once, in arrival order, aged by the robot's own executions, and listed among the robot's pending events while Classic would list it. It is stamped with the robot's execution at which Classic queues it, except that when the queue dispatches an event of message priority or lower while the robot has not executed since a dropped message arrived, as after a stall, the bridge first delivers every dropped message of that turn or earlier, and stamps those that arrived since the robot's last execution with that turn. Classic queues those at the robot's next execution, after discarding the non-critical events of the turns the robot missed and of the turn it resumes in, and delivers them in order and before any later event of lower priority ([AN-741](../analysis/AN-741-recovered-team-message-ordering-gaps.md)). That execution comes no earlier than the dispatched event's turn, so the bridge dates them never later than Classic does, and typically earlier: the dispatched event's turn is the latest date that keeps them no later than the date the Bot API gives that event. The stamp does not start their ageing, which begins at the robot's next execution. The deviation register records the difference ([AN-738](../analysis/AN-738-stalled-receiver-order-under-load.md), [AN-733](../analysis/AN-733-team-message-timing-residues.md)). A message Classic would have discarded, the bridge discards too. Messages one teammate sent in the same turn share one Bot API event, unless they are too large for one, because the sending bridge packs them. The receiving bridge takes them apart: when the event is due it delivers the first itself, with the time the event would have given it, holds the rest, and delivers those right after the first under the same rules as a dropped message, except that when the Bot API dispatched the event they keep that event's time, and that only the turns sent by the handlers of the messages packed with them make them older. A message handler the robot has made interruptible is a known gap: Classic restarts it with the next message, while the bridge holds a dropped message, or the next message of the same turn, until the handler ends, by which time a dropped message may have aged out. Other messages the queue dispatches stay the queue's. The exception ends when the Bot API keeps team messages itself. [The CAP-006 design](../capabilities/CAP-006-team-robot-support/design.md) describes how the bridge does it, and [the design overview](../design/README.md) names it where it describes what the bridge does not implement.

**Turns taken in a handler.** The Bot API's `go()` hands over the events that wait before it sends the turn, so one of them can interrupt an interruptible handler before it has taken its turn, and the queue keeps an event one turn longer than Classic ([AN-754](../analysis/AN-754-causes-of-large-score-gaps.md)). When the robot's thread takes a turn in a handler, the bridge therefore leaves out that first step: it sends the turn, and the Bot API then hands over the events as it ships. Before the turn the bridge removes from the queue the events that will be two turns old, except critical events and team messages. It also takes the Bot API's reports of the robot's fired bullets out of the queue and uses them at once, because they are no events in Classic and the bridge needs them to know the robot's bullets. When it drops the event that ends one of those bullets, it ends the `Bullet` too, because Classic ends a bullet whether or not the robot gets the event. Classic does so in the turn of the hit, so the bridge can be up to two turns later. The exception ends when the Bot API takes the turn first and drops events at Classic's age. [The CAP-001 design](../capabilities/CAP-001-event-dispatch-parity/design.md) describes it.

**Hits of a bullet the robot has not got yet.** A blocking `fireBullet()` must return its `Bullet` before the robot is told what it hit, as in Classic, but the Bot API can hand over the hit while that call still waits. The bridge then keeps the hit and delivers it itself before the robot's next turn, at the priority of a bullet hit, so it can come after events of lower priority from the same turn. While a handler of that priority or higher runs, it waits, and when that handler takes turns it is dropped at the same age as the events in the queue.

The bridge does not reorder, prioritise or interrupt anything else. The robot's custom events and its own death are events the bridge queues itself, and the queue dispatches them like its own.

## Context

The bridge previously dispatched events itself: a manual switch over event types driven from the turn loop, with bookkeeping tracking which events had been dispatched and which were mid-dispatch. That meant the bridge held its own implementation of the event semantics — priority order, interruptibility, re-entry — alongside the one the Bot API already had.

Two problems followed, and they were different in kind.

A manual switch is silently incomplete. No case existed for the robot's own death, so `onDeath` was never called for any robot, ever. Nothing reports the branch nobody wrote.

The second problem cost more. Two implementations of the same semantics meant every symptom had two candidate explanations. When robots did lose events, the bridge's dispatcher was the natural suspect, and the investigation went there first. The defect was in the Bot API's queue, and finding it took longer than it should have because the bridge's parallel implementation was in the way.

## Why this way

The engine's semantics should have one implementation, and it should be the engine's. Reproducing them in the bridge means reproducing them *correctly and permanently*, tracking every upstream change — a commitment nobody made explicitly and nobody could have kept.

Delegation also makes upstream defects visible as upstream defects. Under this design, a queue bug produces a symptom in every bridge consumer and the fix lands where it belongs, under `C-006`.

## Consequences

The bridge's correctness here now depends on the Bot API version it links, which is why `C-002` exists and why `ADR-001` had to be decided alongside this one. Delegating to a queue that drops events is worse than dispatching badly yourself.

The team-message exception reaches the Bot API's tick arrival, reads its queue without discarding anything from it, and sets its dispatch priority, through package-private members of the Bot API the bridge embeds; the public event read cannot serve, because it discards old events itself. A Bot API upgrade can change those members. A unit test fails when it does, and if they are missing at run time the bridge warns once and leaves delivery to the queue, which then loses team messages after a stall as before.

The turns taken in handlers use package-private members too: the robot's thread, the part of `go()` that sends a turn, and the queue's event list, from which the bridge removes events. `HandlerTurnTest` fails when a Bot API upgrade changes them. If they are missing at run time, the bridge warns once and uses `go()`, and team messages are not affected. When a robot seems to lose an event or to be interrupted at the wrong time while a handler takes turns, the cause can therefore be in the bridge.

`setInterruptible` needs a null guard: the Bot API permits the call where no event is currently dispatching, and a robot can reach it that way. The upstream fix landed across the language implementations; the guard here is the local defence.

Flemming N. Larsen explicitly approved the team-message exception, as amended by CH-035, in the 2026-12-07 collaboration, and its stamping of dropped messages delivered before a message the queue dispatches, as amended by CH-047, in the 2026-12-21 collaboration. CH-048 widens that from a dispatched team message to any dispatched event of message priority or lower, which the maintainer's acceptance of CH-048 approves. CH-049 widens the exception to the messages packed behind the first in one event, which the maintainer's acceptance of CH-049 approves. CH-060 adds the exception for turns taken in a handler and names the older one for held hits, and the maintainer's acceptance of CH-060 approves both.
