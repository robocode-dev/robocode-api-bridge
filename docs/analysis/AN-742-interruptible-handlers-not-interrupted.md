---
id: AN-742
type: analysis
status: active
links: [CAP-001, CAP-006, EVT-013, IDR-001, IDR-003, C-006, AN-741]
carried-by: [REG-001]
title: On Tank Royale a newer event does not interrupt an interruptible handler, because the Bot API forgets which handler is running
provenance: inferred
reversal-cost: low
---

# Interruptible handlers are not interrupted

## Finding and consumer

Classic lets a newer event of the same priority interrupt a handler that has called `setInterruptible(true)`, or that calls `scan()` while handling a scan: the old handler ends at its blocking call and the newer event is handled at once. Through the bridge this does not happen in ordinary turns. The old handler runs to its end, and the newer event waits. The cause is in the Tank Royale Bot API's event queue, and restoring one field after a nested dispatch removes the difference in the battle measured here. The consumers are the deviation register, which gains an open entry, and the maintainer, who decides where to repair it.

## Conditions

The battles ran on 2026-12-22 on the maintainer's Windows 11 machine, with the bridge at `a3cb816`, the default Tank Royale 1.4.0 runner, and the conformance harness's usual number of rounds against `sample.SittingDuck`. The probe robot keeps its radar on the opponent, so nearly every turn brings a scan, and it handles scans in three ways in turn: six blocking turns after `setInterruptible(true)`, six without it as a control, and one call to `scan()`. Each handler reports whether it finished or was interrupted.

Three Bot APIs were used, selected with `COMPAT_BOT_API_JAR`: a local build of 1.6.0, the published 1.5.0, and the published 1.5.0 with only `EventQueue.class` replaced by a build of the patched source. The SHA-256 of that class differed between the last two, starting with `3736cf90` and `0bc44d83`.

## Observations

| Handler | Classic | Bot API 1.6.0 | Bot API 1.5.0 | Bot API 1.5.0, patched |
|---|---|---|---|---|
| after `setInterruptible(true)` | 907 of 907 interrupted | 7 of 562 | 5 of 561 | 1193 of 1193 |
| without it (control) | 2 of 905 | 5 of 560 | 5 of 560 | 6 of 1191 |
| calling `scan()` | 903 of 903 | 4 of 559 | 4 of 558 | 1189 of 1189 |

The few interruptions in the control rows cannot come from `setInterruptible`. The end of a round also ends a handler, and it probably accounts for them and for the few in the unpatched columns, but they were not traced.

## Cause

The bridge delivers every turn's status event to the robot, at priority 99 by default, so a blocking call inside a scan handler first dispatches that status event, nested inside the handler. `EventQueue.dispatchEvents` sets `currentTopEvent` to it. When it returns, the queue restores `currentTopEventPriority` but not `currentTopEvent`. The next event in the queue is the new scan, which has the running handler's priority, so the queue asks whether the current event's class is interruptible. It asks about the status event's class, gets no, and leaves the scan for later.

A probe on the embedded Bot API's own queue, without a server or the bridge, shows the same: a scan handler is interrupted when the next turn brings only a scan, and is not when that turn also brings its status event.

Classic does not restore its current event either (`EventManager.processEvents`), but it keeps the interruptible flag per priority and restores the priority, so it asks the right question.

## How far it reaches

- **Releases.** The dispatch loop is the same in the sources of Tank Royale 1.5.0, 1.6.0, 1.7.0 and `main` at `f902c818d`. 1.4.0's Bot API was not examined.
- **Languages.** Read from the sources at the same `main`: the .NET and Python queues have the same omission. The TypeScript queue has a different model that does not interrupt a running handler in its dispatch loop. None of the three was run.
- **Robots.** Among the distinct jars of the LiteRumble collection, few contain a call to `setInterruptible(boolean)`, but about one in eight contains a call to a method `scan()` without arguments. That count includes any method of that name and says nothing about where the call is made. When `scan()` is the last statement of the handler, as it often is, the difference only shows when the new scan is delivered, not in skipped code. No score effect was measured.

## Consequences for earlier records

- **`EVT-013` is not proven by its test.** `InterruptibleEventConformanceTest` checks only that the robot is scanned at some point, which also happens when the handler is never interrupted. `IDR-003` calls that test proof of re-entry. Correcting the evidence belongs to the change that repairs the behaviour.
- **AN-741's loss of same-turn messages needs a rare condition.** AN-741 said that an interrupted handler loses the rest of the messages a teammate sent in one turn. The queue probe shows no loss when the interrupting turn brings its status event, because this defect prevents the interruption. The messages are lost when it brings none. A repair of this defect would make the loss ordinary, so the messages have to be separated first.

## Repair options

1. **In the Bot API.** Restore the current event together with its priority, as the patch in the evidence does, or keep the flag per priority as Classic does. Both match Classic when two event classes share a priority, because the queue compares priorities before it asks about the running handler's class. The first keeps the queue internals that the bridge reads. The Bot APIs are kept one to one with Java as the reference, so the repair is made in Java first and every other language then follows it with the same tests (`C-006`). For .NET and Python that is the same small change. For TypeScript it means replacing its own dispatch model with Java's, because it does not interrupt a running handler at all. The repair helps the bridge only when the bridge embeds a release that has it.
2. **In the bridge.** The bridge already reaches the queue's current event to deliver recovered team messages (`IDR-001`), so it could restore it after each status event. That works with the embedded Bot API, but adds to what the bridge does around the queue.

## Evidence

[The evidence archive](AN-742-interruptible-handlers-not-interrupted-evidence.zip) holds the probe robot, the temporary test that ran it, the queue probe, the patch, the script that counted the calls, and the handler counts of the three battles. Local paths are replaced by `$COLLECTION`. The probes are not part of the test suite.
