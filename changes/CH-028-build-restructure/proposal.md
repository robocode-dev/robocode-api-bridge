---
id: CH-028
type: change
status: open
links: [P-002, M-151, ADR-003, PDR-007, CAP-009, CAP-003, IDR-010, ARCH-002, PDR-002, C-002]
title: Restructure the build into a published runtime and an executable command-line jar
---

# Restructure the build into a published runtime and an executable command-line jar

This change carries out the build restructuring milestone (M-151) of the distribution plan. The distribution decision (ADR-003) set the target: two Maven Central artifacts under `dev.robocode.tankroyale`, built with Tank Royale's conventions. One is the runtime library that generated bots load. The other is an executable `robocode-api-bridge-1.0.0.jar` that wraps robot jars and carries the runtime and the Tank Royale Bot API it installs. Nothing is published in this change. Publication is the last milestone and needs the maintainer's explicit authorization.

## What changes

The build gets Tank Royale's shape:
- a root `VERSION` of 1.0.0;
- `runtime/` (today `robocode-api/`) and `cli/` (today `robots-wrapper/`) modules with their artifact names set as archive names;
- one root build that sets Java 11 compilation, sources and Javadoc jars, POM metadata with Apache-2.0 and EPL-1.0, signing and Central Portal staging;
- `buildSrc` helpers;
- tests on Java 17 with JUnit 6.

The command-line code moves out of the default package into `dev.robocode.tankroyale.bridge.cli`. It becomes one command, which replaces both the old wrapper entry point and the preview command. The ZIP build, its launch scripts and the separate bundled guide are removed. The EPL-1.0 notice for the Classic-derived code moves into the runtime jar, and the Classic copyright notices in the reproduced `robocode.*` sources are restored where they are missing.

The compatibility harness and the two-engine conformance tests stop calling the old entry point and use the released command. For development conformance the harness must still be able to install a locally built Tank Royale Bot API (PDR-002). The command therefore gets an explicit, documented option for that instead of the harness rewriting the bot root behind its back. The managed-bot-root decision (IDR-010) is revised accordingly.

The reproduced `robocode.*` API stays signature-compatible with Classic (ARCH-002). A new unit-level check compares the robot-facing signatures of the runtime with Classic's published `robocode.api` reference, so the check reports a future Classic API addition and any existing gap. The two gaps found while planning are added: the `getStringX()`/`getStringY()` methods of the `robocode.robocodeGL` shapes, and `Bullet.toString()`.

The installable-package criteria (CAP-009) are revised from "a complete archive" to the executable jar. The guide, READMEs, architecture overview and CI workflows describe the jar.

## Challenge

The assumption most likely to fail is that the executable jar keeps everything the ZIP guaranteed:
- the bundled pinned libraries;
- the EPL-1.0 notice;
- an actionable error for a missing or JRE-only Java, which the launch scripts checked before starting;
- identifiable source provenance;
- the ability to run under JDK 11.

The credible alternative is to keep the ZIP with a better name. The cheapest test is the existing package test suite rewritten against the jar, run on JDK 11 and JDK 25 as the current CI already does. A JRE cannot be detected before the JVM starts, so the jar checks for `jdk.compiler` itself and explains the problem. If any guarantee cannot be met, this change stops and the plan's packaged-distribution fallback applies.

A second risk is the harness. If the released command cannot reproduce the harness's caller-owned staging and local-Bot-API needs, tier 2 and tier 3 evidence would silently test something other than what ships. Tier 2 conformance therefore runs against the new command before this change is complete.

The change could meet every criterion and still fail users if the restructure quietly changed a `robocode.*` signature or the generated bot layout that existing bot roots depend on. The signature check against Classic and the existing reimport and learned-data tests guard both.

The repository has no vision artifact. This change proceeds under the goal of making legacy robots easy to obtain, wrap and run on Tank Royale (G-003).
