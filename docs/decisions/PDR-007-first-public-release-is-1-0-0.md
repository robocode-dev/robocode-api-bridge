---
id: PDR-007
type: decision
status: inferred
author: agent
accepted-by: []
links: [PDR-005, PDR-006, ADR-003, G-001, G-003, P-001, P-002, ARCH-002]
title: The first public release is 1.0.0 and promises stable interfaces, not complete parity
---

# PDR-007 — The first public release is 1.0.0 and promises stable interfaces, not complete parity

## Decision

The first public release of the bridge is version 1.0.0. Versions follow semantic versioning. The version number promises stability of what other software and users depend on:

- the reproduced Classic `robocode.*` API, which never changes;
- the published Maven coordinates and the GitHub release asset name;
- the command line of the executable jar, including its arguments, exit codes and the generated bot-root layout.

A breaking change to any of these requires a new major version.

The version does not promise that every legacy robot behaves as it did on Classic Robocode. Known robot limitations and open compatibility cases are documented in the user guide and the changelog. Repairs ship as minor or patch releases. This applies the earlier decision to deliver an installable bridge before comprehensive parity closure (PDR-005), and it keeps that decision's rule that a completed battle is never presented as full Classic parity. Publication itself still requires the maintainer's explicit authorization.

## Rationale

Users and a future Tank Royale GUI integration need interfaces they can rely on across releases. Those interfaces are already deliberately stable, and the bridge has completed an installation walkthrough. Calling the first release a preview or a 0.x version would signal unstable interfaces, which they are not. Withholding 1.0.0 until every robot reaches parity would tie the version to a quality goal that the parity campaign treats as continuing work.
