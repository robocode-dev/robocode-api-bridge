---
id: CH-028-tasks
type: change-tasks
status: open
links: [CH-028, M-151]
title: Restructure the build for the 1.0.0 artifacts
---

# Tasks

- [x] Revise the package criteria (CAP-009) for the executable jar and add the Classic signature-coverage criterion (CAP-003) before implementing them.
- [x] Rename the modules to `runtime/` and `cli/` and introduce the root `VERSION`, root conventions, `buildSrc` and Java 17 / JUnit 6 tests, following Tank Royale's root build.
- [x] Add Maven publishing, signing and Central Portal staging configuration with a POM naming Apache-2.0 and EPL-1.0. Show that `publishToMavenLocal` produces both publications with sources and Javadoc.
- [x] Move the command-line code into `dev.robocode.tankroyale.bridge.cli` and merge the old wrapper entry point and the preview command into one command. Embed the runtime and Bot API jars, add the in-Java JDK check, the `--version` smoke test and an explicit option for a locally built Bot API. Remove the ZIP build and launch scripts.
- [x] Put the license notices into the jars, and restore missing Classic copyright notices in the reproduced `robocode.*` sources.
- [x] Add the Classic signature check and the missing `robocodeGL` and `Bullet.toString()` members (serves the new API criterion).
- [x] Move the compatibility harness and the conformance tests to the new command, and revise the managed-bot-root decision (IDR-010) for the harness mode.
- [x] Update the guide, READMEs, architecture overview, CI workflows (package tests on JDK 11 and 25) and contributor notes for the jar.
- [x] Run tier 1 and tier 2 evidence and a headless walkthrough of the jar from a path containing spaces.
