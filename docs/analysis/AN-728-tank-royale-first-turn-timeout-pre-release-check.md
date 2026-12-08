---
id: AN-728
type: analysis
status: active
links: [P-002, M-150, P-001, M-155, AN-724, AN-727]
title: The bridge passes its two-engine conformance suite against Tank Royale's unreleased first-turn timeout
provenance: inferred
reversal-cost: low
---

# Pre-release check against Tank Royale's first-turn timeout

## Finding and consumer

Tank Royale's `main` now gives turn 1 of every round its own deadline, 300 ms by default, and raises the server's behavior version to 3 (`clue:robocode-dev/tank-royale/ADR-060`). That came out of this repository's measurement in [AN-727](AN-727-first-turn-warm-up-with-heavy-rumble-robots.md). The change is not yet released, and it alters turn timing, so this check runs the bridge's two-engine conformance suite against it now rather than waiting for the release. The consumers are the same as for the standing release check in [AN-724](AN-724-tank-royale-1-6-0-standing-check.md): the bridge's promise to work with every later 1.x release, the GUI milestone M-150 of [the distribution plan](../plans/P-002-build-distribution-and-bot-acquisition.md), and the deviation register of the parity plan (P-001, M-155).

The suite passed apart from one test that failed once on the Classic side and then passed three times in a row. Nothing in the first-turn timeout breaks the bridge.

## Conditions

The run took place on 2026-12-08 on the maintainer's Windows 11 machine with OpenJDK 25.0.1, with the bridge at `a42f0fa`. Following `PDR-002`, the Tank Royale Bot API and runner were built from Tank Royale `main` at `d272cdc4a`, under the distinct version `1.6.1-main-d272cdc-local` so they could not be mistaken for a release, and the bridge was rebuilt against that Bot API with `-PtankRoyaleBotApiVersion=1.6.1-main-d272cdc-local`. The harness used that runner (SHA-256 `67833b326a538dc35eabb33145c5681ebaedd89f0ece71faa1d9b99654f963f7`) and Bot API through `COMPAT_RUNNER_JAR` and `COMPAT_BOT_API_JAR`.

Before the run, the two Tank Royale builds were checked to differ: the server inside the local runner has `GameSetup.turnTimeoutFor`, which applies the first-turn timeout, and the server inside the released 1.6.0 runner does not.

## Observations

The full tier-2 suite ran once with this pair. Every test passed except `testEVT009_IntegrationNegative_HandlerFailureKeepsClassicExceptionType` in `ThrowingConformanceTest`. That failure came from the Classic Robocode side of the comparison: Classic reported `Unable to stop thread` for the `Throwing` test robot along with its expected `NullPointerException`, so the error types it reported no longer matched. `ThrowingConformanceTest` then ran three more times on its own with the same pair and passed every time.

This repository has seen `ThrowingConformanceTest` fail intermittently before. It is not specific to this Tank Royale build, as the failing engine was Classic.

## Limits

Only one full run was made, on one machine. The first-turn timeout helps heavy robots, and the suite's probe robots are light, so this check shows that the change breaks nothing, not that heavy robots now keep their first turn; Tank Royale's own analyses `clue:robocode-dev/tank-royale/AN-027` and `clue:robocode-dev/tank-royale/AN-028` measured that. The check must be repeated against the published release, as AN-724 was for 1.6.0, since a release build can differ from this local one.
