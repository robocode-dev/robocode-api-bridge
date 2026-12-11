---
id: AN-732
type: analysis
status: active
links: [P-001, M-156, CAP-001, CAP-007, AN-731, REG-001]
carried-by: [REG-001]
title: The bridge delivers skipped-turn events after the turn's status and dated by the skipped turn, where Classic delivers them first and dated by the turn they arrive in
provenance: inferred
reversal-cost: low
---

# Skipped-turn events arrive after the status

## Finding and consumer

When a robot skips turns, Classic Robocode hands it one skipped-turn event per skipped turn at the start of the next turn it gets, before that turn's status. Each event carries the time of the turn it is delivered in. The bridge hands the robot the same events after that turn's status, and dates each one by the turn that was skipped. A robot can therefore receive a skipped-turn event dated one or two turns after its own clock. The difference is deterministic: every skipped turn the bridge reported in the runs below showed it.

The differential observer (M-156) reported it the first time the bridge skipped a turn in its case against `sample.Walls`, during the full conformance run of the change that built the observer (CH-041): `ARRIVAL Sk: Classic [0], bridge [-1, 0]` and `ORDER Sk/St: Classic [Sk before St], bridge [St before Sk]`. AN-731's spike had not seen it, because the bridge skipped no turns during the spike's battles. The consumer is the deviation register, which gains an open entry, and the observer's table of accounted differences.

## Conditions

The runs took place on 2026-12-11 on the maintainer's Windows 11 machine, with the bridge at CH-041's working tree on `52ec460`, Tank Royale's runner 1.6.0 and Bot API 1.5.0, and the local Classic installation. This is a prepared environment.

## What was measured

**Classic.** AN-731's three Classic battles against `sample.Walls` each had one stretch of skipped turns, of two, four and three turns. Each time the probe's record shows the skipped-turn events first, then the status, all handled at the same time as their own: `ev=Sk:0,Sk:0,St:0`, `ev=Sk:0,Sk:0,Sk:0,Sk:0,St:0` and `ev=Sk:0,Sk:0,Sk:0,St:0` (the number after each event is the turns between the event's time and the turn it was handled in).

**The bridge.** A variant of the observer probe that prints every event the moment it is handled, with a sequence number, played two 3-round battles against `sample.Walls` with Tank Royale's turn timeout lowered to 2.5 ms to force skipped turns. The bridge reported 9 and 7 skipped turns. In both battles the first turn showed the status of time 0 followed by skipped-turn events dated 0, 1 and 2, all handled at time 0. Later skips showed the status of a turn followed by the skipped-turn event. Of the 16 events, 11 were dated at the turn they were handled in, 3 one turn later and 2 two turns later. None arrived before its turn's status.

The bridge sets each event's time from the skipped turn's own number (`BotPeer.dispatchSkippedTurnEvent`). The order follows from the bridge delivering the status from the tick before the Bot API dispatches the skipped-turn events. Why the Bot API dispatches them after the tick was not traced.

## Not done

The bridge was not changed. Dating the events by the turn they are delivered in is a small change, but the order would remain, and that belongs with the registered round-end order deviations, which also come from how the bridge receives the tick. Whether a robot's `getSkippedTurn()` uses Classic's numbering was not checked.
