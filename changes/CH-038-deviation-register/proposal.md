---
id: CH-038
type: change
status: open
links: [P-001, M-155, CAP-007, PDR-003, PDR-006, IDR-007, G-001]
title: Keep every known difference between Classic and the bridge in one register, and write the user-facing limits from it
---

# The deviation register

## Why

The parity campaign ([P-001](../../docs/plans/P-001-bridge-parity-campaign.md)) asks for one place that holds every known gap between Classic Robocode and the bridge, with its status and the lesson it taught (`M-155`). Today the gaps are spread over more than seven hundred analyses, the parity registry's diagnosis events and two short lists of limitations in the guide and the changelog. Nothing shows which gaps are still open, which were closed and by what, and which are deliberate. Nothing keeps the user-facing limits in step with what the project knows, either.

## What changes

- **The register.** A new page, `docs/parity/deviation-register.md` (`REG-001`), beside the observable-surface map. It has one entry per cause, not per robot. An entry links every analysis that describes the cause and every registry diagnosis cause it covers. Each entry has a stable key, which is the registry's cause name where one exists, and these fields:
  - its status: `open`, `closed` or `deliberate`;
  - the analyses that describe it;
  - the registry causes it covers, if any;
  - for a closed entry, the change that closed it and the test that proves the fix. The change is a `CH` identity, or the commit when the fix was made directly;
  - for a deliberate entry, its decision, such as hidden opponent identities (`PDR-006`) or raw file sandboxing (`IDR-007`);
  - for an open or deliberate entry, the wording users see in the guide and the changelog, or why the entry is not user-facing;
  - a one-sentence lesson.
- **Analyses that record no difference.** A section of the register lists every other active analysis under the reason it records no difference between the engines. Typical reasons: the error is the robot's own and appears on both engines, the error comes from the pinned melee opponent pool, an earlier result was not reproduced on current artifacts, the score gap is within noise, or the analysis is a process or release record. Every active analysis therefore appears in the register exactly once as cited or classified, so a new analysis that nobody has reconciled is visible.
- **Registry reconciliation.** Every cause in the parity registry's diagnosis events whose owner is not the robot, the harness or the collection is the key of an entry, whether the case is resolved or not. Examples are bridge, wrapper, Tank Royale, Classic and unknown causes. The unresolved cases that have no diagnosis at all, mostly confirmed score gaps, are covered by one open entry for gaps without a located cause.
- **User-facing limits.** The guide's "Compatibility limits" section and a "Known limitations" list in the changelog's Unreleased section are rewritten from the register's open and deliberate user-facing entries. Public wording carries no internal identities. The 1.0.0 section of the changelog is history and is not changed.
- **New criterion HARN-009** in [CAP-007](../../docs/capabilities/CAP-007-compatibility-harness/README.md), proven by Unit tests in the runtime, which already holds API-010's map check. The tests check that:
  - every entry is well formed for its status;
  - every analysis, change identity, decision and test the register names exists, where a commit named for a direct fix is checked for form only because continuous integration clones without history;
  - every active analysis is cited or classified;
  - every registry cause outside the robot, harness and collection owners is an entry;
  - every open or deliberate user-facing entry's wording appears in both the guide's limits and the changelog's known limitations.

  A missing analysis or cause is reported with the key or ID to add.
- `M-155` is marked done in P-001 at the digest.

## Challenge

The assumption most likely to fail is that an analysis's conclusion can be classified honestly as "no difference". An analysis that blames the robot can still describe a path the bridge triggers differently, and a title can claim more than the body shows. The credible alternative is one entry per registry subject, which needs no classification. It was not chosen because it would bury the few lessons under hundreds of near-identical robot cases, and the plan asks for one entry per difference with its lesson. The second alternative is to build the register from the registry's owner field alone. It was not chosen because the engine-level analyses and the guide's limits have no registry case.

The cheapest useful test is to classify the first hundred analyses from their titles and then from their conclusions, and compare. If more than a few disagree, every analysis is classified from its conclusion instead of its title.

An implementation could meet every criterion and still fail the maintainer in two ways. It could classify doubtful analyses as "no difference" to keep the open list short, or it could fold distinct causes into the catch-all entry for gaps without a located cause. The guard is that the review samples the classified analyses against their conclusions. A reviewer also checks that every entry with a known mechanism stands on its own.

The parity registry's own statuses are not changed by this change. Some bridge-owned cases remain marked unresolved after their fix. The register records the fix, and refreshing those cases belongs to the harness's next retest.

The repository has no vision artifact. This change proceeds under the goal of behavioural fidelity to Classic Robocode (`G-001`).

## Identity allocation

`CH-038`, `HARN-009` and `REG-001` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`. The register's entries are keyed by cause name and need no allocated identity.
