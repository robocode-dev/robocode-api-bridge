---
id: ADR-003
type: decision
status: inferred
author: agent
accepted-by: []
links: [G-003, P-002, CAP-009, IDR-010, ARCH-001, ARCH-002, C-002, C-007, PDR-007]
title: Distribute the bridge as a runtime library and an executable jar on Maven Central
---

# ADR-003 — Distribute the bridge as a runtime library and an executable jar on Maven Central

## Decision

The bridge is released as two Java artifacts under the Maven group `dev.robocode.tankroyale`, published to Maven Central with sources, Javadoc, signatures and a complete POM:

- **`robocode-api-bridge-runtime`** is the library a generated bot loads at battle time. It holds the frozen Classic `robocode.*` API and the adapter behind it. It is not shrunk or relocated, because the robots' compiled references to `robocode.*` must resolve unchanged ([the frozen API surface](../architecture/ARCH-002-frozen-robocode-api-surface.md)).
- **`robocode-api-bridge`** is an executable jar, `robocode-api-bridge-<version>.jar`, run as `java -jar`. It wraps existing robot jars into a managed Tank Royale bot root. It carries the runtime library and the Tank Royale Bot API it was built against as embedded resources, and installs them into the bot root it generates. This keeps the pinned-library behaviour of the separate managed bot root (IDR-010).

The same executable jar is attached to a GitHub release of the bridge repository under exactly that name pattern, so that a program can fetch it by version. Both Java artifacts carry the Apache-2.0 license and, because the runtime contains code derived from Classic Robocode, the EPL-1.0 license. Both licenses appear in the jar and in the published POM. The ZIP package, its launch scripts and its bundled copy of the guide are not part of the distribution. The guide stays in the repository and the command links to it.

The build follows the Tank Royale repository's conventions so that one maintainer can release both projects the same way:

- one version in a root `VERSION` file;
- short module directories (`runtime/`, `cli/`) with their artifact names set as archive names;
- common Java, publishing and signing configuration in the root build, with credentials only in the user's Gradle properties;
- Gradle helpers in `buildSrc`;
- publication through the Central Portal's OSSRH staging API;
- a `--version` smoke test for the executable jar;
- a dated changelog entry, which the release workflow checks before a release.

Bridge code targets Java 11. Tests run on Java 17 so that JUnit 6 can be used. [The architecture overview](../architecture/README.md) describes the runtime, wrapper and adapter that these artifacts package.

## Rationale

A single versioned jar is how Tank Royale already ships its booter, server, runner and Rumble command line, and it needs nothing beyond the JDK the generated bots already require. Maven Central gives the runtime a stable, signed coordinate and gives any later installer, including the Tank Royale GUI, a versioned artifact to depend on. A fixed GitHub asset name serves people and programs that download releases directly. Following Tank Royale's conventions avoids a second, divergent release procedure for the same maintainer.

The executable jar has to provide what the ZIP provided: bundled libraries, notices, a clear error for a missing JDK, and identifiable provenance. Its own evidence must show that. A future need for native installers, or for shrinking the command-line jar, can be added without changing these coordinates.
