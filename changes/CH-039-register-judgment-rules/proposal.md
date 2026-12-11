---
id: CH-039
type: change
status: open
links: [P-001, M-155, REG-001, CAP-007, PDR-003, G-001]
title: Record how the deviation register judges whether a difference is closed or still open
---

# The deviation register's judgment rules

## Why

`CH-038` built the deviation register (`REG-001`). While building it, three rules were chosen that decide how every future entry is judged, and they stand only in the register's format section and in commit messages:

- a fix without a test that proves it does not close an entry;
- a fix released in Tank Royale does not close an entry while an older Tank Royale release the bridge supports still has the difference;
- a robot's own error that occurs on only one engine, for a reason nobody has located, is an open difference rather than a robot fault.

These rules shape every later entry and every user-facing limit written from the register, so they are future-shaping choices about how the project works and belong in a decision record.

## What changes

- **New decision `PDR-008`** states the three rules, why each was chosen, and the alternatives that were not. It starts `status: inferred` and `author: agent`; only the maintainer's explicit approval promotes it.
- The register's format section in `docs/parity/deviation-register.md` links to `PDR-008` as the source of the rules instead of stating them as its own, and the "Lesson" and status wording stays as it is.
- The deviation-register paragraph in CAP-007's design links to `PDR-008`.

No entry, analysis, test or user-facing text changes meaning. HARN-009 already enforces the first rule.

## Challenge

The assumption most likely to fail is that these are three rules of one decision rather than three decisions. They share one question, when the register may call a difference resolved, and each answers it for a different source of evidence: a commit, an upstream release, a robot's own code. Splitting them would give three records that each only make sense beside the others.

The credible alternative is to leave the rules in the register's format section, which is accepted and enforced in part by HARN-009. It was not chosen because the format section describes the page, and a reader looking for why the project counts a fixed bug as open would look among the decisions, not in a page's format notes.

An implementation could meet this proposal and still fail the maintainer by writing the record as a history of `CH-038`. The guard is the decision-record rule that a record is timeless and compact; the history stays in `AN-718`, `AN-722` and the commit messages.

The repository has no vision artifact. This change proceeds under the goal of behavioural fidelity to Classic Robocode (`G-001`).

## Identity allocation

`CH-039` and `PDR-008` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
