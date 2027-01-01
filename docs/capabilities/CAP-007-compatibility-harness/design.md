---
id: DES-007
type: design
status: draft
links: [CAP-007, ARCH-003, C-003, C-004, C-007, AN-003, AN-016, CRIT-007, REG-001, PDR-008]
title: The compatibility harness — design
provenance: inferred
reversal-cost: low
---

# CAP-007 — design

`status: draft`: the orchestration, isolation, and opt-in skipped-turn capture described here exist; the division setups, averaging, fail-fast, and tracing do not.

## Shape

A Python orchestrator drives two single-file Java workers, one per engine, each run uncompiled in source mode. The classic worker drives the Control API against a real Robocode installation; the Tank Royale worker drives the Battle Runner API with an embedded server. Each writes its outcome as JSON to a file the orchestrator reads.

Python for orchestration and Java for the engines is not incidental. Both engines are JVM libraries and must be driven in-process; everything around them — staging, process supervision, checkpointing, reporting — is glue that benefits from being quick to change. The cost of the split is `AN-003`: the orchestration half sits in a language this methodology cannot take evidence from.

## Per robot

Stage for classic: the jar alone in a robots directory, run against a copy of itself, capturing scores, battle errors, and each robot's console output — which is where classic prints robot exceptions.

Stage for Tank Royale: the jar with the bridge, Bot API, and wrapper jars alongside; run the wrapper over it; patch the generated boot script to redirect the bot process's output into log files; duplicate the bot directory so two instances of the same robot cannot interleave into one log.

That duplication is load-bearing rather than tidy. `C-004`'s fail-fast rule needs an exception attributed to a participant, and two instances writing to one log makes attribution impossible.

Compare: scores as the sum of all staged participants' totals, errors as normalized exception class plus the first legacy callback or application frame scraped from consoles and logs. A completion mismatch, an unmatched normalized error, a timeout, or a confirmed score gap is a parity case rather than a pass.

## Durable parity registry

`compat-test/parity-registry.json` is append-only per subject. An observation carries the official setup, source jar digest, selected classic identity, team classification, both engine outcomes, normalized errors, and the classic Robocode version plus bridge, Tank Royale, Bot API, wrapper, and runner fingerprints that produced it. The harness refuses to create LiteRumble evidence when the classic version is unknown or outside LiteRumble's allowed client list. `parity-registry.md` is generated from that JSON and is the review table for every subject.

The harness imports an interrupted checkpoint with `--sync-registry`, runs new first-pass work in bounded `--limit` batches, and selects retests with `--retry-unresolved` or `--retest-cause`. Matched subjects stay recorded and are not selected after an unrelated repair.

Skipped-turn capture is opt-in with `--capture-skipped-turns`. For a completed Tank Royale run, `tank_royale.skipped_turn_telemetry` in each registry observation has `status: captured` and an `events` list containing distinct `{bot_id, round, turn}` records in round/turn order; warm-up turns are included. `disabled`, `unavailable`, and `incomplete` statuses carry `events: null`, so only a completed capture can report an empty list. The bridge buffers each bot's readiness and event markers until `GameEnded`, then writes a completion marker with its distinct-event count; the harness checks both markers against the registry events before reporting capture as complete. These records cover `SkippedTurnEvent` callbacks delivered to bridge bots and do not claim to observe server detections that never reach a bot.

The supported JVM integration test runs the ordinary two-engine compatibility sweep with isolated `COMPAT_DATA_DIR` and `COMPAT_WORK_DIR` paths. It compares the persisted checkpoint and append-only registry records with the same run's bot callback logs, verifies warm-up events, and records a completed empty capture using a probe run with a longer turn deadline. The test belongs to the local conformance tier and skips when its classic and Tank Royale installations are unavailable.

## What changes for the milestone

**Division setups.** One named constant per division carrying the official battlefield, rounds, and participant count, and one constant for the collection root — `C-003` and `C-007`. The single hard-coded setup goes away.

**Repeats and averaging.** A regression verdict runs the required repeats and compares averaged deltas against recorded baselines. `C-004` defines the band.

**Fail-fast.** The classic side already runs first, so its signatures are available before the Tank Royale side starts. Watching the bot log files during the run and aborting on an unmatched signature is the change; the ordering that makes it possible is already there.

**Tracing.** Per-turn position, headings, and energy from both engines in a comparable form. This is the one genuinely new capability rather than a correction, and it is what `M-002` and `M-003` need: those milestones ask for behavioural comparison, and nothing today can produce one.

## Deviation register

`docs/parity/deviation-register.md` (`REG-001`) holds every known difference between Classic and the bridge, one entry per cause, with its status, analyses and lesson. Every other active analysis is listed under the reason it records no difference. `HARN-009`'s Unit tests in the runtime (`DeviationRegister`, `DeviationRegisterTest`) read the register, the analyses' front matter, the parity registry's diagnosis events, the identity ledger, the decisions, the repository's test sources, the guide's "Compatibility limits" section and the "Known limitations" list of the changelog's newest entry (the Unreleased entry between releases, and the dated entry of the version being released while a release is prepared, which takes its place at the top; older entries are not read), and fail when any of them disagree. The guide's and changelog's limits are written from the register's open and deliberate entries, so a new user-facing difference reaches both through the register. `PDR-008` decides when an entry may be called closed, and `PDR-009` when a difference may enter: every open and deliberate entry says whether it reproduces deterministically, intermittently with an analysis of its cause, or, when nobody has located its cause, not established.

## Repeated conformance verdicts

A tier-2 case runs once by default. With `-Pconformance.repeats=<n>` the `RepeatedRuns` JUnit extension on `ConformanceTestBase` runs the whole test method that many times. Before each run the case forgets its cached battle outcomes, and a `@TempDir` parameter is replaced by a fresh subdirectory, so no run measures what an earlier one left. `RepeatVerdict` groups the runs' failure messages by their description, cut where per-run detail begins and with numbers masked, and calls each group deterministic when every run shows it and intermittent when only some do. An error that is not an assertion failure is grouped by its class and message. A skip on the first run skips the case, and a skip on a later run is counted as a difference so the earlier runs' results are kept. The verdict is published as the `conformance.verdict` report entry and, for a failing case, is the failure message. The whole method is repeated rather than each battle so that every case, including those that read outcomes directly or run a recorded measurement, is covered by one mechanism; the engine stays visible because every conformance message names it. The tier's timeout scales with the count. `HARN-010` proves the classifier directly and the extension through the JUnit Platform test kit. When the mode was introduced on 2026-12-11, `InitialStatusConformanceTest` ran three times on both engines and reported no difference in 3 runs, taking about three times as long as one run.

## Differential observer

The other conformance cases check what someone thought to probe for. The observer looks for differences nobody probed for. `ObserverProbe`, a bridge-owned conformance robot, records each turn's events in the order it handles them, with each event's delay between its own time and the turn it is handled in. It also records the start of each round and any broken invariant: time advances by one turn per `execute()` unless turns were skipped, the status agrees with the getters, energy rises only with a bullet hit, the number of opponents falls only with a robot death, and velocity and headings stay in range. Its record is synchronized because the bridge calls the round-end handlers from another thread.

`ObserverComparison` compares one Classic record with one bridge record. Positions diverge within a few turns, because Tank Royale has no seed, so it compares only what should agree whatever the positions are:

- the order of two event types handled in the same turn, for pairs both engines met;
- the delays of an event type both engines handled;
- invariants broken on one engine only, since one broken on both is the probe's defect, with a break at or after a round's last recorded turn reported apart from one earlier in the round;
- the round transitions: start times, the rounds of the battle, the rounds battle-ended arrives in, and the order of a round's terminal events among rounds the probe ended the same way.

An event type that one engine never handled is listed but does not fail the comparison, and it is not registered either. In AN-731's spike that almost always meant the two battles differed, not the engines. The probe also departs from two of AN-731's suggestions: it writes a turn's events when the turn ends rather than each as it is handled, which keeps the order but not a sequence number, and it has no invariant for energy at death; `PHY-010`'s unit tests cover that energy instead. `HARN-011` proves the comparison against fixed records, including an injected swap and an injected one-turn delay.

`ObserverConformanceTest` is the one command: `./gradlew :conformance-test:test --tests '*ObserverConformanceTest' -Pconformance.repeats=3`. It runs the probe against `sample.SpinBot` and `sample.Walls` on both engines and fails on any difference that no open register entry accounts for. The accounted differences are a table in the test. Each row names an open entry, and the test checks that the entry exists and is open. The test report keeps every difference the run saw, with the entry that accounts for it. Classic gets a different seed on each repeat, passed through the harness's `--seed`, so its repeats are different battles rather than one battle replayed, and the case fails if a seed's Classic battle records exactly what an earlier seed's did. Each row of the table is only as wide as its entry's analysis: round-ended and battle-ended against any event of the final turn, since they run on another thread and can fall anywhere among it; a win or death against the status; a skipped-turn event against the status; a status or getter invariant only when it breaks at the round's end; and a round start only when the bridge begins one turn late. A break earlier in the round is a new difference. `HARN-012` states that every difference is accounted for.

CH-041 fixed two of the causes AN-731's spike found, the swapped hit-by-bullet and hit-robot priorities (`EVT-016`) and custom conditions tested more than once per turn against a lagging clock (`EVT-017`), and a further finding of its targeted run, negative energy at death (`PHY-009`). The other causes are registered as two entries: a win or death arrives before the final turn's status, and the round-end handlers run on the Bot API's network thread, which also lets the robot run on after its round ends. That entry is marked deterministic because the handlers run on that thread every time; where they fall among the final turn's events, and whether an invariant breaks after the round ends, varies from run to run. The observer found another cause in the full conformance run, the first time the bridge skipped a turn in its case: skipped-turn events arrive after the turn's status and dated by the skipped turn (AN-732). It is registered too. In the second full run a round against `sample.SpinBot` started at time 1 on the bridge. It recurred twice on 2026-12-13, and AN-734 traced it to the robot's round thread starting after Tank Royale's second turn, which Classic's round-start allowance prevents. The register entry `round-thread-starts-after-second-turn` accounts for it, and its row covers only a bridge round that begins one turn late against Classic's start at 0. The same run failed the stalled-receiver team-message case once; that case uses none of the APIs CH-041 changed and passed in the first full run. On 2026-12-11, after the fixes, the case ran three times against both sample robots with Tank Royale's 1.6.0 runner and Bot API 1.5.0. Every difference it reported was accounted for by those two register entries, and the verdict was no difference in 3 runs for both cases. The entry for the round-end handlers has since been closed by CH-058. What was left of it is registered as `round-end-after-the-last-turns-events`, `robot-runs-on-after-its-round` and `round-end-handler-beside-long-work`.

## Fixed start positions

A rule test can fail because a robot started close to a wall or the other robot. With `--start-positions "x,y,heading;x,y,heading"` the harness starts each robot of a conformance battle in the same place in every round on both engines. The heading is Classic's, and the harness converts it to Tank Royale's direction. `assertOnBothEnginesPlaced` is the same option for a test.

Classic takes the positions through its Control API. On Tank Royale the harness writes them into the staged bots' JSON files and calls the runner's `enableInitialPositions()`. A runner older than 1.8.0 does not have it, and the battle then fails with a message that says so. Score battles always start at random, because one start position can favor a robot.

## Known false positives

The bytecode transform that rewrites `while(true)` loops fails on modern JVMs for virtually every robot. Its message is kept in the log and excluded from the error count.

This is the kind of exclusion that needs justifying rather than accumulating. Each one narrows what the instrument can see, and a growing list of ignored signatures is how an instrument stops reporting the thing it was built for. `HARN-003` covers the classification including exclusions, so a new one has to be stated rather than added quietly.

## Why the registry is tracked

The generated compatibility report remains a local checkpoint view. The parity registry is the reviewable evidence carrier for `SCORE-001`; it survives an interrupted sweep, names the artifacts that produced each result, and shows whether a later repair resolved the same case.
