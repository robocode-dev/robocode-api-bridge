---
id: CH-041-tasks
type: tasks
status: open
links: [CH-041]
title: Tasks for the differential observer
---

# Tasks

- [x] Add criteria HARN-011 and HARN-012 to CAP-007, EVT-016 and EVT-017 to CAP-001, and PHY-009 to CAP-002.
- [x] Give hit-by-bullet and hit-robot events Classic's default priorities, with positive and negative Unit tests (serves EVT-016).
- [x] Test each custom condition once per turn after the turn's status, with `getTime()` at that turn, with positive and negative Unit tests (serves EVT-017).
- [x] Never report energy below zero on the getter or the status, keeping the -1 after a round ends, with positive and negative Unit tests (serves PHY-009).
- [x] Add `ObserverProbe` to the conformance robots, with a thread-safe record and the spike's invariant corrections.
- [x] Add the comparison to the conformance module, with positive and negative Unit tests against fixed records, including the injected swap and delay (serves HARN-011).
- [x] Pass a seed to Classic through the harness, and add the observer conformance case against `sample.SpinBot` and `sample.Walls` with its accounted-difference table checked against the register (serves HARN-012).
- [x] Add the two open register entries and three closed entries, and run the register check.
- [x] Run the observer case with three repeats after the fixes and record the verdict in CAP-007's design.
- [x] Describe the observer in CAP-007's design, record AN-731's carriers, regenerate the evidence export, run `:runtime:test`, `:conformance-test:test` and `clue validate`.
