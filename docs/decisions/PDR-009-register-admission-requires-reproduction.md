---
id: PDR-009
type: decision
status: verified
author: agent
accepted-by: [Flemming N. Larsen]
links: [REG-001, P-001, M-157, CAP-007, PDR-008, PDR-001]
title: Admit a difference to the deviation register only after it reproduces, and give an intermittent one an analysis of its cause
---

# PDR-009 — When a difference enters the deviation register

## Decision

A difference between Classic and the bridge enters the deviation register ([`REG-001`](../parity/deviation-register.md)) only after it reproduces. Every open and deliberate entry says how it reproduces, in one of three forms.

1. **`deterministic`.** Whenever the situation that triggers the difference occurs, the difference occurs. A repeated conformance case that shows it in every run is deterministic, and so is a difference whose mechanism the analyses name as a rule, a code path or a missing feature that applies every time the situation arises.
2. **`intermittent (cause: AN-xxx)`.** The same situation shows the difference in some runs and not in others. The entry names the analysis that explains why, and cites it among its analyses. That analysis names a mechanism, such as a race, a timing window or a cold start. A located code path that is reached only when a timing window is hit is intermittent, not deterministic. Host load alone is not a cause: load can widen a timing window, but the window is the cause.
3. **`not established`.** Nobody has located the cause of the difference, so neither form above can be stated truthfully. This covers the entries that collect cases from the parity sweep, such as score gaps and one-engine robot errors, and a single difference that recurred but was not traced, such as a Tank Royale result seen in several battles whose server code has not been read. Those differences stay in the register so they remain visible. For a single difference the form waives the pattern and the cause, never the reproduction itself: one that was seen only once does not enter. For an entry that collects sweep cases, the form says plainly that each case's reproduction is not shown. The form is not used for an entry whose mechanism is known.

A conformance case is repeated with the suite's repeat count (`HARN-010`). A score gap is reproduced by the harness's repeated pairs.

## Why

Two intermittent tier-2 failures were traced to real causes on 2026-12-03, and the first had been blamed on host load. An observation seen once cannot be told apart from noise, so a register that admits it can mislead users. A register that drops an intermittent difference as noise hides a race that real robots can hit. Requiring reproduction before admission keeps noise out. Requiring a cause for an intermittent difference keeps races in and stops "load" from closing a diagnosis.

## Alternatives not chosen

Admitting every observed difference would keep the register complete, but it would mix noise with real differences, and the user-facing limits are written from the register. Applying the rule only to new entries would leave existing entries the rule does not describe. A reader could then not tell a reproduced difference from an old observation. Dropping the parity sweep's unlocated cases until each is reproduced would make the register look cleaner than the evidence, which is the failure `PDR-008`'s third rule guards against.

## Consequences

An entry carries `not established` until its cause is located, and then changes to one of the other two forms. HARN-009 enforces the field's presence and form, and that an intermittent entry cites its cause analysis. Whether that analysis names a mechanism rather than load, and whether `not established` is used only for differences without a located cause, is checked in review.

## Approval

Flemming N. Larsen explicitly approved this decision in the 2026-12-11 collaboration, after accepting the change that recorded it.
