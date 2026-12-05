---
id: AN-722
type: analysis
status: active
links: [P-002, M-153, M-158, CAP-009, PDR-007, ADR-003]
title: Bridge 1.0.0 is published on Maven Central and GitHub with the verified jar
provenance: inferred
reversal-cost: high
---

# Bridge 1.0.0 publication

## Finding and consumer

Bridge 1.0.0 is published. This record is the evidence for the publication milestone (M-153) of [the distribution plan](../plans/P-002-build-distribution-and-bot-acquisition.md), and it closes the machine-interface milestone (M-158) that had to land before publication. The Tank Royale GUI work for Tank Royale 1.5.1 (M-150) can now fetch the published bridge.

## What was published

The maintainer authorized publication on 2026-12-05 with "udgiv 1.0.0" and confirmed again before the irreversible step. The release skill published from commit `43988c7` on `main`, with every workflow of that commit green: clue, unit tests, and the package workflow on JDK 11 and 25.

- Maven Central: `dev.robocode.tankroyale:robocode-api-bridge:1.0.0` and `dev.robocode.tankroyale:robocode-api-bridge-runtime:1.0.0`, signed, published with `publishToSonatype closeAndReleaseSonatypeStagingRepository`. The `verify-publish` workflow found both.
- GitHub: release `v1.0.0`, tagged at `43988c7`, with `robocode-api-bridge-1.0.0.jar` and its `.sha256` file. The `create-release` workflow downloaded the jar from Maven Central and refused it unless its SHA-256 matched the published one. The maintainer reviewed the draft and published it on 2026-12-05.

## Verification

The jar verified before publication, the jar the build signed and uploaded, the jar downloaded from Maven Central and the jar downloaded from the GitHub release all have SHA-256 `11cbe2b92cf78fc91ff07e9060ff2cbd22b69b46d2179cb0942bc33c687c1091`. The downloaded jar reports version 1.0.0 and source revision `43988c7`. The guide's download references resolved with HTTP 200 after publication: the releases page, the jar and its checksum on the release, both artifacts on Maven Central, the guide itself and the bridge problem form.

M-158's evidence is the machine-interface criteria accepted in CH-034: `PKG-009` and `PKG-010` with integration evidence in both directions and `PKG-011` with unit evidence in both directions, all passing in the release build.

## Preparing the release found two defects

The package workflow had failed on every commit since it was added, because PowerShell, the default shell of GitHub's Windows runner, split a Gradle property argument at its dots. With its Gradle steps run in bash, the workflow reached its tests for the first time and exposed a product defect: the bridge refused a bot directory written with a Windows 8.3 short name, such as `C:\Users\RUNNER~1`, as a redirected destination. A user whose home or temporary folder is written short would have met the same refusal. Both were fixed before publication, with a test that fails without the product fix. A test of the release guard also needed the long name of its Gradle cache directory, because Gradle cannot delete its own lock in a directory written with a short name.

## Limits

The release notes on GitHub were rewritten after the tag's commit as a short introduction for a first release; the `CHANGELOG.md` inside the tagged commit still holds the earlier list of pre-release changes. Only Windows was exercised for installation and battles.
