---
id: CH-032
type: change
status: open
links: [P-002, M-153, CAP-009, CAP-006, IDR-010, C-002, ADR-003, AN-720]
title: Lower the Tank Royale minimum for 1.0.0 to 1.4.0
---

# Lower the Tank Royale minimum to 1.4.0

CH-031 made 1.0.0 embed the Tank Royale 1.5.0 Bot API and require Tank Royale 1.5.0. The maintainer then asked whether Tank Royale 1.4.0 can also be supported, because the protocol the bridge uses may not have changed. Between 1.4.0 and 1.5.0 the protocol schemas changed only the description of the colour format, and the Java Bot API changed only how it reads and writes colour text. The server changed when scans happen within a turn and stopped scanning dead bots; the runner changed how it finds team members and reports bots that exit by themselves. None of these touches the messages the bridge depends on. Tank Royale 1.3.x and older lack the handshake fields, the bot-name map and the batched team messages that 1.4.0 introduced, so they stay unsupported.

The maintainer decided on 2026-12-03 to lower the minimum if the full two-engine conformance suite passes with the published Tank Royale 1.4.0 runner and the 1.5.0 Bot API. Two such runs on 2026-12-03 passed all 47 tests after commit `93dabc4` removed two intermittent failures: a bridge deviation in which a status queued before a robot's first `execute()` was visible to it, and a team-message probe that treated a skipped turn as a bridge fault. The change happens before the publication milestone (M-153), so nothing published changes.

## What changes

- **Runtime requirement.** The command's metadata states Tank Royale minimum 1.4.0 within major version 1. The embedded Bot API stays 1.5.0, as do the notices.
- **Documentation.** The guide, release-notes template and changelog name 1.4.0 as the minimum, keep 1.5.0 as the tested default, and say that Tank Royale 1.3.x and older are not supported. The team capability's status records the 1.4.0 evidence.
- **Evidence.** The managed-bot-root decision (IDR-010) requires refreshed startup and team evidence when the minimum changes. This change runs the runtime and command tests, the full two-engine conformance suite with the published Tank Royale 1.4.0 runner and the 1.5.0 Bot API, and solo and team runner battles with the 1.4.0 runner using a jar from this change. The GUI is not exercised on 1.4.0: the installed GUI is 1.5.0, and the runner embeds the same 1.4.0 server the GUI would start.

## Challenge

The assumption most likely to fail is that a Bot API newer than the server always works within the same major version. C-002 requires a protocol-compatible pair and does not let us assume one. The protocol comparison above supports it for this pair, and the conformance suite tests what the bridge actually exercises: startup, names, team membership, message delivery during blocking calls, recipient isolation and droids. The credible alternative is to keep the 1.5.0 minimum, which costs users who stay on 1.4.0. A conformance or runner-battle failure that only the 1.4.0 server shows stops this change and returns to that alternative.

A second risk is the intermittent failures seen before `93dabc4`. Earlier full runs with the 1.4.0 runner failed EVT-005 three times in four. After the fix, the suite passed with both runners, including runs while the host was under heavy load. This change reruns the suite on its own candidate rather than relying on those runs.

The repository has no vision artifact. This change proceeds under the goal of making legacy robots easy to obtain, wrap and run on Tank Royale (G-003).
