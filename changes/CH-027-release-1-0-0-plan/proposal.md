---
id: CH-027
type: change
status: open
links: [P-002, M-151, M-152, M-153, G-003, PDR-005, ADR-003, PDR-007]
title: Plan the bridge's 1.0.0 release as an executable jar on Maven Central
---

# Plan the 1.0.0 release as an executable jar on Maven Central

The installation walkthrough showed that the bridge works for people who already have robot jars. The package that walkthrough used is still a developer artifact, though. It is a ZIP whose name includes a commit hash, holding launch scripts, a wrapper jar with an outdated version number, the adapter jar and the Tank Royale Bot API jar. The maintainer directed that the bridge be built and released properly, following the conventions Tank Royale itself uses. That means one versioned executable jar, published to Maven Central and attached to a GitHub release, with 1.0.0 as the first public version.

This change records that direction in the plan and in two decisions. It changes no code. The restructuring and the release are later changes, each reviewed separately.

## What changes

The distribution plan gets three milestones after the completed installation walkthrough:

- Restructure the build into a published runtime library and an executable command-line jar, following Tank Royale's build conventions.
- Prepare the 1.0.0 release: changelog, release procedure and a repeated Windows walkthrough with the jar.
- Publish 1.0.0 to Maven Central and as a GitHub release. This happens only after the maintainer explicitly authorizes it.

The later bot-acquisition and Tank Royale GUI milestones follow the release.

An architecture decision chooses the distribution. The bridge ships as two Maven Central artifacts under `dev.robocode.tankroyale`. One is the runtime library that generated bots load. The other is an executable `robocode-api-bridge-<version>.jar` that carries the runtime and the Bot API it installs into generated bot roots. The ZIP package and its launch scripts are removed.

A project decision sets what 1.0.0 promises. It promises a stable command line and stable artifact coordinates, alongside the frozen Classic `robocode.*` API. It does not promise that every legacy robot behaves as in Classic. Known robot limitations are documented and fixed in later versions.

## Challenge

The assumption most likely to fail is that one executable jar can replace the ZIP without losing what the ZIP guaranteed: bundled runtime libraries, license notices for the Classic code under EPL-1.0, a clear JDK error, and reproducible provenance. The credible alternative is to keep the ZIP and only rename it. The cheapest useful test is the restructuring milestone itself. It must show that the jar runs the same documented walkthrough, carries both licenses in the jar and the published metadata, and reports a missing JDK as clearly as the launch scripts do. If it cannot, the release milestone returns to a packaged distribution.

A 1.0.0 label could also mislead users into expecting full Classic fidelity. The decision and the guide must state what 1.0.0 does and does not promise. A release could meet every milestone and still fail its users if Maven Central publication succeeded but the GitHub asset name changed between versions, which would break a GUI that fetches it by name. The decision therefore fixes the asset name pattern.

The repository has no vision artifact. This change proceeds under the goal of making legacy robots easy to obtain, wrap and run on Tank Royale (G-003). That goal deliberately left the publishing mechanism open as an implementation choice, and this change makes that choice.
