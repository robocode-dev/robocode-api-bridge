---
id: AN-731
type: analysis
status: active
links: [P-001, M-156, M-154, M-155, M-157, CAP-007, PDR-009]
title: Whether a turn-by-turn comparison of what a probe robot observes on both engines reports mostly real deviations or mostly noise
carried-by: [CAP-007, REG-001]
provenance: inferred
reversal-cost: low
---

# Differential observer spike

## Risk and consumer

The risk in one sentence: a probe robot that records what it observes every turn on both engines may report differences that come mostly from the two battles being different battles, rather than from the bridge behaving differently from Classic Robocode.

Tank Royale has no deterministic seed, so the two battles diverge within a few turns. The parity plan's differential observer (M-156) therefore compares only what should agree whatever the positions are: the order of events within a turn, the turn an event arrives, invariants, and round and battle transitions. This spike decides whether that comparison is usable. If it is, M-156 builds one command that runs the comparison and repeats each case. If it is not, M-156 delivers targeted probes for every row the observable-surface map marks uncovered or partly covered instead. The consumer is that milestone's next change.

This document is written in two steps. The method, the classification rules and the threshold below were committed before any of the spike's battles ran, as the plan requires, and the results are added afterwards without changing them. The commit history shows the order.

## Method, fixed before the battles

**The probe.** One robot, compiled once against Classic's published API and run on both engines, as the existing trace mode does. It is an `AdvancedRobot` that spins its radar, fires at what it scans and moves in a fixed pattern, so that it meets walls, bullets and the opponent. It overrides every event handler a robot without a team can receive and prints one compact line for each turn in which it received an event other than its status, listing the events in the order it received them, each with the difference between the turn it was handled in and the event's own time. It prints a line when `run()` starts in a round, and it checks these invariants itself every turn, printing a violation when one fails:

1. Time advances by exactly one turn between consecutive `execute()` calls, except where a skipped-turn event accounts for the gap.
2. The status event's time equals `getTime()` when it is handled.
3. The status event's position, energy and heading equal the robot's getters in the same handler.
4. Energy rises only in a turn with a bullet-hit event.
5. `getOthers()` starts each round at the number of opponents, never goes below zero, and falls only in a turn with a robot-death event.
6. Velocity stays within ±8 and every heading within [0, 360).

**The opponents.** Classic's `sample.SpinBot`, an `AdvancedRobot` that circles and fires, and `sample.Walls`, a blocking `Robot` that follows the walls, both taken from the local Classic installation's read-only sample robots and packaged unchanged for both engines by the harness.

**The battles.** Each opponent plays the probe in a 1-vs-1 battle of ten rounds on both engines, three times per engine, through the harness's conformance mode at the roborumble division's parameters. That is twelve battles.

**The comparison.** For each opponent, the records of the three runs on one engine are pooled and compared with the pooled records of the other engine. A difference is reported for each of these, keyed by its dimension and subject:

- Order: two event types that were handled in the same turn on both engines, where the order seen on one engine never occurs on the other.
- Arrival: an event type seen on both engines whose set of handling delays differs between them.
- Presence: an event type seen on one engine and never on the other.
- Invariant: an invariant violated on one engine and never on the other. An invariant violated on both is a defect in the probe and is not reported.
- Transition: a per-round shape that differs: the first turn `run()` sees, the round number sequence, the terminal events of a round in order (such as death then round ended), and whether the battle-ended event arrives exactly once, after the last round.

Each reported difference also records how many runs on each engine showed it, as the repeated verdicts (M-157) do.

**Classification.** Every distinct reported difference, counted once across both opponents, is classified after investigation as one of the following:

- A real deviation: the bridge or Tank Royale behaves differently from Classic in the same situation. That has to be shown by a targeted run, by a cited place in either engine's source, or by an existing entry in the deviation register that describes it.
- Noise: the situation arose on one engine only or at a different frequency, or the harness or the probe caused it, or the spike could not settle it. A difference the spike cannot settle counts as noise, because an unsettled difference costs the same triage as a false one.

**Sensitivity check.** The comparator is also run against a copy of one bridge record with two differences injected by hand: one in-turn pair of events swapped, and one event moved one turn later. It must report both.

## Threshold, fixed before the battles

The comparison is usable when both of these hold:

1. At most half of the distinct reported differences are noise. The plan's condition for the other branch is a comparison that reports mostly noise, and this states "mostly" as more than half. If no difference is reported at all, the noise share is zero.
2. The sensitivity check reports both injected differences, so an empty result means the battles agreed rather than that the comparator saw nothing.

If either fails, the comparison is not usable and M-156 takes the targeted-probe branch.

## Conditions

All battles ran on 2026-12-11 on the maintainer's Windows 11 machine with 16 logical processors, after the method above was committed in `05a0b61`. This is a prepared environment: it depends on the local Classic installation, the jars below and the JDKs named here.

- Bridge: built from `ac5d87a` (`:runtime:jar :cli:fatJar`). The runtime jar's SHA-256 is `f46f54866b1172aaa307a0da447ba175330d0ce80201b9aa3a9c9005cc213fe2`.
- Tank Royale: Maven Central's runner 1.6.0 (SHA-256 `4050d0e8a24fe24de7f6c8fd2d944abab122e38d3e25000410a05e8ac1ac6fd5`, the jar AN-724 checked) with Bot API 1.5.0 (SHA-256 `a7d0229942111376a9fc645b8622d71258a4ad31ed9ffea1d4a15249bb45dfdc`), the pair bridge 1.0.0 ships with. Tank Royale ran on OpenJDK 25.0.1.
- Classic: the local installation, whose libraries are version 1.11.1, on Temurin JDK 17.0.17 as the harness selects it. The harness runs Classic with a fixed seed, so each opponent's three Classic runs were the same battle and differed only where timing made the probe skip turns.

The probe, the comparator, the driver scripts and every battle's raw record are in [the evidence archive](AN-731-differential-observer-evidence.zip), with local paths replaced by `$SPIKE` and `$JARS`.

## Results

**The comparison is usable.** It reported 27 distinct differences across both opponents. 20 are real deviations and 7 are noise, a noise share of 26%, well under the threshold of half. The sensitivity check reported both injected differences, a swapped status and scan pair and a scan moved one turn later, and neither had been reported before the injection. Both conditions hold, so M-156 takes the comparison branch.

The 20 real differences come from five causes, none of them in the deviation register. Each was settled by a targeted run of a variant of the probe that prints every event the moment it is handled, with a sequence number and the handling thread, and where noted by a cited place in the bridge's source:

1. **Hit-by-bullet and hit-robot priorities are swapped.** The bridge registers `HitByBulletEvent` at priority 40 and `HitRobotEvent` at 20 (`BotPeer.setupEventPriorities`), where Classic, and the bridge's own `HitByBulletEvent` class, use 20 and 40. A robot hit by a bullet in the turn it hits a wall or a robot therefore handles the bullet first on the bridge and last on Classic. Reported as the order of hit-by-bullet against hit-wall and against hit-robot.
2. **Win and death arrive a turn early on the robot's clock.** On Classic, the final turn's status, hits and robot deaths are handled first and the win or death after them, all at the same time. On the bridge, the win or death event is handled before that turn's status, while `getTime()` still shows the previous turn, so its own time is one turn ahead. Reported as the arrival of win and death, the order of status against win, and part of the round's terminal shape.
3. **Round-ended and battle-ended run on the Bot API's network thread.** The targeted run showed `onRoundEnded` and `onBattleEnded` handled on `HttpClient-1-Worker-0` while every other handler ran on the round's robot thread (the spike observed the thread name and did not trace the Bot API's code path that calls `BotPeer`'s round-ended handler). Classic handles them on the robot thread, before that turn's status, as the first events of the final turn. On the bridge they can run before, during or after the robot's handling of the final turn. Reported as the arrival of round-ended, its order against status, bullet hit, hit-by-bullet, robot death and win, the order of battle-ended against status and hit-by-bullet, and the round's terminal and battle-ended shapes.
4. **Custom events fire a second time, a turn late.** A condition true at turn 50 fired at turn 50 on both engines, and on the bridge fired again at turn 51, after turn 50's `execute()` returned. The bridge's `getTime()` reads the last delivered turn (`BotPeer.getTime`). The inferred cause, not yet traced in the Bot API, is that the Bot API tests the condition again for the next turn while the robot's clock still shows the previous one. Reported as the order of custom events against scans, bullet hits and bullet misses.
5. **The robot keeps running after its round ends.** Once the round is over the bridge returns from `execute()` without a new turn, and the getters then report an energy of -1 (`BotPeer.getEnergy`, which returns -1 once the round's thread is stopping so a rewritten run loop ends) while a late status event still reports the real energy. On Classic the robot's thread never runs again after the round ends. Reported as invariant 1 (time did not advance, in one run of three) and invariant 3 (status and getters disagree, in every run).

The targeted run also showed something the comparator was not set up to see: on the bridge a robot that dies reads a negative energy in its last turn, such as -10, where Classic reports 0.

The 7 differences classified as noise:

- **Situations that arose on one engine only.** Against `sample.Walls`, the probe won rounds only on the bridge, so robot-death and win events appear only there, and only Classic's runs skipped turns, so skipped-turn events and invariant 4 appear only there. Invariant 4 failed because Classic dropped a bullet-hit event while the probe skipped turns, which the bridge never got the chance to show. The probe also scored much higher on the bridge against both opponents. With a fixed Classic seed that is one Classic battle per opponent, which is not enough to call it a score gap.
- **A defect in the probe.** The reversed orders of status, robot death and bullet hit appear only in turns where the probe printed the same buffer twice. Its event buffer is not synchronized, and the bridge's round-ended handler appended to it from the network thread while the robot thread flushed it. The appearance of round-ended twice in a round has the same origin. The underlying cross-thread delivery is cause 3, but these particular differences are the probe's.

## What this means for M-156

The comparison is worth building. Five unknown causes surfaced from two sample robots in twelve short battles, and most of the noise had an obvious source. M-156's next change builds the comparison as one command, runs each case a stated number of times, and fixes the five causes above or enters them in the deviation register.

The spike shows four things that change needs to get right:

- The probe must make its records thread-safe and print each event as it is handled, with a sequence number, rather than buffering a turn. Otherwise cause 3 corrupts the record itself.
- A presence difference needs a frequency check before it is reported, because an event that one engine never produced is usually a different battle rather than a different engine.
- Classic's fixed seed makes its repeats the same battle. Repeats must either vary the seed or be counted as one observation.
- Energy at death, and other values a robot reads at a round's end, deserve their own invariants.

## What was rejected

Comparing whole per-turn states, as trace mode does, was not tried. The plan already rules it out, because positions, scans and scores diverge within a few turns once the engines play different battles. Grouping events by the turn printed in the console would not have separated Classic's real round-end order from a console artifact, so the targeted run printed handling order directly. It confirmed that Classic does handle round-ended first in the final turn.
