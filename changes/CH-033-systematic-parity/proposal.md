---
id: CH-033
type: change
status: open
links: [P-001, G-001, M-006, PDR-005, PDR-006, IDR-007]
title: Measure Classic parity systematically and keep a register of every known gap
---

# Measure Classic parity systematically

## Why

The bridge's goal is that a legacy robot cannot tell it runs on Tank Royale (G-001). Today we find deviations one at a time. The two-engine conformance suite checks the behaviors someone thought to write a probe for. Score sweeps say that something differs but not what. The deviations found on 2026-12-03 show the pattern. A status event was visible before a robot's first `execute()`, which Classic never allows. Nobody had looked for it. It surfaced only as an intermittent test failure that had first been blamed on load. A team-message probe treated a skipped turn as a bridge fault.

The maintainer wants the bridge tested systematically for whether Classic and Tank Royale look the same to a robot, or as close as possible. Lessons should be written down as they are learned. Every known gap should be listed so it can be closed over time. This change revises [the parity campaign](../../docs/plans/P-001-bridge-parity-campaign.md) to promise that.

## What changes

P-001 gains four milestones. They come after the 1.0.0 publication (M-153 in [the distribution plan](../../docs/plans/P-002-build-distribution-and-bot-acquisition.md)), so this change does not delay the release.

- **M-154, the observable-surface map.** A table of everything a robot can observe through the Classic API, one row per robot-facing method and event. Each row records the dimensions that matter: the value returned, the point in the turn it changes, the order relative to other events, and the behavior across round boundaries and skipped turns. Each row names the unit or conformance test that covers it, or says it is uncovered. API-009 already proves that every Classic member exists. A test like it fails when a robot-facing member has no row, so the map cannot silently fall behind the API.
- **M-155, the deviation register.** One entry for each known difference between Classic and the bridge, with its status: open, closed (with the change and test that closed it), or deliberate. Deliberate entries cover hidden opponent identities (PDR-006), raw file sandboxing (IDR-007) and differing physics. Each entry links the analysis that describes it. The guide's compatibility limits and the changelog's known limitations are written from the register, so users see the same list the project works from.
- **M-156, the differential observer.** A probe robot that records everything it can observe each turn: events with their times and order, status values, and the results of API calls. It runs the same battle on both engines and compares the records automatically. The comparison checks structure and timing, not positions: event order, the turn an event arrives, return-value invariants and round transitions. Each difference it reports goes into the register or is fixed.
- **M-157, repeatable verdicts.** The conformance suite and the observer can run a case several times and report whether a difference is deterministic or intermittent. A deviation enters the register only when it reproduces. An intermittent one is investigated as a race, as EVT-005 was, instead of being dismissed as load.

Learning is written down where it is already kept. Each investigated deviation gets an analysis record, and its register entry links that record and states the lesson in one sentence. The guide's limits and the changelog are refreshed from the register at each release.

## Challenge

The assumption most likely to fail is that a turn-by-turn comparison yields a usable signal. The engines differ in physics, random start positions and thread scheduling, so two battles diverge within a few turns. A diff of everything would mostly report noise. The plan therefore compares only what should be identical regardless of position: event order within a turn, the turn an event arrives relative to the action that caused it, invariants such as a status time that equals `getTime()`, and round and battle transitions. The cheapest useful test is a spike before M-156 commits to a design. Run the observer against two sample robots on both engines and count how many differences are real deviations and how many are noise. If noise cannot be filtered, M-156 narrows to targeted probes generated from uncovered map rows instead of a general diff.

The credible alternative is to continue as now: score sweeps under M-006 plus probes written when a robot fails. That finds high-impact gaps first but never tells us what has not been looked at, which is the maintainer's concern.

An implementation could meet every exit criterion and still fail the maintainer: a map where each row names a test that checks only the trivial case. To guard against that, each row names the dimension its evidence checks, and a row covered only on one dimension counts as partly covered.

The repository has no vision artifact. This change proceeds under the goal of behavioral fidelity to Classic Robocode (G-001).
