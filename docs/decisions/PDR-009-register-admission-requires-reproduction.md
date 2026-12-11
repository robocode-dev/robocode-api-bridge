---
id: PDR-009
type: decision
status: inferred
author: agent
accepted-by: []
links: [REG-001, P-001, M-157, CAP-007, PDR-008, PDR-001]
title: Admit a difference to the deviation register only after it reproduces, and give an intermittent one an analysis of its cause
---

# PDR-009 — When a difference enters the deviation register

## Decision

A difference between Classic and the bridge enters the deviation register ([`REG-001`](../parity/deviation-register.md)) only after it reproduces. Every open and deliberate entry says how it reproduces, in one of three forms.

1. **`deterministic`.** Whenever the situation that triggers the difference occurs, the difference occurs. A repeated conformance case that shows it in every run is deterministic, and so is a difference whose mechanism the analyses name as a rule, a code path or a missing feature.
2. **`intermittent (cause: AN-xxx)`.** The same situation shows the difference in some runs and not in others. The entry names the analysis that explains why, and cites it among its analyses. That analysis names a mechanism, such as a race, a timing window or a cold start. Host load alone is not a cause: load can widen a timing window, but the window is the cause.
3. **`not established`.** The entry collects cases whose cause nobody has located, such as score gaps and one-engine robot errors from the parity sweep. Those cases stay in the register so they remain visible, and the form says plainly that reproduction is not shown for each of them. The form is not used for an entry whose mechanism is known.

A conformance case is repeated with the suite's repeat count (`HARN-010`). A score gap is reproduced by the harness's repeated pairs.

## Why

Two intermittent tier-2 failures were traced to real causes on 2026-12-03, and the first had been blamed on host load. An observation seen once cannot be told apart from noise, so a register that admits it can mislead users. A register that drops an intermittent difference as noise hides a race that real robots can hit. Requiring reproduction before admission keeps noise out. Requiring a cause for an intermittent difference keeps races in and stops "load" from closing a diagnosis.

## Alternatives not chosen

Admitting every observed difference would keep the register complete, but it would mix noise with real differences, and the user-facing limits are written from the register. Applying the rule only to new entries would leave existing entries the rule does not describe. A reader could then not tell a reproduced difference from an old observation. Dropping the parity sweep's unlocated cases until each is reproduced would make the register look cleaner than the evidence, which is the failure `PDR-008`'s third rule guards against.

## Consequences

The three catch-all entries carry `not established` until their cases are located or reproduced one by one. HARN-009 enforces the field's presence and form, and that an intermittent entry cites its cause analysis. Whether that analysis names a mechanism rather than load, and whether `not established` is used only for cases without a located cause, is checked in review.
