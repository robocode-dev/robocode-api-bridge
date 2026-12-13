---
id: AN-734
type: analysis
status: active
links: [P-001, M-156, CAP-007, AN-727, AN-731, REG-001]
carried-by: [REG-001]
title: A round can begin at time 1 on the bridge when the robot's round thread starts after Tank Royale's second turn, which Classic's round-start allowance prevents
provenance: inferred
reversal-cost: low
---

# A round that begins at time 1

## Finding and consumer

Now and then, a robot's `run()` on the bridge begins at time 1, where Classic always begins it at time 0. The differential observer reported this three times: once during the full conformance run of the change that built it, and twice on 2026-12-13, against `sample.Walls` in the first of three repeats and against `sample.SpinBot` in a battle of the negative case. Its case fails on it, because no register entry accounted for it. The consumers are the deviation register, which gains an open entry, and the observer's table of accounted differences.

At the start of each round the bridge delivers Classic's start status before `run()` and sets the robot's clock to the turn Tank Royale is on at that moment (`BotPeer.dispatchInitialStatusEvent`). Time 1 therefore means that Tank Royale's second turn had already begun when the robot's round thread got that far. With Tank Royale's default turn timeout of 30 ms, and no bot sending an intent for the first turn before it ends, that is a round thread that started more than one turn timeout after the round's first tick. Classic waits for a robot's first execution with a generous allowance at the start of every round (AN-727), so a robot there always begins at time 0, however late its thread starts.

## Conditions

The spikes ran on 2026-12-13 on the maintainer's Windows 11 machine, with the bridge at `9e523a5`, the local Classic installation and source, and the harness's default Tank Royale runner, the 1.4.0 runner in the Tank Royale checkout's `runner/examples/lib`, with its default turn timeout of 30 ms. This is a prepared environment. Each spike was a throwaway conformance test that ran `ObserverProbe` on the bridge only, against `sample.Walls` and `sample.SpinBot`, five rounds a battle, and printed each round's start and first turns. Two runs also enabled the bridge's skipped-turn telemetry.

## What was measured

- **Default timeout, 16 battles, 80 rounds:** one round began at time 1, round 4 of a battle against `sample.Walls`, so not the first round and not a cold start. Its first turns showed no skipped-turn event.
- **Default timeout with skipped-turn telemetry, 8 battles, 40 rounds:** no round began late and no turn was skipped.
- **Turn timeout of 5 ms with telemetry, 8 battles, 40 rounds:** the first turn of the first round was skipped in all 8 battles, and 30 turns were skipped in all, yet every round began at time 0.

The last result rules out the simplest explanation. A robot that misses its first turn still begins at time 0, because its thread starts within a turn and only its first intent is late. A start at time 1 needs the thread itself to start after the second turn's tick, which at 30 ms took a delay this machine produced in about one round of 80.

## What was not established

What delays the round thread by more than 30 ms was not traced. It happened in a later round, so it is not the cold start AN-727 measured; a garbage collection, the operating system's scheduler, or the bridge creating the robot's new instance for the round are candidates. Why the late round showed no skipped-turn event was not traced either.

Tank Royale's first-turn timeout, which gives every round's first turn 300 ms by default, is accepted on Tank Royale's main branch but not released. It should absorb a delay of this size. That was not measured: the locally built runner from Tank Royale's main branch failed to start its server (`VerifyError: Bad invokespecial instruction`), and at one late start in 80 rounds a comparison would need many more battles than a spike affords.

## Not done

The bridge was not changed. Its start status follows the turn Tank Royale is on, which an earlier fix chose so that a robot whose first turn ran out still gets Classic's start status (the register's closed entry `initial-status-before-run`); dating it at time 0 would leave the robot's clock out of step with every later event. The difference ends for Tank Royale releases with the first-turn timeout, as `first-turn-skip-cold-bot-api` does.
