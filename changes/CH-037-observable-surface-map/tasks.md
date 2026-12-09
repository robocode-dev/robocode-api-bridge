---
id: CH-037-tasks
type: tasks
status: open
links: [CH-037]
title: Tasks for the observable-surface map
---

# Tasks

- [x] Add criterion API-010 to CAP-003 (Test-type: Unit) and describe the map in CAP-003's design.
- [x] Write the map's format and applicability rules in `docs/parity/observable-surface-map.md`, with a `docs/parity/README.md` index.
- [x] Write the API-010 positive and negative Unit tests in the runtime (serves API-010).
- [x] Generate a row for every robot-facing member, with the applicable dimensions set to `uncovered` and the rest `—`.
- [x] Attribute the tests for `robocode.Robot` first and check that the dimensions can be decided from the tests' assertions.
- [x] Attribute the remaining runtime and conformance tests.
- [x] Regenerate the evidence export, run `:runtime:test` and `clue validate`.
