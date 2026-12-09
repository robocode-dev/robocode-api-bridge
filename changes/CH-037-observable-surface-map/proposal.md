---
id: CH-037
type: change
status: open
links: [P-001, M-154, CAP-003, G-001]
title: Map every robot-facing member of the Classic API to the evidence for what a robot can observe through it
---

# The observable-surface map

## Why

The parity campaign ([P-001](../../docs/plans/P-001-bridge-parity-campaign.md)) asks for a map of everything a robot can observe through the Classic API, so the project can see what it has not yet looked at (`M-154`). Today the two-engine conformance suite checks the behaviours someone thought to write a probe for, and nothing shows which parts of the API no test has examined. API-009 already proves that every robot-facing member of Classic's published API exists in the runtime; it says nothing about whether a member behaves as in Classic.

## What changes

- **The map.** A new artifact, MAP-001 at `docs/parity/observable-surface-map.md`, has one row for every robot-facing member of Classic's published robot API, using the same definition as API-009: every public or protected constructor, method and field of the public classes in Classic's `robocode` packages, without the battle-control package and the loader internals API-009 excludes by name. Rows are grouped under their class.
- **Dimensions.** Each row has a cell for each of the five dimensions `M-154` names: the value (what the member returns, or the state a command changes), the point in the turn at which it changes or takes effect, its order relative to other events, its behaviour across round transitions, and its behaviour across skipped turns. A cell holds the names of the tests that prove that dimension, `uncovered`, `out of scope` with the reason, or `—` where a robot cannot observe that dimension through the member, such as the point in the turn of a pure function. The page states the rules for which dimensions apply to which kinds of member.
- **Row status.** Each row states `covered` when every dimension that applies names a test, `uncovered` when none does, and `partly covered` otherwise. A dimension marked out of scope is not proven, so it never makes a row covered.
- **First population.** Each existing test of the runtime and the conformance suite is read and entered against the members and dimensions its assertions check. A test is named only for a dimension its assertions actually check, following the plan's rule that a row counts as covered only on the dimensions its evidence checks. Every other applicable dimension starts `uncovered`.
- **New criterion API-010** in [CAP-003](../../docs/capabilities/CAP-003-robocode-api-surface-fidelity/README.md), proven by Unit tests in the runtime: the map has exactly one row for each robot-facing member of the pinned Classic API and no row for anything else, every cell uses the vocabulary above, every named test exists in the repository's tests, every dimension the page's rules say does not apply is marked so, and every row's status agrees with its cells. A missing member is reported with a row ready to paste.
- **A `docs/parity/` folder** with its index. The deviation register of `M-155` is expected to live beside the map.
- `M-154` is marked done in P-001 at the digest.

## Challenge

The assumption most likely to fail is that a test can be honestly attributed to a member and a dimension by reading it. Most conformance tests check a behaviour that spans several members, and a reader can over-credit a test that touches a member without checking the named dimension. The credible alternative is to have each test declare what it observes in an annotation and generate the map from those declarations, so the claim sits beside the assertion. It was not chosen because the map must also carry `uncovered` and out-of-scope marks, which no test can declare, and because it would spread one instrument over two test modules. The guard instead is that the attribution is reviewed against the tests' assertions in this change's review, and that API-010 refuses a test name that does not exist.

The cheapest useful test of the assumption is to attribute one class completely first, `robocode.Robot`, and check whether each dimension can be decided from the tests' assertions. If most attributions for that class turn out to be guesses, the first population is reduced to the conformance tests, whose probes state what they check, and everything else stays `uncovered`.

An implementation could meet every criterion and still fail the maintainer by marking many dimensions `—` or out of scope so the map looks complete. The page's applicability rules and the required reasons are what a reviewer checks against that, and the map's value is that it shows what is uncovered, so an honest map is expected to be mostly `uncovered` at first.

The repository has no vision artifact. This change proceeds under the goal of behavioural fidelity to Classic Robocode (`G-001`).

## Identity allocation

`CH-037`, `API-010` and `MAP-001` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
