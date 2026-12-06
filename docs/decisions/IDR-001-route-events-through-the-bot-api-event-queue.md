---
id: IDR-001
type: decision
status: verified
author: agent
accepted-by: [Flemming N. Larsen]
links: [CAP-001, ADR-001]
title: Route robot events through the Bot API's event queue rather than dispatching them in the bridge, except team messages the queue discarded
---

# IDR-001 — Route robot events through the Bot API's event queue

## Decision

The bridge does not dispatch events. `BotPeer`'s bot implementation overrides the Bot API's own handler methods, and each override converts the Tank Royale event and hands it to the robot. Priority ordering, interruptibility, and the thread interruption used to pre-empt a running handler are the Bot API's behaviour, used as it ships.

One exception is bounded by name. The Bot API's queue discards non-critical events more than two turns after they arrive, while Classic keeps a robot's team messages aside until the robot next executes and only then queues them, discarding them two turns after that. A team message the queue discarded undispatched is therefore delivered by the bridge while Classic would still deliver it: once, in arrival order before the next message the queue dispatches, stamped with the turn of the robot's first execution after it arrived, and listed among the robot's pending events from the start of that execution on. Every execution counts, including each blocking call made inside a handler of any priority, as each is a turn of the robot's own clock in Classic. A message Classic would have discarded by then, because the robot stayed busy for two more turns inside a handler of message priority or higher, is discarded by the bridge too. The bridge runs its handler in the queue's own dispatch context, with the queue's current priority raised to a message's for the handler's length, so a blocking call inside it lets through only what it would let through for a message the queue dispatched; after a blocking call inside a non-interruptible handler of message priority or higher, the bridge delivers no held message, as Classic delivers none there. A message handler the robot has made interruptible is a known gap: Classic restarts it with the next message, while the bridge delivers a dropped message only once the handler returns. The bridge does not reorder, prioritise or interrupt anything else, and messages the queue dispatches stay the queue's. The bridge reaches the Bot API's tick arrival, reads the queue without discarding anything from it, and sets its dispatch priority, through package-private members of the Bot API it embeds; the public event read cannot serve, because it discards old events itself and would take events away from the queue's own dispatch. A unit test fails when a Bot API upgrade changes them, and without them the bridge warns once and leaves delivery to the queue. The exception ends when the Bot API keeps team messages itself. [The design overview](../design/README.md) names it where it describes what the bridge does not implement.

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

`setInterruptible` needs a null guard: the Bot API permits the call where no event is currently dispatching, and a robot can reach it that way. The upstream fix landed across the language implementations; the guard here is the local defence.
