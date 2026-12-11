---
id: CH-040-tasks
type: tasks
status: open
links: [CH-040]
title: Tasks for repeatable verdicts
---

# Tasks

- [x] Read the existing conformance assertion messages for values that vary between runs, and decide whether the classifier masks digits.
- [x] Add criterion HARN-010 to CAP-007 (Test-type: Unit), extend HARN-009 with the reproduction field, and describe both in CAP-007's design.
- [x] Add the `conformance.repeats` property, the repeating extension and the verdict classifier to the conformance module, and scale the tier's timeout (serves HARN-010).
- [x] Write HARN-010's positive and negative Unit tests: the classifier directly, and the extension through the JUnit Platform test kit (serves HARN-010).
- [x] Write PDR-009 and add it to the decision index.
- [x] Add the `Reproduction` field to the register's Format, classify every open and deliberate entry from its analyses, and extend the register check and its tests (serves HARN-009).
- [x] Run one real conformance case with repeats and record the verdict in the change. On 2026-12-11 `InitialStatusConformanceTest` ran with `-Pconformance.repeats=3` against the local Classic installation and the bridge's Tank Royale pair: it passed, and its test report carries `conformance.verdict` = `no difference in 3 runs`. The case took 46 seconds, about three times a single run, as fresh battles on both engines for each run would.
- [x] Show the repeat property in the tier-2 commands, regenerate the evidence export, run `:runtime:test`, `:conformance-test:test` and `clue validate`.
