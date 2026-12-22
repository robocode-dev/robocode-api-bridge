---
id: AN-741
type: analysis
status: active
links: [CAP-006, TEAM-005, IDR-001, AN-738, AN-739]
carried-by: [REG-001]
title: Two narrow ways a stalled team robot still sees its recovered team messages differently from Classic
provenance: inferred
reversal-cost: low
---

# Recovered team messages: two remaining gaps

## Finding and consumer

CH-047 and the fix that followed it (AN-739) make the bridge deliver the team messages the Bot API's queue dropped before the newer team message the queue dispatches. The review of CH-047 named two differences from Classic that remain, and neither was registered. This analysis checks both against the current code and records them, so that the deviation register lists each as an open entry. The consumer is the deviation register.

1. **A newer event that is not a team message can come first.** The bridge delivers dropped messages from after the robot's last execution early only when the queue dispatches a team message (`BotPeer.dispatchHeldTeamMessagesBefore` passes the dispatched turn only for a `TeamMessageEvent`). If a stalled robot's teammates stop sending, the queue has dropped their messages, and the queue then dispatches another event of a later turn at or below message priority, such as a scan, the robot gets that event first and the messages at its next execution. Classic loads the messages at that execution together with the other events and, at the default priorities, delivers the messages (priority 75) before the scan (priority 10).
2. **A recovered message's handler does not see its siblings as pending.** While the handler of a message delivered early runs, `getMessageEvents()` and `getAllEvents()` list the dropped messages through `HeldTeamMessages.peekDropped` at the robot's own turn, which treats only messages up to that turn as queued. The other dropped messages from the same stall are not listed, although they are delivered right after. Classic loads them all in one step and would list them as pending in that handler.

## Conditions

The analysis was made on 2026-12-22 by reading code, with the bridge at `27a7933`, the Tank Royale Bot API at 1.5.0 (`EventQueue.dispatchEvents`, which dispatches any event whose turn is at or before the current tick), and the local Classic Robocode source (`TeamRobotProxy.loadTeamMessages` and the event manager's priorities). The two differences come from the `/pr-review` report of CH-047, which cites the same code. No battle was run.

## What was not established

Neither difference was reproduced in a battle. Both follow from the code whenever their conditions hold, so the register marks them deterministic. Both need a robot that has stalled for three turns or more, and the first also needs its teammates to stop sending while another event of the right priority arrives. No robot is known to fail from either: a robot would have to depend on the order of a scan and older team messages after a stall, or inspect its pending message events inside a message handler after a stall.

## Two smaller differences behind these

CH-048 closes both differences above. Preparing it showed two smaller ones behind them, read from the same code and equally deterministic:

- **Events keep the Bot API's turn order.** Classic gives everything it loads at one execution the same time and then orders it by priority, so at the default priorities every message goes before every scan. The Bot API dispatches queued events turn by turn, and the bridge recovers messages in step with it, so a scan of an earlier turn still comes before a recovered message that arrived after it, unless the robot's own execution has already loaded that message. Delivering the later message first would give it a date before its own arrival or put events out of date order.
- **The pending lists leave out what waits behind the recovered messages.** The Bot API takes an event out of its queue before dispatching it, so while the bridge delivers the recovered messages that go before it, `getAllEvents()` does not list that event. Nor does it list a message of a later turn that the queue drops meanwhile. Classic lists both.

## Repairs

This analysis first sketched one repair for each difference: pass the turn of any dispatched event at or below message priority, and stamp every dropped message up to that turn as loaded before delivering the first. CH-048 corrected both. The turn of an event that is not a team message must not hold back messages the robot has already loaded, and the early stamp must not start a message's ageing, or a handler that blocks past it loses the rest. The two smaller differences are left as they are.
