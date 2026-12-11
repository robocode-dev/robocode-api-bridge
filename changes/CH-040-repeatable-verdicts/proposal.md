---
id: CH-040
type: change
status: open
links: [P-001, M-157, CAP-007, REG-001, PDR-008, PDR-001, G-001]
title: Run a conformance case a stated number of times, call each difference deterministic or intermittent, and admit only reproduced differences to the register
---

# Repeatable verdicts

## Why

The parity campaign ([P-001](../../docs/plans/P-001-bridge-parity-campaign.md)) asks for verdicts that separate races from noise (`M-157`). A tier-2 conformance case runs once per engine today, so a failure seen once cannot be told apart from a failure seen every time. On 2026-12-03 two intermittent tier-2 failures were traced to real causes. The first was initially blamed on host load. The deviation register (`REG-001`) has no field that says whether an entry's difference reproduces, so an unreproduced observation and a reproduced one look the same there.

## What changes

- **A repeat count for the conformance suite.** A new Gradle property, `conformance.repeats`, defaults to one and keeps today's behaviour. With a count above one, every conformance case runs that many times. Each run starts fresh battles on both engines and does not reuse an earlier run's outcome. The tier's timeout scales with the count.
- **A verdict for each difference.** After the runs, each distinct failure message is one difference. It is reported as `deterministic` when every run shows it and as `intermittent` when only some runs do, with the number of runs that showed it. A case that passes every run passes. A case that fails reports every difference with its classification in the failure message. Every repeated case also publishes its verdict as a JUnit report entry, so the test report holds it next to the case. A case that skips because the environment is absent skips without being counted.
- **New criterion HARN-010** in [CAP-007](../../docs/capabilities/CAP-007-compatibility-harness/README.md), proven by Unit tests in the conformance module that need no engine. A pure classifier is checked on its own. The repeating extension is checked through the JUnit Platform test kit, against fixture cases that pass every time, fail every time and fail on alternate runs.
- **Register admission.** The register gains a `Reproduction` field, required on every open and deliberate entry. It takes one of three values:
  - `deterministic`: every repetition shows the difference, or its mechanism involves no chance;
  - `intermittent (cause: AN-xxx)`: only some repetitions show it, and the named analysis, which the entry also cites, explains why;
  - `not established`: allowed only for an entry that collects cases with no located cause, so that those cases stay visible rather than being dropped.

  HARN-009 gains a line requiring the field and its form, and the register's Format section describes it. Every existing open and deliberate entry is classified from its analyses.
- **PDR-009** records the admission rules. A difference enters the register only after it reproduces. An intermittent one names an analysis of its cause, and a load explanation alone is not a cause. `not established` is reserved for the cases without a located cause. These are judgment rules of the same kind as `PDR-008`'s, and the change records them as a decision rather than leaving them to the register's prose.
- The tier-2 commands in `AGENTS.md`'s build section show the repeat property. `M-157` is marked done in P-001 at the digest.

## Challenge

The assumption most likely to fail is that a failure message identifies a difference. A message that embeds a changing number, such as a turn or a score, would make one difference look like several intermittent ones. The cheapest test is to read the assertion messages of the existing conformance cases for values that vary between runs. If several do, the classifier groups by the message's description and reports it with an example of the raw message, and the Unit tests check that grouping. The test was run: most messages carry a battle summary in parentheses, a matched console line after a colon, or JUnit's "expected but was", and some embed a count. The classifier therefore cuts a message where that detail begins and masks the numbers in what remains.

The credible alternative is to repeat at the battle level inside `assertOnBothEngines`. That would classify each engine's result separately, but it misses the cases that call `outcomeFor` directly and the measurement cases. Repeating the whole test method covers every case through one mechanism. It was chosen for that reason. Engine attribution stays in the failure message, because each conformance message already names the engine.

A second alternative is to grandfather the existing entries and apply the admission rule only to new ones. It was not chosen because the register would then hold entries the rule does not describe. A reader could not tell a reproduced difference from an old observation.

An implementation could meet every criterion and still fail the maintainer in two ways. It could mark doubtful entries `deterministic` to avoid writing cause analyses, or it could use `not established` for entries whose cause is in fact located. The guard is that review samples the classified entries against their analyses.

This change does not rerun the full tier-2 suite with repeats; the repeat mode is proven by Unit tests and exercised once on one real case. Rerunning every case is a measurement for later work. The parity registry's own statuses are not changed.

The repository has no vision artifact. This change proceeds under the goal of behavioural fidelity to Classic Robocode (`G-001`).

## Identity allocation

`CH-040`, `HARN-010` and `PDR-009` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
