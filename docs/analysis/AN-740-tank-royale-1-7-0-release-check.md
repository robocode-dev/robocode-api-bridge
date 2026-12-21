---
id: AN-740
type: analysis
status: active
links: [C-002, CAP-007, AN-724, AN-739]
carried-by: [REG-001]
title: Tank Royale 1.7.0 passes the bridge's release check, with one differential observer difference that did not recur
provenance: inferred
reversal-cost: low
---

# Tank Royale 1.7.0 release check

## Finding and consumer

Tank Royale 1.7.0 was published on 2026-12-21. The bridge promises to work with every 1.x release from 1.4.0 on, so its conformance tier runs against each new release's runner with the bridge's embedded Bot API, and the result is recorded here. With the 1.7.0 runner every conformance test passed on its first run except the differential observer, which once reported a battle-ended difference for one sample robot that did not recur. Nothing found breaks the promise. The consumer is the maintainer, who learns whether 1.7.0 needs a report or a fix, and the deviation register, which lists this analysis as a release record.

## Conditions

All runs took place on 2026-12-22 on the maintainer's idle Windows 11 machine, with the bridge at `a999191` and its embedded Tank Royale Bot API 1.5.0. The runner was Maven Central's `robocode-tankroyale-runner-1.7.0.jar`, whose SHA-1 matched the checksum published beside it and whose SHA-256 was `f29ec674f06eee8c4a38d90cb156460cb857ae4d2052f5bfcf82141ff8af6791`. It was selected with `COMPAT_RUNNER_JAR`, and the battle processes' command lines showed that jar in use.

## Observations

**The full conformance tier.** One run of `./gradlew :conformance-test:test` with the 1.7.0 runner. Every two-engine test passed except `ObserverConformanceTest`'s check that every difference the observer reports on the sample robots is a register entry. It reported `sample.SpinBot: TRANSITION battle ended: Classic [[]], bridge [[round 4]]`: the bridge observed a battle-ended transition in the last round and Classic observed none. The tests reported as skipped are the deliberately skipped fixtures of `RepeatedRunsTest`.

**The observer repeated.** `ObserverConformanceTest` with three repeats passed in all three with the 1.7.0 runner, and in all three with the default 1.4.0 runner.

## What was not established

The observer difference occurred once in four 1.7.0 runs and not in three 1.4.0 runs, so neither its cause nor whether it depends on the release is known. Under the register's admission rule (PDR-009) it is not registered: it neither recurred nor has a named cause. The register's `round-end-handlers-on-network-thread` entry describes a related difference in when the round-end and battle-end handlers run, but no trace connects the two. The stalled-receiver probe ran once without load, so this check says nothing about the unexplained loss of a first team message under load in AN-739. 1.7.0's longer first turn affects only the first turn of a round and was not examined separately.

## Not done

No bridge or probe change was made, and the bridge's embedded Bot API stays at 1.5.0. If the observer difference recurs, a repeated observer run with the 1.7.0 runner classifies it as deterministic or intermittent.
