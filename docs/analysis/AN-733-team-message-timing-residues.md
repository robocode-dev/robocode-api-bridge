---
id: AN-733
type: analysis
status: active
links: [CAP-006, IDR-001, AN-725, AN-726, REG-001]
carried-by: [REG-001]
title: Five narrow ways the bridge still times team messages differently from Classic after keeping a stalled robot's messages
provenance: inferred
reversal-cost: low
---

# Team-message timing that still differs from Classic

## Finding and consumer

The change that made the bridge keep the team messages a stalled robot would otherwise lose (AN-725) was reviewed eight times. The reviews left five differences between Classic and the bridge in how team messages are dated, aged and nested. Each was accepted as outside that change, and none was registered. This analysis checks each against the code and records it, so that the deviation register lists it as an open entry. The consumer is the deviation register.

1. **A recovered message is dated one turn early.** The bridge notes the robot's turn when an execution begins, before `go()` waits for the next tick (`BotPeer.beginExecution`). Classic queues and dates the robot's messages at that execution's own turn. A message the bridge delivers after the Bot API dropped it therefore carries a time one turn before Classic's. Aging is unaffected, because the bridge's clock is consistently one turn behind, so the message is discarded at the same execution as in Classic. Only `MessageEvent.getTime()` differs.
2. **A message the Bot API delivers keeps the Bot API's timing.** Classic dates a message at the robot's first execution after it arrives and discards it two of the robot's turns later. The Bot API dates it by its arrival turn (`MessageEventMapper.map`) and discards it two turns after arrival. For a robot that keeps up, the two agree. For a robot that falls one or two turns behind, the Bot API's message is dated earlier than Classic's, and a message Classic would already have discarded can still be delivered. IDR-001's exception covers only messages the queue drops, so this is the Bot API's behaviour passed through.
3. **An interruptible message handler holds a dropped message back.** When a message handler has called `setInterruptible(true)` and then makes a blocking call, Classic restarts the handler with the next message of the same priority (`EventManager.processEvents`, the branch that throws when the next event's priority equals the running handler's and that priority is interruptible). The bridge delivers no held message after a blocking call inside a handler of message priority or higher (`BotPeer.endBlockingCall`), so it waits until the handler returns, and by then the message may have aged out. IDR-001 and the CAP-006 design already name this as a known gap.
4. **A narrow race can date a recovered message late.** Bot API 1.5.0's `WebSocketHandler.handleTick` stores the new tick before it calls the bridge's tick hook, which records the tick's messages. A robot whose execution begins in that window reads the new turn and marks the held messages loaded before the new tick's message is recorded, so that message stays unmarked. Usually the queue then dispatches it itself and nothing differs. Only if the robot stalls again and the queue drops it does the bridge date it at a later execution, so it ages later than in Classic and can be delivered after Classic would have discarded it.
5. **A message a robot sends itself follows its own timing.** Tank Royale does not route a message back to its sender, so the bridge delivers such a message itself (the closed register entry `classic-team-self-message-not-looped-back`). It dates the message by the turn it delivers it in, never ages it out, lists it among the robot's pending events only while its handler runs, and delivers it at Classic's default message priority even when the robot has changed that priority (`BotPeer.dispatchPendingSelfTeamMessages`). It also delivers it after any `execute()`, including one inside a message handler, so it can run nested inside a handler of the same priority, which Classic never does. Classic routes a robot's message to itself like any other, through the queue at its next execution, so it is dated, aged, listed and prioritised as every other message. The change that kept stalled robots' messages tried to bring self-sent messages in line, found that its version held them too long and dated them wrongly, and restored them as they were.

## Conditions

The analysis was made on 2026-12-13 by reading code, with the bridge at `5337461`, the Tank Royale Bot API at tag `v1.5.0`, and the local Classic Robocode source (`TeamRobotProxy.loadTeamMessages`, `EventManager.processEvents`). The five differences come from the review reports of that change, which cite the same code. No battle was run for this analysis.

## What was not established

None of the five was reproduced in a battle. The first, second, third and fifth follow from the code whenever their conditions hold, so the register marks them deterministic. The fourth depends on thread timing and is marked intermittent. No robot is known to fail from any of them: a robot would have to compare a message's time with its own, rely on a message handler being interrupted, or send messages to itself from inside a message handler.

The review also recorded that the stall probe's Classic side checks only that one round was complete. That is deliberate, not a difference: Classic is the reference there, and its own loss or repeat of a late sender's message is recorded in AN-726 and the register entry `classic-late-sender-message-loss-or-repeat`.

The review also saw `InitialStatusConformanceTest` fail once, for no cause anyone found. It passed 12 runs on 2026-12-09, and on 2026-12-13 it passed all 10 runs of `./gradlew :conformance-test:test --tests '*InitialStatusConformanceTest' -Pconformance.repeats=10` on both engines, with the bridge at `5337461`. With no failure to reproduce, nothing is registered for it. If it fails again, the repeated run classifies the failure as deterministic or intermittent.

## Not done

The bridge was not changed. Dating recovered messages at the turn the execution reaches, and closing the race, look small, but both change how the bridge keeps IDR-001's exception and need their own change. The second difference disappears only when the Bot API keeps team messages as Classic does, which is also when IDR-001's exception ends.
