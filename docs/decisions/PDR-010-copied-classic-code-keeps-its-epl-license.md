---
id: PDR-010
type: decision
status: inferred
author: agent
accepted-by: []
links: [CAP-010, ARCH-002, CH-044]
title: Code copied from Classic Robocode keeps its EPL 1.0 license and says so in its header
---

# PDR-010 — Code copied from Classic Robocode keeps its EPL 1.0 license and says so in its header

## Decision

When the bridge needs behaviour Classic Robocode implements, it may copy Classic's code rather than reimplement it. A copied file keeps Classic's copyright and Eclipse Public License 1.0 header, and adds a note under it that names the Classic version and the class it came from and says whether it is copied unchanged, copied with named changes, or adapted. The bridge's licensing notes (`runtime/README.md` and the command's `META-INF/THIRD-PARTY.md`) name the packages that hold such files. The bridge's own code stays Apache-2.0.

## Context

The runtime's `robocode.*` API is already derived from Classic and ships under EPL 1.0 next to the bridge's Apache-2.0 code, with both license texts in every published jar. `CH-044` copies Classic 1.12.0's rewriter, verifier and checked classes, and adapts its class loader and security checks, into the runtime.

## Why this way

Copying Classic's sandbox keeps its rules exactly Classic's (`IDR-012`) and makes a later Classic release easy to follow: the header says which version a file came from, so a diff against the next release shows what to copy again. EPL 1.0 requires that copied code keep its license and that its source stay available; the header note and the published `-sources.jar` meet both.

## Alternatives not chosen

Reimplementing the code under Apache-2.0 would keep the bridge under one license, but the rules would then be the bridge's own reading of Classic, which `IDR-012` rejects. Depending on Classic's engine jar instead of copying would bring all of Classic's engine into every bot.

## Consequences

The runtime has EPL files in two places: the `robocode.*` API, and the sandbox classes in `dev.robocode.tankroyale.bridge.sandbox` that say so in their headers. A reader tells which files are EPL from their headers, not from their package alone.

## Approval

Flemming N. Larsen chose on 2026-12-13 to copy Classic's code with its EPL 1.0 headers, before `CH-044` was proposed.
