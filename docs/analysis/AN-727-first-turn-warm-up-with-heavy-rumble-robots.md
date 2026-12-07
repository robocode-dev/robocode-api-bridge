---
id: AN-727
type: analysis
status: active
links: [P-001, M-155, CAP-007, AN-016, AN-724]
title: Heavy rumble robots skip their first Tank Royale turn because a cold Bot API uses most of the turn and Classic's round-start allowance has no counterpart
provenance: inferred
reversal-cost: low
---

# First-turn warm-up with heavy rumble robots

## Finding and consumer

Heavy LiteRumble robots run through the bridge skip the first turn of the first round in practically every battle, and some skip several turns. Light robots do not. Three causes add up in that turn, and they sit in different places:

- **The Tank Royale Bot API is cold.** Before any robot code runs, the Java Bot API spends roughly 12 to 16 ms of the 30 ms turn on receiving and processing the first tick, and its first intent then takes another 8 to 11 ms to reach the server. Later in the battle the same path takes a fraction of a millisecond.
- **Tank Royale has no counterpart to Classic's round-start allowance.** Classic Robocode gives each robot up to 300 times its turn time (about 450 ms on the measuring machine) to reach its first `execute()` before turn 1 begins, and gives turn 1 ten times the normal wait, in every round. On Tank Royale the robot's `run()` starts only when the first tick has arrived, so all of the robot's setup counts against turn 1's ordinary 30 ms timeout. Because Classic is the specification, this is a parity deviation, not only a performance matter.
- **Heavy robots do a lot before their first `execute()`.** DrussGT, Diamond and Dookious need 35 to 60 ms of setup in round 1, and ScalarR needs about 200 ms, partly because it calls `System.gc()` itself at the start of every round.

The bridge's own work in turn 1 is small (two to five milliseconds), and the server's slow first update finishes before the turn's timer starts, so neither causes the skips. Garbage collection is not a cause except where a robot triggers it itself.

The consumers are the warm-up work agreed after Tank Royale 1.6.0 (making bots warm in all four Bot API languages, measured before and after) and the parity plan's deviation register (P-001, M-155), which should gain an entry for the missing round-start allowance.

## Conditions

All runs took place on 2026-12-07 on the maintainer's Windows 11 machine with 16 logical processors, which did no other work during the battles. The runner, server, booter and bot processes ran on OpenJDK 25.0.1. This is a prepared environment: it depends on the local LiteRumble collection, the jars below and that JDK.

- Bridge: built from `e62dda2` (`:runtime:jar :cli:fatJar`).
- Tank Royale: Maven Central's runner 1.6.0 (SHA-256 `4050d0e8a24fe24de7f6c8fd2d944abab122e38d3e25000410a05e8ac1ac6fd5`, the jar AN-724 checked) and Bot API 1.6.0 (SHA-1 `6e287e78271f0151613a9bb16783ca774b1d95c2`, equal to the checksum published beside it), passed to the bridge as its Bot API.
- Robots, all from `roborumble` in the read-only collection: `jk.mega.DrussGT_3.1.7`, `voidious.Diamond_1.8.22`, `voidious.Dookious_1.573c`, `aaa.r.ScalarR_0.005h.053`, `cb.fire.Firestarter_2.0f` and `jam.RaikoMX_0.32` as heavy robots, and `sample.SittingDuck_1.0`, `sample.SpinBot_1.0` and `wiki.nano.RaikoNano_1.1` as light controls.
- Classic reference: the source of Classic Robocode at `27882220c` (`v1.13.0` plus five commits), and the `robocode.cpu.constant` of the local Classic installation, 1,511,191 ns.

Every battle was a 1-vs-1 battle of a robot against a second copy of itself on an 800×600 field with Tank Royale's classic preset and its default turn timeout of 30 ms, so both participants of each battle were measured. The driver reused the compatibility harness's own staging and skipped-turn capture (AN-016) and changed nothing in the repository.

## What was measured

**Arm A, real conditions.** Each heavy robot played five battles of ten rounds at maximum speed with no diagnostics other than the bridge's skipped-turn capture, which records every skipped turn delivered to the bridge as robot, round and turn.

**Arm B, where the first turn's time goes.** Each heavy robot and each control played three one-round battles with three extra sources of timing, all on the same `System.nanoTime` clock, which on Windows is shared by every process on the machine:

- the server's opt-in turn timing diagnostics, giving when it dispatched each tick, when the turn's timer started, how long its update took, and when each intent arrived;
- a measurement-only build of the bridge runtime, made outside the repository, which recorded when the Bot API had processed each tick, when the robot's thread started, when the robot instance and its first status were ready, and when the robot called `go()`;
- JVM logs of garbage collection, safepoints and class loading in each bot process.

Arm B changes the conditions it measures. The diagnostics require a fixed speed, so the server ran at 999 turns per second instead of unlimited, and the class-loading log slows class loading. DrussGT, Diamond and Dookious therefore skipped turns 1 and 2 in arm B where arm A shows only turn 1. Arm B's figures say where time goes, not how often a robot skips.

**Arm C, later skips.** ScalarR and RaikoMX played three ten-round battles each at real speed with the measurement build and only garbage-collection and safepoint logging.

The server's diagnostics keep only their latest 24,000 records and print them when the server stops, so in a ten-round battle the first round has been overwritten by then. That is why arm B uses one-round battles. The server prints its timing only around skipped turns and at a few fixed sample turns, so for robots that did not skip, arm B has bridge-side times but no server times for turn 1.

## Observations

**Arm A.** DrussGT, Diamond, Dookious and Firestarter skipped exactly turn 1 of round 1 in every battle, both copies, and nothing else in ten rounds. ScalarR skipped a run of consecutive turns at the start of round 1 in every battle, from turn 1 to between turn 4 and turn 8. In one battle it also skipped turn 1 of round 4, and in another it skipped clusters of turns late in two long rounds (round 7 around turn 5,600 and round 9 around turn 1,750). RaikoMX never skipped turn 1. In two of its five battles it skipped a handful of turns between turn 481 and turn 497 of round 1. Two of Dookious's battles report the capture as unavailable rather than counting skips, because bot processes were stopped before they printed their records at the end of the battle. In one of them the other copy's records survived and show the same turn-1 skip. In the other, no records survived.

**Arm B, turn 1 of round 1.** The ranges cover all battles and both copies.

| Step in turn 1 | Heavy robots | Light controls |
|---|---|---|
| Server: its first update, finished before the timer starts | 13–18 ms | (not printed) |
| Server dispatch to Bot API having processed the tick | 16–21 ms, of which 12–16 ms after the timer started | (not printed) |
| Bridge: robot thread released, instance ready, first status delivered | 2–5 ms (Firestarter 16–19 ms, see below) | 2–4 ms |
| Robot setup until its first `go()` | DrussGT 34–46 ms, Diamond 51–61 ms, Dookious 49–53 ms, ScalarR about 200 ms, Firestarter 2–4 ms, RaikoMX 1–2 ms | SittingDuck about 6 ms, SpinBot and RaikoNano under 0.5 ms |
| First `go()` to the intent arriving at the server | 7.5–11 ms | (not printed) |

Measured from the start of turn 1's timer, the first intent of every heavy robot arrived after 30 ms. Firestarter's first `go()` came 32 to 42 ms after the timer started, and DrussGT's about 60 ms after it in the battle where the server printed that timer. The controls called `go()` in turn 1 and never skipped. Firestarter's 16 to 19 ms in "first status delivered" includes the robot's own handling of that status, which this measurement does not separate from the bridge's.

About twenty classes were loaded while the Bot API processed the first tick: protocol schema classes, a Gson type adapter and the Bot API's event and state mappers. Loading them costs well under the time spent, so most of that time is code running for the first time. Another fifteen or so classes, mostly the Bot API's event queue and JDK method-handle classes, were loaded between the first `go()` and the intent's arrival. No garbage collection or safepoint pause fell inside turn 1 except in the robots' own setup: Dookious spent 15 to 18 ms of its setup in collections, and ScalarR about 40 ms.

**Arm C.** ScalarR calls `System.gc()` itself, in `aaa.r.ScalarR` and `aaa.bF` (seen by disassembling the jar, without changing it). The garbage-collection log shows a full collection of 15 to 32 ms at the start of every round, before the robot's first `go()`. In round 1 there were two up to its first `go()`, about 200 ms after its thread started, and one more shortly after. Occasional ones also came in the middle of long rounds. In rounds 2 and later the robot's setup, collection included, took 15 to 32 ms and fitted the turn in these runs. Arm A's single later turn-1 skip shows that it sometimes does not fit. RaikoMX did not skip in arm C, so its turn-480 skips were not caught with timing around them.

## Classic's round-start allowance

`Battle.initializeRound` calls `RobotPeer.startRound` for every robot with a wait of `min(300 × cpuConstant, 10 s)`. `startRound` hands the robot its first status and waits until the robot has gone to sleep in its first `execute()` or the wait has run out. Only then does turn 1 begin. In `wakeupSerial` and `wakeupParallel`, turn 1 then waits `millisWait × 10` for each robot instead of the normal turn wait. Both happen in every round, not only the first. On the measuring machine that gives about 450 ms before turn 1 and about 15 ms for turn 1 itself.

On Tank Royale the bridge starts the robot's `run()` on the Bot API's bot thread, which the Bot API holds until the first tick has arrived (`waitUntilFirstTickArrived` in `BaseBotInternals`). Turn 1 has the same timeout as every other turn. Everything the robot does before its first `execute()` (allocating tables, loading its classes and data, collecting garbage) therefore has to fit, together with the Bot API's cold first tick and first intent, in one ordinary turn. The bridge cannot close this gap on its own, because the robot needs the state from the first tick before its `run()` may read its position or headings.

## What follows for the warm-up work

These are inferences from the measured times. Nothing was changed and measured yet.

- Warming the Bot API, so that its first tick and first intent cost what later ones do, would give back roughly 20 ms of turn 1 to every bot, in every language the warm-up covers. On these figures it would let robots like Firestarter, with about 20 ms of first-turn work, make turn 1. It would not be enough for DrussGT, Diamond, Dookious or ScalarR, whose setup alone exceeds the turn.
- Those robots only stop skipping with a Classic-like allowance at round start: time for each bot to finish its setup before turn 1, longer time for turn 1, or both. That changes Tank Royale's rules for every bot, not only the bridge's, so it needs a decision in Tank Royale. In the bridge it is an entry for the deviation register.
- The bridge's own warm-up would gain at most a few milliseconds and is not worth a change on these figures.
- Tuning garbage collection is not supported. The only collections that matter are ones the robots cause themselves, in Classic as well.

## Rejected and open

Measuring turn 1 with the server's diagnostics alone was rejected because their buffer has already discarded round 1 when a multi-round battle ends. Leaving the class-loading log on in arm A was rejected because it changes how often robots skip. A server-side slowness was considered and set aside: the server's first update of 13 to 18 ms finishes before the turn's timer starts, so it delays turn 1 without taking time from the bots.

Still open: what causes RaikoMX's skips around turn 480 of round 1, and whether ScalarR's skips late in long rounds come from its own mid-round `System.gc()` calls (likely, but no skip and collection were caught in the same run). The skipped-turn capture can also report a battle as unavailable when Tank Royale stops a bot process before the process prints its records. The capture reports this honestly as unavailable, not as zero skips, but it costs measurements of robots that do slow work at the end of a battle, such as Dookious saving its data.

## Limits

Only Windows and one JDK were measured, with five battles per robot in arm A and three in arms B and C. Only the Java Bot API was measured, through the bridge. The .NET, Python and TypeScript Bot APIs need their own measurement before anything is claimed for them. The Classic allowance is read from Classic's source. No Classic battle of these robots was timed. The split between the bridge and a robot's own status handling in turn 1 was not separated for Firestarter.

## Evidence

[`AN-727-first-turn-warm-up-evidence.zip`](AN-727-first-turn-warm-up-evidence.zip) holds the measurement driver, the battle worker, the patch that made the measurement build of the runtime, the analysis scripts and their output, and for every battle the harness summary, the worker's result, the server's timing records, the bridge's skipped-turn and timing marks for turns 1 to 20 of each round, and the bot processes' garbage-collection, safepoint and class-loading logs (class loading from just before the first tick onwards). Robot console output other than these marks is left out.
