---
id: CH-035-tasks
type: change-tasks
status: active
links: [CH-035]
title: Keep team messages for a robot that falls behind
---

# CH-035 tasks

- [x] Narrow IDR-001 to the one exception for team messages the Bot API's queue discarded, and name it in the design overview (`docs/design/README.md`).
- [x] Record and deliver dropped team messages in the runtime: `HeldTeamMessages`, `BotApiTickHook`, and their wiring in `BotPeer` and `MessageEventMapper` (TEAM-002).
- [x] Unit tests for the bookkeeping, the delivery through the peer and the hook's path through the embedded Bot API, with the peer test shown to fail without the delivery.
- [x] A two-engine conformance probe and test with a stalling receiver and a short Tank Royale turn timeout (TEAM-002), shown to fail without the correction.
- [x] Update TEAM-002's evidence note, the team capability's design, the guide's compatibility limits and the changelog, and regenerate the evidence manifest.
- [x] Run tier 1 and the full tier-2 suite against the published Tank Royale 1.6.0 runner.
