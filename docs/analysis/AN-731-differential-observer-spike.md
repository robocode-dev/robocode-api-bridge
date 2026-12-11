---
id: AN-731
type: analysis
status: active
links: [P-001, M-156, M-154, M-155, M-157, CAP-007, PDR-009]
title: Whether a turn-by-turn comparison of what a probe robot observes on both engines reports mostly real deviations or mostly noise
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

To be completed with the results: the bridge revision and build, the Tank Royale runner and the Bot API embedded in the bridge, the Classic installation, the JDKs and the machine.

## Results

Not yet run.
