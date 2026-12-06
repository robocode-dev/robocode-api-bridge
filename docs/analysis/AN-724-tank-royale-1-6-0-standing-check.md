---
id: AN-724
type: analysis
status: active
links: [P-002, M-150, P-001, M-155, CAP-006, C-002, AN-722, AN-723]
title: Tank Royale 1.6.0 passes the bridge's release check, and a robot that falls several turns behind can still miss team messages
provenance: inferred
reversal-cost: low
---

# Tank Royale 1.6.0 release check

## Finding and consumer

Tank Royale's next release after 1.5.0 was planned as 1.5.1 and was published as 1.6.0 on 2026-12-06. [AN-722](AN-722-release-1-0-0-publication.md) and [AN-723](AN-723-tank-royale-1-5-1-keeps-team-messages.md) call it 1.5.1 because that was its name when they were written; both mean this release.

This record is the repository's standing check of a new Tank Royale 1.x release against the bridge. Its consumers are the bridge's promise to work with every later 1.x release, the GUI milestone M-150 of [the distribution plan](../plans/P-002-build-distribution-and-bot-acquisition.md), and the deviation register of the parity plan (P-001, M-155).

The published 1.6.0 runner works with the bridge, and the team-message correction that AN-723 showed on a local candidate holds in the published release. One full conformance run out of three failed the blocking team-message test (TEAM-002) for a different reason: a receiving robot that falls more than two turns behind can miss team messages, because the Tank Royale Bot API discards non-critical events older than two turns. Classic Robocode keeps a robot's team messages until the robot next executes. This is a bridge deviation that the Bot API 1.5.0 embedded in bridge 1.0.0 already has; it is not a regression in Tank Royale 1.6.0.

## Conditions

All runs took place on 2026-12-06 on the maintainer's Windows 11 machine, with the bridge at `b005160` and Maven Central's Tank Royale Bot API 1.5.0 (SHA-256 `a7d0229942111376a9fc645b8622d71258a4ad31ed9ffea1d4a15249bb45dfdc`). The runner was Maven Central's `robocode-tankroyale-runner-1.6.0.jar`, whose SHA-1 matched the checksum published beside it and whose SHA-256 was `4050d0e8a24fe24de7f6c8fd2d944abab122e38d3e25000410a05e8ac1ac6fd5`.

The runner attached to the GitHub release `v1.6.0` has a different SHA-256, `bec651a785eb67c8a3aac8fedf6e3677ba6c7783bf958a9bcf01c5851289a005`. The two jars hold the same entries, and the server's own classes are identical; the only differing classes are generated protocol schema classes and a terminal library's classes of unchanged size, consistent with two separate builds of the same source. Between the AN-723 candidate (`35dab9a71`) and the `v1.6.0` tag, the server, runner, Bot API, schema and build sources changed only in version numbers.

While the second full run was in progress the agent compared the two runner jars on the same machine, which added some host load during that run.

## Observations

**Two-engine conformance.** The full tier-2 suite ran three times in sequence with the published 1.6.0 runner. The first and third runs passed every test with none skipped. The second run failed TEAM-002 alone.

**Forced skipped turns.** The blocking team-message battle of TEAM-002 was run on its own as in AN-723, with a Tank Royale turn timeout of 3 ms for 10 rounds and 160 messages due per battle. In three battles the robots skipped 45, 28 and 34 turns, and every message arrived: 154, 154 and 153 on the next turn and the rest late after a skipped turn, with no lost, duplicated or misordered message. The server-side correction of Tank Royale's CH-122 therefore holds in the published release.

**The TEAM-002 failure.** In one round the sender's movement began at turn 16 instead of turn 8, so its first turns were delayed, and its messages `move@16`, `handler-a@21` and `handler-b@21` followed. The receiver reported no error for those three, then reported every later message of the round (`body@54` onwards) as out of order, which means one of the three never reached it. In the same battle the receiver recorded a skipped-turn run covering turns 12 to 38 without a break, the only run long enough to span those messages.

The Tank Royale Bot API, in 1.5.0 as in 1.6.0, drops every non-critical event older than two turns from its event queue whenever a tick arrives and before it dispatches events (`EventQueue.MAX_EVENT_AGE` with `removeOldEvents`), and a team message is not critical. The bridge receives team messages through that queue. Classic Robocode instead collects a robot's team messages in the robot's own queue (`RobotPeer.teamMessages`) and turns them into message events with the current time only when the robot next executes (`TeamRobotProxy.loadTeamMessages`), so a robot that skips many turns still receives every message. The forced 3 ms battles skip turns often but rarely three in a row for the receiver, which is why they did not show the loss.

The explanation fits the code and the recorded turns, but it was not confirmed by reproducing a long receiver stall on purpose.

## What remains for M-150

The GUI side of M-150 shipped in Tank Royale 1.6.0: the Classic menu, fetching and checking the bridge, importing into a managed bot root, and the prefilled problem form, with the GUI's own tests and the maintainer's Windows trial recorded in Tank Royale's CH-123. The stand-alone route is the walkthrough of the 1.0.0 jar in [AN-719](AN-719-release-1-0-0-gui-walkthrough.md). The milestone also asks for a recorded upgrade that preserves robot data, which needs a bridge release newer than 1.0.0 to upgrade to, so M-150 stays open until such a release exists and the upgrade is recorded.

## Limits

Only Windows was exercised, with three full runs and three forced battles. The cause of the TEAM-002 failure is inferred from the code and the receiver's recorded skipped turns; no run reproduced it deliberately, and the round's own console output was not kept. The failing run had extra host load from the agent's concurrent work. Whether the receiver loss should be closed in the bridge, by keeping team messages outside the Bot API's event aging, or in the Bot API, is left to a parity change.
