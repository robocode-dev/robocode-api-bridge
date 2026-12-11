---
id: CH-041
type: change
status: open
links: [P-001, M-156, CAP-007, CAP-001, CAP-002, REG-001, AN-731, PDR-009, G-001]
title: Compare what a probe robot observes on both engines, fix the three deviations it found that the bridge can fix alone, and register the rest
---

# Differential observer

## Why

The parity campaign ([P-001](../../docs/plans/P-001-bridge-parity-campaign.md)) asks for an observer that finds differences nobody thought to probe for (`M-156`). The spike in [AN-731](../../docs/analysis/AN-731-differential-observer-spike.md) decided that the comparison is usable. A probe robot that records the events it handles each turn was run against `sample.SpinBot` and `sample.Walls` on both engines. A comparison of event order, arrival turn, invariants and round transitions reported 27 differences, of which 20 were real deviations from five causes the register did not know. That is under the threshold, fixed before the battles ran, of at most half noise. M-156's exit criterion now requires one command that runs the comparison, repeats it as the repeated verdicts (`M-157`) do, and leaves every difference it reports on the sample robots fixed or entered in the register.

## What changes

- **The observer probe.** `ObserverProbe` joins the bridge-owned conformance robots. It is the spike's probe with the spike's lessons applied. Its record is thread-safe, because the bridge calls the round-end handlers from another thread. It allows a heading of exactly 360 degrees, which Classic itself reports. It does not count a rise in energy as a violation after skipped turns, during which Classic drops events.
- **The comparison**, a class in the conformance module. It reads the probe's records from both engines and reports each difference by dimension and subject: the order of two events handled in the same turn, the delay between an event's time and the turn it is handled in, an invariant broken on one engine only, and the shape of round and battle transitions. An event type seen on one engine only is listed but does not fail the comparison, because the spike showed that this usually means the two battles differed. New criterion **HARN-011** (Unit) in [CAP-007](../../docs/capabilities/CAP-007-compatibility-harness/README.md) states what the comparison reports and what it does not. It is proven against fixed records, including the spike's sensitivity check of an injected swap and an injected delay.
- **The command.** A conformance case runs the probe against both sample robots on both engines and fails on any difference that no open register entry accounts for. Each accounted difference names its register entry in a table the test checks against the register. `./gradlew :conformance-test:test --tests '*ObserverConformanceTest' -Pconformance.repeats=3` is the one command, and the repeat property classifies each difference as deterministic or intermittent. Classic would replay the same battle on every repeat because the harness fixes its seed, so the observer gives Classic a different seed on each repeat. New criterion **HARN-012** (Integration) states that every difference on the sample robots is accounted for.
- **Three fixes**, each restoring Classic behaviour:
  - Hit-by-bullet events get Classic's default priority 20 and hit-robot events 40. The bridge had them swapped. New criterion **EVT-016** (Unit) states that every event's default priority is Classic's.
  - A custom condition is tested once per turn, after that turn's status, with `getTime()` showing that turn. The Bot API tests conditions every time it dispatches events, which can be more than once per turn, and before the bridge has delivered the turn's status. So a condition fired twice, the second time a turn late. New criterion **EVT-017** (Unit).
  - A robot's energy is never reported below zero. Tank Royale reports a destroyed bot's energy as negative, and Classic reports 0. New criterion **PHY-009** (Unit) in [CAP-002](../../docs/capabilities/CAP-002-physics-and-state-parity/README.md). The -1 the bridge returns after a round ends to stop a rewritten run loop is a separate, registered deviation and stays.
- **Two register entries** for the deviations the bridge cannot fix without changing how it hooks into the Bot API's event flow. Both are deterministic and cite AN-731:
  - a win or death event arrives before the final turn's status, while `getTime()` still shows the previous turn;
  - round-ended and battle-ended run on the Bot API's network thread, so they can interleave with the final turn's other handlers, and the robot's thread keeps running after the round ends, reading an energy of -1.

  Three closed entries record the fixes above with their tests.
- **A third register entry, found by the observer itself.** In the full conformance run the bridge skipped a turn in the case against `sample.Walls`, which it had not done in the spike, and the observer reported that skipped-turn events arrive after the turn's status and dated by the skipped turn. Forced skips reproduced it in every skip, and [AN-732](../../docs/analysis/AN-732-skipped-turn-events-after-status.md) records it. It is registered as deterministic and accounted for in the observer's table rather than fixed here, because its order comes from the same tick handling as the round-end deviations.
- CAP-007's design describes the observer, and AN-731 records the artifacts that carry it. `M-156` is marked done at the digest.

## Challenge

The assumption most likely to fail is that the comparison stays quiet enough on repeated runs for a conformance case. The spike ran three battles per engine and opponent; a repeat count of three or five gives the bridge more chances to show a timing-dependent order. The cheapest test is to run the new case with three repeats after the fixes. If an unaccounted difference appears that the battles cannot settle, the case keeps listing it, and the change either registers it from an analysis or narrows the comparison, saying which.

The credible alternative is to keep the comparator as a Python mode of the compatibility harness, beside the existing trace mode. It was not chosen because the repository's evidence export reads JUnit results only, so the comparison's tests would prove nothing for its criterion, and because a conformance case gets repeated verdicts for free.

A second alternative is to fix the two remaining causes in this change too. The round-end handlers would have to move from the Bot API's network thread to the robot's thread, and the wrapper's rewritten run loops stop on the -1 energy that this order produces. That is a redesign of round-end handling with its own risk to every robot, so it is registered now and left to its own change.

An implementation could meet every criterion and still fail the maintainer if the accounted-difference table grew to absorb any new difference. The guard is that each table row names an open register entry whose analysis describes that difference, and review checks the rows against AN-731.

This change does not update the observable-surface map's rows. The observer measures event order and arrival for the events the probe meets, which the map could credit as covered, but that is bookkeeping for later work.

The repository has no vision artifact. This change proceeds under the goal of behavioural fidelity to Classic Robocode (`G-001`).

## Identity allocation

`CH-041`, `HARN-011`, `HARN-012`, `EVT-016`, `EVT-017`, `PHY-009` and `AN-732` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
