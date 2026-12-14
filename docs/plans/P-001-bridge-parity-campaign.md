---
id: P-001
type: plan
status: active
links: [G-001, P-002, PDR-005, PDR-006]
title: Make the bridge's parity claims measurable, then close the gaps it measures
provenance: inferred
reversal-cost: high
---

# P-001 — Make the bridge's parity claims measurable, then close the gaps it measures

## The campaign

`G-001` asks for behavioural fidelity against classic Robocode. This campaign is the work of getting there, and it is sequenced around one observation: the bridge's parity claims cannot currently be checked cheaply enough to act on.

The instrument that exists is a sweep that plays every rumble jar against a copy of itself on both engines and compares scores. It takes a night, it is statistical, and it reports a quantity rather than a cause. That has already cost the project: the event-queue defect that broke radar locks and stalled rounds was first attributed to the wrong function, and was found only after a redesign that was undertaken for other reasons.

So the campaign builds the instrument before it closes the gaps. `M-001` comes first not because it is the most valuable milestone but because every milestone after it is guesswork without it.

## Current delivery priority

The next delivery is the installable preview in [the distribution and usage plan](P-002-build-distribution-and-bot-acquisition.md): assemble the package (M-145), document the first battle (M-146), and verify the candidate installation (M-149). This explicitly takes priority over resuming the next broad parity batch. `clue next` lists unfinished work across active plans; if it offers M-006 first, follow this delivery order rather than automatically continuing the robot list.

The parity campaign stays active, and M-006's exit criterion remains unchanged. During preview work, prioritize reproducible startup failures, crashes, hangs, broken team operation, and regressions in basic robot behavior. Separate subject failures from opponent-pool and harness failures before attributing them to the bridge. Retest repairs against affected cases and the relevant regression checks. A further score-only batch needs a named hypothesis or a concrete release question; reconfirming an already known score gap is not the default next task.

Each difficult case needs a recorded symptom, current evidence, responsible component when known, and a useful next experiment or a documented information boundary. Difficulty alone does not prove a robot defect. Cases with no feasible discriminating experiment can remain unresolved and lower priority without being reported as repaired. The delivery policy is [preview usability before comprehensive parity closure](../decisions/PDR-005-preview-before-comprehensive-parity-closure.md).

Real-opponent-name-dependent strategy is a documented robot limitation under [the opponent-anonymity policy](../decisions/PDR-006-opponent-identity-dependence-is-a-robot-limitation.md). The original measurements remain in the registry, but this cause does not require exposing hidden names or block a preview. Stable identity, accepted anonymous-name formatting, team APIs, and otherwise unexplained runtime failures remain bridge responsibilities.

## Milestones

| ID | Milestone | Exit criterion | Status |
|---|---|---|---|
| M-001 | test foundation | The unit tier runs in CI over the adapter's mapper classes; the conformance tier runs classic's test robots against both engines from one stated expectation; the harness runs each division at its official parameters, averages repeats, and aborts on a Tank-Royale-only exception. The criteria those tiers prove are active rather than `@draft`. | done |
| M-002 | score gaps where Tank Royale scores lower | Every bot the report flags as scoring materially lower has been re-measured under the current bridge at official parameters, and each is either within the band or has a named cause recorded in analysis. | done |
| M-003 | score gaps where Tank Royale scores higher | The same, for bots scoring materially higher. A bot scoring *better* under the bridge is as much a fidelity defect as one scoring worse, and is easier to overlook. | done |
| M-004 | file I/O sandboxing | Robot file I/O is confined to the robot's data directory as classic confines it, and the bot that surfaced the defect completes a battle without the access errors it currently produces. | done |
| M-005 | team robot support | The wrapper produces runnable Tank Royale bot directories for team jars, and the team division is no longer skipped by the harness. | done |
| M-007 | every peer method is proven to route correctly | Each method on the five `robocode.robotinterfaces.peer` interfaces has a unit test proving which Bot API call it makes and with what arguments, and a reflective coverage check fails the build when a method has none. | done |
| M-006 | versioned parity campaign across all three divisions; preview delivery in P-002 takes priority | Every discoverable robot jar and team has a pinned, official-parameter parity case against classic Robocode. Every asymmetric outcome, error, hang, and confirmed score gap is diagnosed and retested after its repair; the tracked registry contains no unresolved bridge or Tank Royale discrepancy. | todo |
| M-154 | observable-surface map; after M-153 | Every robot-facing method and event of the Classic API has a row in the map stating the dimensions a robot can observe (value, point in the turn, order, round transitions and skipped turns), and per dimension the test that proves it, that it is uncovered, or that it is deliberately out of scope with the reason; a row proven on only some of its dimensions is marked partly covered. A test fails when a robot-facing member of Classic's published API has no row. | done |
| M-155 | deviation register; after M-153 | The register reconciles every difference between Classic and the bridge recorded in active analyses, in the parity registry's unresolved cases, and in the guide's and changelog's limitations: each is an entry with status open, closed or deliberate, the analysis that describes it, and a one-sentence lesson; a closed entry names the change and test that closed it, and a deliberate entry names its decision, such as hidden opponent identities (`PDR-006`) or raw file sandboxing (`IDR-007`). The guide's compatibility limits and the changelog's known limitations agree with the register's open and deliberate entries. | done |
| M-156 | differential observer; after M-154, M-155 and M-157 | A spike runs a probe robot that records what it observes each turn against two named sample robots on both engines, and an analysis records how many reported differences were real deviations and how many were noise, measured against a threshold that decides the branch and that the analysis states before the spike's battles run. If the comparison is usable, one command compares the records by event order, arrival turn, invariants and round transitions, runs a case a stated number of times as `M-157` does, and every difference it reports on the sample robots is fixed or entered in the register. Otherwise the milestone delivers a targeted probe for every row the map marks uncovered or partly covered, or marks that row deliberately out of scope on the map, with the reason. | done |
| M-157 | repeatable verdicts; after M-155 | The conformance suite can run a case a stated number of times and report each difference as deterministic or intermittent. A deviation enters the register only after it reproduces, and an intermittent one gets an analysis of its cause rather than a load explanation alone. | done |

## Evidence doors

One door per criterion the extraction could not prove. The campaign milestones above say what is being built and in what order; these say exactly which promise each piece of that work discharges, so no unproven promise can hide inside a milestone that closes for other reasons.

They are bookkeeping rather than a second plan. A door closes when its criterion stops being `@draft`.

| ID | Proves | Exit criterion | Status |
|---|---|---|---|
| M-101 | `EVT-001` | Dropped: `EVT-001` retired (`IDR-005`); see `M-143` for its successor `EVT-015`. | dropped |
| M-102 | `EVT-002` | `EVT-002` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-103 | `EVT-003` | Dropped: `EVT-003` retired (`IDR-003`); see `M-141` for its successor `EVT-013`. | dropped |
| M-104 | `EVT-004` | `EVT-004` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-105 | `EVT-005` | `EVT-005` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-106 | `EVT-006` | `EVT-006` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-107 | `EVT-007` | Dropped: `EVT-007` retired (`IDR-004`); see `M-142` for its successor `EVT-014`. | dropped |
| M-108 | `EVT-008` | `EVT-008` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-109 | `EVT-009` | `EVT-009` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-110 | `EVT-010` | `EVT-010` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-111 | `PHY-001` | `PHY-001` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-112 | `PHY-002` | `PHY-002` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-113 | `PHY-003` | `PHY-003` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-114 | `PHY-004` | `PHY-004` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-115 | `PHY-005` | `PHY-005` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-116 | `PHY-006` | `PHY-006` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-117 | `PHY-007` | `PHY-007` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-118 | `PHY-008` | `PHY-008` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-119 | `FIO-001` | `FIO-001` is active, with evidence attributable to it. Work lands under M-004. | done |
| M-120 | `FIO-002` | `FIO-002` is active, with evidence attributable to it. Work lands under M-004. | done |
| M-121 | `FIO-003` | `FIO-003` is active, with evidence attributable to it. Work lands under M-004. | done |
| M-122 | `FIO-004` | Dropped as a closeable door under `M-004`: `IDR-007` found that classic's own evidence for `FIO-004` depends on blocking raw file access, which the bridge does not do, so no evidence this door could gain would prove the criterion. `FIO-004` stayed `@draft` until `IDR-012` superseded `IDR-007`: the bridge now sandboxes robot code as Classic 1.12.0 does, and `FIO-004` is proven. | dropped |
| M-123 | `SCORE-001` | `SCORE-001` is active, with evidence attributable to it. Work lands under M-006. | todo |
| M-124 | `SCORE-002` | `SCORE-002` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-125 | `SCORE-003` | `SCORE-003` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-126 | `SCORE-004` | `SCORE-004` is active, with evidence attributable to it. Work lands under M-002. | todo |
| M-127 | `SCORE-005` | `SCORE-005` is active, with evidence attributable to it. Work lands under M-003. | todo |
| M-128 | `SCORE-006` | `SCORE-006` is active, with evidence attributable to it. Work lands under M-006. | todo |
| M-129 | `TEAM-001` | `TEAM-001` is active, with evidence attributable to it. Work lands under M-005. | done |
| M-130 | `TEAM-002` | `TEAM-002` is active, with evidence attributable to it. Work lands under M-005. | done |
| M-131 | `TEAM-003` | `TEAM-003` is active, with evidence attributable to it. Work lands under M-005. | done |
| M-132 | `HARN-001` | `HARN-001` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-133 | `HARN-002` | `HARN-002` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-134 | `HARN-003` | `HARN-003` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-135 | `HARN-004` | `HARN-004` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-136 | `HARN-005` | `HARN-005` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-137 | `HARN-006` | `HARN-006` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-138 | `HARN-007` | `HARN-007` is active, with evidence attributable to it. Work lands under M-001. | todo |
| M-139 | `EVT-011` | `EVT-011` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-140 | `EVT-012` | `EVT-012` is active, with evidence attributable to it. Work lands under M-001. | done |
| M-141 | `EVT-013` | `EVT-013` is active, with evidence attributable to it. Successor to `EVT-003` (`M-103`). Work lands under M-001. | done |
| M-142 | `EVT-014` | `EVT-014` is active, with evidence attributable to it. Successor to `EVT-007` (`M-107`). Work lands under M-001. | done |
| M-143 | `EVT-015` | `EVT-015` is active, with evidence attributable to it. Successor to `EVT-001` (`M-101`). Work lands under M-001. | done |
| M-148 | `HARN-008` | `HARN-008` is active, with evidence attributable to it. Work lands under M-006. | done |

## Systematic parity measurement

The milestones `M-154` to `M-157` turn parity from a list of probes into a measurement of the whole robot-facing surface. On 2026-12-03 two intermittent tier-2 failures were traced to causes: a status event visible before a robot's first `execute()`, which Classic never allows, and a team-message probe that treated a skipped turn as a bridge fault. Neither had been looked for, and the first was initially blamed on host load. The map (`M-154`) shows what has not been looked at. The register (`M-155`) keeps every known gap and its lesson in one place, and the user-facing limits are written from it. Repeatable verdicts (`M-157`) separate races from noise. The observer (`M-156`) finds differences nobody thought to probe for.

The observer compares only what should be identical whatever the positions: event order within a turn, the turn an event arrives, invariants, and round and battle transitions. Physics, random start positions and scheduling make the two battles diverge within a few turns, so a comparison of everything would report mostly noise. A spike on two sample robots decides whether the general comparison is usable before `M-156` commits to it. The credible alternative is to keep to score sweeps under `M-006` and probes written when a robot fails; that finds high-impact gaps first but never shows what has not been looked at. A map row that names a test checking only the trivial case would meet the letter of `M-154` and still mislead, so a row counts as covered only on the dimensions its evidence checks. A dimension marked out of scope on the map does not reach the guide or the changelog the way a register entry does, so the reason written on the mark is what a reviewer checks to tell an honest exclusion from an awkward row set aside. These milestones follow the 1.0.0 publication in [the distribution plan](P-002-build-distribution-and-bot-acquisition.md) and do not change `M-006`'s exit criterion.

## Why this order

`M-002` and `M-003` sit immediately after the foundation because their bots are the only concrete evidence of divergence the project has, and because their current numbers are uninterpretable: they were measured before the event-dispatch redesign and the Bot API upgrade, and the project's own note on them is to re-test before concluding anything. They are cheap to re-measure once `M-001` lands and expensive to reason about before then.

`M-004` follows because it is a known, located, unambiguous defect — the bridge does not sandbox robot file I/O at all — rather than an unexplained divergence. It is deferred behind the score gaps only because a robot writing outside its data directory produces loud errors that are already visible, while a robot turning at the wrong rate does not. It closed on the `getDataFile`/`getDataDirectory` redirection and quota rules (`FIO-001`–`FIO-003`); `FIO-004`'s broader raw-`java.io` confinement turned out to depend on classic's block on raw file access, which the bridge does not have (classic enforces it with a `SecurityManager` and, from 1.11.2 on, also by rewriting and verifying robot bytecode; `AN-735`), so `M-122` dropped as a closeable door and `FIO-004` stays `@draft` (`IDR-007`).

`M-005` is last of the implementation milestones because it is the only one that is greenfield rather than a repair, and because the team division is the smallest. Its mapping decision is resolved (`AN-013`, `ADR-002`), the wrapper/peer groundwork landed in `CH-010`, and `CH-011` closes the runnable-team criterion by running grouped team entries through both engines. `CH-017` closes the remaining `TEAM-002` identity door with the authoritative Tank Royale name map and two-engine evidence; `M-006` remains open for the full parity campaign.

`M-006` closes the campaign by keeping a versioned parity case for every collection subject and resolving the cases that differ. It is deliberately not first: sweeping at official parameters before the foundation exists would produce another set of numbers nobody can act on.

## What would change this plan

Evidence that the score gaps in `M-002` and `M-003` share a single cause would collapse both into one milestone. The event-queue defect already demonstrated that a single engine-level bug can produce divergence across many unrelated bots, so this is a live possibility rather than a hypothetical, and `M-001`'s conformance tier is the thing most likely to reveal it.

If the observer spike shows that turn-by-turn records cannot be compared without mostly reporting noise, `M-156` narrows to targeted probes for the map's uncovered and partly covered rows, and the map becomes the main instrument for finding gaps.
