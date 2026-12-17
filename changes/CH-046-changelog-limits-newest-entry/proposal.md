---
id: CH-046
type: change
status: open
links: [G-001, CAP-007, CRIT-007, REG-001]
title: Check the register's user-facing wording against the changelog's newest entry, so a release can be prepared
---

# The register's wording and a release entry

## Why

`HARN-009` checks that the wording of every open or deliberate entry in the deviation register appears in the changelog's known limitations. It reads them from the changelog's `## [Unreleased]` section. The release process requires the changelog to start with the dated entry of the version being released, `## [X.Y.Z] - YYYY-MM-DD - Short release title`, which `releaseNotes` checks and the release skill's Phase 0 writes. The register and `HARN-009` were added after 1.0.0, so preparing 1.1.0 on 2026-12-17 was the first time both rules applied: with the dated entry in place, tier 1 fails with "the changelog's Unreleased section has no Known limitations", and without it the release cannot be built. The maintainer chose on 2026-12-17 to settle this as a tracked change before the release preparation continues.

The criterion's purpose is unchanged: the limits a user reads in the changelog for the coming release agree with the register. Between releases that is the `Unreleased` entry; while a release is prepared it is that release's dated entry, which takes the `Unreleased` entry's place at the top. So `HARN-009` reads the known limitations of the changelog's newest entry, whichever of the two it is.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode (`G-001`) by keeping the register's checks and the release process compatible; no plan milestone covers it.

## What changes

- **`HARN-009`** names "the changelog's newest entry's known limitations" instead of "the changelog's unreleased known limitations". Its other clauses are unchanged, so it keeps its identity.
- **`DeviationRegister`** reads the known limitations of the changelog's first `## ` entry, whether it is `Unreleased` or a dated release, and nothing from older entries.
- **Tests.** A positive test shows that the limits are read from a dated top entry and from an `Unreleased` top entry; a negative test shows that limits in an older entry are not read and that a top entry without known limitations gives none.
- **Documentation.** CAP-007's design says which changelog entry the check reads.

## Challenge

The assumption most likely to fail is that reading the newest entry never lets a stale limit pass. After a release, the next `Unreleased` entry starts without known limitations until someone writes them, and the check then fails on the first commit after the release, as it should: the open limits still exist and must be stated for the next release. The cheapest test is the negative test above. The alternative was to keep an empty `## [Unreleased]` heading above the dated entry during a release, which the release notes check refuses.

An implementation could meet the criterion and still fail the maintainer if it read every entry's limits, so a limit fixed in this release but listed under 1.0.0 would still count as stated. The negative test covers that.

## Identity allocation

`CH-046` was allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
