---
id: CH-034
type: change
status: open
links: [P-002, M-150, M-153, M-158, CAP-009, ADR-003, PDR-007, C-002]
title: Give programs a versioned machine interface to the bridge before 1.0.0
---

# A machine interface for programs, before 1.0.0

## Why

The maintainer decided on 2026-12-05 to publish bridge 1.0.0 before Tank Royale 1.5.1, so that Tank Royale 1.5.1 can fetch, install and use the bridge from its GUI. That GUI work is the Tank Royale half of [the GUI milestone](../../docs/plans/P-002-build-distribution-and-bot-acquisition.md) (M-150). It needs a program to drive the bridge's command and act on its result without parsing text written for people, which M-150 already demands. If 1.0.0 ships without that, the GUI either parses prose or waits for a 1.0.1, and the maintainer wants to avoid extra releases. The maintainer also wants 1.0.0 to keep working with later Tank Royale 1.x releases such as 1.5.2 and 1.6.0.

## What changes

- **A versioned machine interface.** With `--json`, the command writes exactly one JSON document to standard output and its human-readable progress to standard error. The document carries a `format` number, 1 for this release. Within format 1, fields may be added but are never removed or given another meaning. `--version --json` reports the bridge version and revision, the embedded Bot API version, the minimum Tank Royale version and its compatible major version, and the minimum Java version, so a program can decide whether the bridge fits the Tank Royale it runs. An import with `--json` reports the outcome, the bot root to add, the robot sources and, for each unique jar, its path, SHA-256, whether it was imported, reused or failed, the bot directories it produced and any error. A failure before the import reports a stable error code, such as a missing JDK, invalid arguments or a source that must be supplied, with its message. Exit codes are unchanged. With `--json` the command never prompts: discovery that would ask the person reports that a source is required.
- **Criteria.** The command's capability gains PKG-009 for the version and compatibility document and PKG-010 for the import and error documents, each with integration tests in both directions.
- **The plan.** M-150 is split. The bridge's part, the machine interface, becomes M-158 and gates the 1.0.0 publication (M-153). The GUI part stays M-150 and is delivered in Tank Royale 1.5.1, after 1.0.0 is published.
- **A standing check for new Tank Royale releases.** The repository's agent instructions gain a rule like the one for Classic's API: when Tank Royale publishes a new 1.x release, run the two-engine conformance suite with its runner, so a break of the bridge's 1.x promise is found when it happens rather than reported by users.
- **Documentation.** The guide describes `--json` for programs, and the changelog records it.

## Challenge

The assumption most likely to fail is that the GUI's needs can be met by a document designed before the GUI exists. If the Tank Royale GUI needs a field format 1 lacks, a later bridge can add it without breaking format 1, so the risk is an extra minor release, not a broken one. The credible alternative is to ship 1.0.0 now and add the interface in 1.1.0 together with the GUI, which costs the extra bridge release the maintainer wants to avoid. The cheapest useful test is to write the GUI's import flow against the documents as a reader would: version check, import, report. If that flow needs to parse human text anywhere, the format is incomplete.

An implementation could meet these criteria and still fail the GUI by printing anything else to standard output with `--json`, or by changing an exit code. The tests assert that standard output is exactly one JSON document and that exit codes match the human mode.

The promise to work with later Tank Royale 1.x releases rests on Tank Royale's own constraint that released Bot APIs keep working (its C-004) and on the new standing check; it is not proven for releases that do not yet exist.

The repository has no vision artifact. This change proceeds under the goal of making legacy robots easy to obtain, wrap and run on Tank Royale (G-003).
