---
id: DES-001
type: design
status: active
links: [CAP-001, IDR-001, IDR-005, IDR-006, ADR-001, ARCH-002]
title: Event dispatch and timing parity — design
provenance: inferred
reversal-cost: low
---

# CAP-001 — design

## How events reach a robot

The Bot API owns an event queue with priorities, interruptible events, and a thread-interruption mechanism for pre-empting a running handler. The bridge does not reimplement any of that. `BotPeer`'s inner bot implementation overrides the Bot API's own handler methods — `onScannedBot`, `onTick`, and the rest — and each override delegates to the mapping helper that converts the Tank Royale event into its Robocode counterpart and hands it to the robot.

The consequence is that priority ordering and interruptibility are the Bot API's behaviour, not the bridge's. `IDR-001` records why that delegation replaced the alternative.

One compatibility edge remains at the boundary: classic expires lower-priority scan events while a higher-priority `onHitWall` handler is blocked by a radar turn, while the Bot API can retain those events until the handler returns. `BotPeer` observes the configured priorities and suppresses only those lower-priority scans during the blocked interval and its current-turn remainder; same-priority re-entry remains delegated to the Bot API. `IDR-005` records why this narrow boundary rule is needed.

The robot's custom events take a small detour to stay on that queue. Classic gives each the priority of its condition, while the Bot API gives a priority to a class of events and has one class for all custom events. When a condition is true, the bridge therefore does not let the Bot API queue its `CustomEvent`. `OwnEvents` queues an `OwnEvent` instead, whose class belongs to that priority alone. It makes the classes by loading `OwnEventOfPriority` once for each priority the robot uses, and tells the Bot API the priority and the handler of each. The queue then sorts, nests and interrupts these events like its own. When a round ends, the robot's own thread still handles the events it queued in the last turn, as on Classic. The Bot API's own thread may empty the queue meanwhile, and it leaves its own custom events out then, because a blocking call in their handler has no turn to wait for. The bridge skips the robot's custom events in the same case. If the Bot API's queue cannot be reached, the bridge warns once, and all custom events have one priority as before.

Classic destroys every robot that has run out of energy when the inactivity rule sets in. Tank Royale ends the round as soon as no bot has energy and no bullet flies, destroys nobody and lets the bot with the highest score win. `BotPeer` therefore notes, as the ticks arrive, the turn of each one that shows the robot alive without energy and with enemies left. If the round ends in that turn, it leaves `onWin` out and queues the death after `onRoundEnded`. The Bot API then hands over the events left from the last turn, and the death comes last. These handlers can run on the Bot API's own thread, where a blocking call has no turn to wait for. The Bot API ends such a call with an error that before 1.8.0 also cuts the bot off from the server, so the bridge does not let the error out of `onRoundEnded`.

The Bot API tells of the end of a round and a battle on its own thread, and stops the thread the robot runs on only afterwards. Classic has one thread for all of a robot's code. `BotPeer` therefore asks the Bot API to stop the robot's thread before it calls `onRoundEnded` or `onBattleEnded`. Just before that it ends the robot's endless loop, which the wrapper has made depend on `getEnergy()`: on the robot's thread the energy then reads -1, except in a handler. Otherwise a loop that catches every error would hold the Bot API up. A `JuniorRobot` reads a field instead, which is -1 for its handlers too. A robot that calls its own `run()` from a handler or on another thread does not get the -1, and ends at its next blocking call unless it catches every error. The Bot API waits for that thread for at most a second, so a robot that calculates for longer in its last turn can still be told meanwhile. The bridge does not wait longer, because the thread that waits is also the one that receives the next round's first turns. A robot's process can be ended as soon as a battle is over, and what its handlers have not done by then is lost, as it was before. Classic calls `onRoundEnded` ahead of the other events of the last turn. Tank Royale tells of the end only after that turn, when the robot has as a rule handled its events, so on the bridge it comes after them. If the robot's thread is stopped before it has begun on that turn, the Bot API hands the turn's events over after `onRoundEnded` instead. It does not test the robot's custom conditions then, so a custom event of the last turn can be missing. That could happen before too, but the thread is now stopped a little earlier.

The Bot API sorts its critical events, a death and a win among them, ahead of everything else in the queue. Classic sorts by priority alone. A win has a high priority there and comes first too, but a death has the lowest and comes last. When the Bot API hands over the death, `BotPeer` therefore puts an `OwnDeathEvent` at the end of the queue instead of calling `onDeath`. The Bot API sorts its queue only before it begins to hand over a turn's events, so what is added meanwhile stays last. A destroyed robot gets no more turns. If one of its handlers makes a blocking call, `sendTurn` calls `onDeath` before it waits, because Classic ends the handler there. After `onDeath`, `BotPeer` keeps every other event of the round from the robot, such as those left in its last turn when a blocking call has brought the death. Classic keeps a robot's system events when it clears its events, so `clearAllEvents` puts the critical ones back on the queue. A robot can also be destroyed while a handler of an earlier turn waits. The Bot API hands over only events with a higher priority than that handler, and its own death, first in the queue, would hold back the hit behind it. `BotPeer` therefore gives the Bot API's death a priority above every handler. `getEventPriority` still answers -1. If the Bot API's queue cannot be reached, the death comes first as before.

When a bot is destroyed, the Bot API stops the thread the robot runs on. As a rule that thread still hands over the last turn, as in every one of the deaths that `AN-752` counted. If it is stopped a moment too early, the Bot API's own thread hands the turn over when the round ends, late, but with the hit and the death. Tank Royale sends a destroyed bot no later turn, so nothing can come before the death or make the last hit too old.

A winner's blocking call in `onWin` ends at once on Tank Royale, while Classic lets the robot go on for about 120 turns. Most robots use them for a victory dance that never ends, so on Classic they get none of the other events of their last turn. `BotPeer` clears those events when the Bot API ends such a call. A dance that would have ended by itself within a turn or two on Classic could still have got them there.

With Bot APIs before 1.8.0, a status that comes in the middle of a handler makes the queue forget that the handler is interruptible. The bridge does not make up for that.

The bearings in `HitByBulletEvent` and `HitWallEvent` belong to the turn of the hit, while the bot's getters give the turn the robot is in. `ArrivedStates` therefore keeps the robot's place and direction for its latest turns. Classic moves the bullets before the robots, so a bullet's bearing is taken against the direction the robot had a turn earlier, and a wall's against the direction after the turn. Tank Royale's `HitWallEvent` does not say which wall it was, so the bridge takes the nearest one. In a corner two are equally near. Classic gives the top or the bottom wall if the robot ran into both in the turn. A robot that drives along the top or the bottom wall runs into the side wall only, so the bridge then gives that one.

A blocking `fireBullet()` must return its `Bullet` before the robot is told what that bullet hit. `BotPeer` holds back such a hit only while that call is on its way. What it has held back it delivers before the robot's next turn, whichever blocking call sends it, unless a handler of the same or a higher priority is running.

The Bot API's `go()` hands over the events that wait before it sends the turn. Inside an interruptible handler a waiting event could therefore interrupt it before the handler had taken its turn, so `scan()` cost nothing. Classic takes the turn first. When a handler is running, `BotPeer` therefore calls the part of `go()` that sends the turn and hands over the next one's events, and leaves out the first step. Before the turn it drops the events that will then be two turns old, as Classic does, because the Bot API keeps them for one turn more. Critical events stay, and so do team messages, whose age the bridge looks after itself. The Bot API also queues a `BulletFiredEvent`, which Classic does not have and which tells the bridge the number of a bullet the robot has fired. The bridge takes it in before the turn instead of dropping it, because without it a later hit would carry another `Bullet` than the one the robot got when it fired. When the bridge drops the event that ends a bullet, it ends the robot's `Bullet` too, because Classic updates bullets apart from events. Classic does so in the turn of the hit, and the bridge up to two turns later. An event the Bot API itself drops, after a robot has missed turns, still leaves the `Bullet` active. A call on another thread than the robot's goes to `go()`, which ends it before it sends anything.

## What this replaced, and why the shape matters

The bridge previously dispatched events itself: a manual switch over event types, driven from the turn loop, with bookkeeping to track which events had already been dispatched and which were mid-dispatch.

That design had two failures, and only one of them was a bug.

The bug was an omission — no case existed for the robot's own death, so `onDeath` was never called at all. A manual switch fails silently on the event type nobody remembered.

The deeper failure was structural. Reimplementing dispatch meant reimplementing priority ordering and interruptibility, which meant the bridge's event semantics could drift from the Bot API's without anything noticing. When the real defect turned out to live in the Bot API's queue, the bridge's parallel implementation made it harder to see, because there were two candidate explanations for every symptom.

Delegating leaves one implementation to be correct. `ADR-001` covers the version it had to be correct in.

## Timing

Since Bot API 1.0.2, new-turn events dispatch at the end of `execute()`, which is classic Robocode's timing. The bridge previously needed a hook into the turn loop to force dispatch at the right moment; it no longer does, and that hook is gone. `TurnBoundaryProbe` records the event time, the status snapshot time, and the peer clock on both engines across multiple turns so a dispatch at the wrong boundary is observable.

A status can still come late: the queue sorts by turn before priority, so an older event that waits behind a running handler keeps the new turn's events behind it, on both engines. Classic delivers the late status and shows the new turn's time at once. `BotPeer` therefore keeps the robot's own turn. It notes the turn the first time a call that sends a turn gives the robot control back, in a handler or by returning, and takes the state of that turn's status then. The status is delivered when its tick is dispatched, and `getTime()` and `getOthers()` do not wait for it. Tank Royale's enemy count leaves a living robot's teammates out, so the bridge adds the living ones; from the robot's own death the count includes them already. It notes each death as its tick arrives and counts it from the turn the robot executes into. A tick of a turn that was never noted belongs to a turn the robot was too slow for and gives no status. If another turn arrives in the instant before the bridge notes the one the robot has executed into, the bridge takes the newer one, and the robot misses one status. `AN-744` has the measurements.

## Handler exceptions

The Bot API's event publisher catches subscriber runtime exceptions so one callback cannot prevent other subscribers from receiving the event. That is compatible with classic's continued battle processing, but it hides the failure from the process logs that form conformance evidence. `BotPeer` therefore reports runtime exceptions at the legacy callback boundary and then returns to the Bot API queue; control-flow errors used by the Bot API for interruptible handlers pass through unchanged. `IDR-006` records this narrow exception-reporting rule.

When a round ends, a callback already running on the old robot thread can overlap the next round's tick cleanup. A state read in that stale callback then raises the Bot API's "tick has not occurred yet" exception after the robot has stopped. `BotPeer` contains only that stopped-bot signature; active-bot and other callback exceptions remain visible.

## The guard

`setInterruptible` is null-guarded. The Bot API permits the call at points where no event is currently being dispatched, and a robot may reach it through a code path where the current event is absent. The upstream fix landed in the Bot API across its language implementations under `C-006`; the guard here is the local defence.

## Where this design is most likely to be wrong

Melee. Everything above was reasoned about, and verified against, one-versus-one battles. A melee turn carries many same-priority scan events, and both the queue behaviour and the interaction between dispatch and blocking calls have more room to differ there. `EVT-010` now exercises the official melee participant count with a per-turn scan-count probe; the harness passes the participant count through to both engine runners.
