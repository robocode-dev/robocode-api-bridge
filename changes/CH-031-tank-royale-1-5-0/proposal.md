---
id: CH-031
type: change
status: open
links: [P-002, M-153, CAP-009, CAP-006, IDR-010, C-002, ADR-003, PDR-007]
title: Build 1.0.0 on the Tank Royale 1.5.0 Bot API and require Tank Royale 1.5.0
---

# Build 1.0.0 on the Tank Royale 1.5.0 Bot API

Tank Royale 1.5.0 was released on 2026-12-01, and its Java Bot API 1.5.0 is on Maven Central. The bridge prepared for 1.0.0 embeds Bot API 1.4.0 and states 1.4.0 as its minimum. The maintainer decided that 1.0.0 should embed Bot API 1.5.0 and require Tank Royale 1.5.0. People who install Tank Royale now get 1.5.0, and the bridge should be built and tested against what they run. The change happens before the publication milestone (M-153), so nothing published changes.

## What changes

- **Dependency and runtime requirement.** The version catalog selects Bot API 1.5.0. The command's metadata states Tank Royale minimum 1.5.0 within major version 1.
- **Notices.** The third-party inventory moves to Bot API 1.5.0. Its bundled components and versions are unchanged from 1.4.0: Gson 2.14.0, Gson extras 3.3.0, nv-i18n 1.34.1, and Error Prone annotations through Gson.
- **Documentation.** The guide, release-notes template, changelog, issue form example and the team capability's design and status name 1.5.0 as the default and tested pair.
- **Evidence.** The managed-bot-root decision (IDR-010) says a change of the minimum Tank Royale version needs refreshed startup and team evidence. This change therefore runs:
  - the runtime and command tests;
  - the full two-engine conformance suite with the published Tank Royale 1.5.0 runner and Bot API;
  - a Windows walkthrough in the Tank Royale 1.5.0 GUI and runner with a jar from this change.

  The maintainer authorized upgrading the installed Tank Royale GUI from 1.4.0 to 1.5.0 for this.

## Challenge

The assumption most likely to fail is that Bot API 1.5.0 behaves like 1.4.0 for the bridge. The release changes how colours inside team messages are written, and how the booter can name team members. The bridge's generated teams name members by folder, and its team messages carry serialized Java objects, so neither should change behavior. Still, C-002 requires a protocol-compatible Bot API and server pair, and assuming compatibility does not show it. The credible alternative is to keep Bot API 1.4.0 for 1.0.0 and only test against a 1.5.0 server. The cheapest useful test is the existing two-engine conformance suite, which covers team membership, messaging, names and droids, plus the team battle in the walkthrough. A conformance failure caused by the Bot API change stops this change and returns to the alternative.

Raising the minimum excludes users who stay on Tank Royale 1.4.0. The guide and release notes must say so plainly.

The repository has no vision artifact. This change proceeds under the goal of making legacy robots easy to obtain, wrap and run on Tank Royale (G-003).
