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

1. **A newer event that is not a team message can come first.** The bridge delivers dropped messages from after the robot's last execution early only when the queue dispatches a team message (`BotPeer.dispatchHeldTeamMessagesBefore` passes the dispatched turn only for a `TeamMessageEvent`). If a stalled robot's teammates stop sending, the queue has dropped their messages, and the queue then dispatches another event of a later turn at or below message priority, such as a scan, the robot gets that event first and the messages at its next execution. Classic discards such an event when the robot has missed a turn (`RobotPeer.checkSkippedTurn`), and only then loads the messages, so the robot gets the messages first and any scan it gets comes from a later turn.
2. **A recovered message's handler does not see its siblings as pending.** While the handler of a message delivered early runs, `getMessageEvents()` and `getAllEvents()` list the dropped messages through `HeldTeamMessages.peekDropped` at the robot's own turn, which treats only messages up to that turn as queued. The other dropped messages from the same stall are not listed, although they are delivered right after. Classic loads them all in one step and would list them as pending in that handler.

## Conditions

The analysis was made on 2026-12-22 by reading code, with the bridge at `27a7933`, the Tank Royale Bot API at 1.5.0 (`EventQueue.dispatchEvents`, which dispatches any event whose turn is at or before the current tick), and the local Classic Robocode source (`TeamRobotProxy.loadTeamMessages` and the event manager's priorities). The two differences come from the `/pr-review` report of CH-047, which cites the same code. No battle was run.

## What was not established

Neither difference was reproduced in a battle. Both follow from the code whenever their conditions hold, so the register marks them deterministic. Both need a robot that has stalled for three turns or more, and the first also needs its teammates to stop sending while another event of the right priority arrives. No robot is known to fail from either: a robot would have to depend on the order of a scan and older team messages after a stall, or inspect its pending message events inside a message handler after a stall.

## Two smaller differences behind these

CH-048 closes both differences above. Preparing it showed two smaller ones behind them, read from the same code and equally deterministic:

- **Events that Classic discards are still delivered.** When a robot was not woken for a turn, Classic clears its waiting non-critical events, those of the turn it resumes in included, before it loads the team messages (`RobotPeer.checkSkippedTurn`, [AN-725](AN-725-stalled-receiver-loses-team-messages.md)). The robot then gets the messages and no scan from the stall. The Bot API keeps events up to two turns old and dispatches them turn by turn, and the bridge recovers messages in step with it. The robot therefore also gets the scans the queue still holds, and a scan of an earlier turn still comes before a recovered message that arrived after it, unless the robot's own execution has already loaded that message. Delivering the later message first would give it a date before its own arrival or put events out of date order.
- **The event behind the recovered messages is out of reach while they are delivered.** The Bot API takes an event out of its queue, and checks its age, before dispatching it. While the bridge delivers the recovered messages that go before it, `getAllEvents()` does not list that event, `clearAllEvents()` does not remove it, and its age is not checked again. If a message handler makes a blocking call, the event is delivered only when the handler has returned, however many turns that takes, where Classic would discard a non-critical event two turns old. Before CH-048 this happened behind a recovered message only when the event was a team message or the robot had already loaded the message; now it also happens behind messages the robot has not loaded. `getAllEvents()` also leaves out a message of a later turn that the queue drops meanwhile, which Classic, having loaded every message in one step, lists.

## Repairs

This analysis first sketched one repair for each difference: pass the turn of any dispatched event at or below message priority, and stamp every dropped message up to that turn as loaded before delivering the first. CH-048 corrected both. The turn of an event that is not a team message must not hold back messages the robot has already loaded, and the early stamp must not start a message's ageing, or a handler that blocks past it loses the rest. The two smaller differences are left as they are.

CH-048 also repairs a third difference its review found: `getMessageEvents()` and `getAllEvents()` listed a recovered message as pending inside its own handler (`BotPeer.dispatchAsQueuedMessage`). Classic takes an event out of the queue before dispatching it (`EventManager.processEvents`), as the Bot API does, so neither lists it. A message a robot sends itself is still listed while its handler runs, as [AN-733](AN-733-team-message-timing-residues.md) records.

The review found one more difference, which is older than CH-048 and is left as it is. When a teammate sends several messages in one turn, the bridge packs them into one Bot API message unless they are too large for one (`BotPeer.flushTeamMessages`) and, on arrival, runs their handlers one after another. While one is handled, those behind it are in no queue: `getMessageEvents()` does not list them, `clearAllEvents()` does not remove them, and they do not age. Classic queues each message as an event of its own. This does not need a stall; it holds for a message the Bot API dispatches as well as for a recovered one. When the Bot API dispatched them, those behind can also be lost: if any handler but the last has called `setInterruptible(true)` and makes a blocking call, another event of the same priority interrupts it with an error that ends the loop over the messages (`BotPeer.dispatchMessageEvent`). A recovered message is not lost this way, because each runs in a dispatch context of its own that catches the interruption. This was read from the code. [AN-742](AN-742-interruptible-handlers-not-interrupted.md) then showed on the Bot API's own queue that nothing is lost when the turn that brings the interrupting event also brings its status event, as a turn normally does, because a defect in that queue prevents the interruption.

CH-049 repairs this. A two-engine probe made for it (`BurstTeamMessageConformanceTest`, 2026-12-23, Classic Robocode against the bridge with the Tank Royale 1.5.0 Bot API) confirmed the difference in a battle: in the first handler Classic lists the others, clears them, keeps them through one `execute()` and discards them after three, and the unchanged bridge did none of this. It also showed a difference that remains. With one `execute()` in the first handler, Classic does not run `onStatus` in it, because the waiting messages are older than the status event and come first (`EventManager.processEvents`). The bridge runs it, before and after CH-049. Putting the messages back in the Bot API's queue would hold the status event back too, but was tried and rejected: the bridge moves the robot's clock when a tick is dispatched and drops a status event that is no longer the newest, so the handler would see a clock that stands still, and in the probe two of three status events disappeared.

The review of CH-049 found that the bridge measures a held message's age by the turn of the robot's latest execution (`BotPeer.beginExecution`), which is noted before the Bot API waits for the next turn. Inside a handler that makes blocking calls it is therefore one turn behind the turn the robot has reached. CH-049 measures the age of the messages packed in one event by the turn reached instead, and the probe confirms that both engines discard them after two `execute()` calls. Recovered messages that each came in a turn of their own still age by the execution's turn, so when they are recovered before an event the Bot API dispatches, one survives a blocking call of exactly two turns that Classic does not let it survive.
