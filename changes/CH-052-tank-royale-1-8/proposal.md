---
id: CH-052
type: change
status: open
links: [P-001, CAP-001, CAP-006, CAP-008]
title: Follow Classic with Tank Royale 1.8.0
---

Tank Royale 1.8.0 corrects many rules that differed from Classic Robocode, most of them found with this bridge. This change prepares the bridge for it. The change is plan-less in the sense that no milestone names it; it serves the parity campaign, and the maintainer asked for it on 2026-12-29.

## What changes

- **A radar that follows an independent gun.** When a robot has made its gun and radar independent of the body, but not the radar independent of the gun, Classic takes the body's turn from the radar twice. Tank Royale's server did the same up to 1.7.0, and 1.8.0 does not. The bridge then takes the body's turn from the radar itself, so the robot sees and does the same as in Classic on every server. It gets a criterion of its own.
- **Others after the robot's own death.** Up to 1.7.0 the server counts the living teammates of a destroyed robot as its enemies, and the bridge allows for that. 1.8.0 counts them right, so the bridge must add them as it does for a living robot. The criterion is unchanged.
- **A message that comes while a handler runs.** The new Bot API delivers it as soon as the handler ends, before `run()` goes on. Classic does the same. One unit test expects the older order and is corrected.
- **The leader of an imported team.** Tank Royale 1.8.0 gives a team's first member the leader's rules, as Classic does. The bridge writes the members in Classic's order, so this needs no code. A two-engine test proves it, and a new criterion says so.
- **Interrupted handlers and the gun's cooling.** The new Bot API interrupts a handler that allows it, and the new server has the gun ready in Classic's turn. Neither needs code. Each gets a two-engine test and a criterion.
- **Known limitations.** The guide, the changelog and the register of differences say which limits 1.8.0 removes, and for which servers they still hold. They also name a difference found on the way: Tank Royale 1.7.0 and older give a team points for hitting its own members.

The server's version decides which rule the bridge follows, because the bridge promises to work with Tank Royale 1.4.0 and every later 1.x release.

## What waits

The bridge's fixed Bot API version changes to 1.8.0 when it is on Maven Central, which it has been since 2026-12-31. Until then this branch was tested with a Bot API and a runner built from Tank Royale's main, as the policy on local builds allows. The corrected test and the texts hold only with that Bot API, so the change is offered for acceptance together with the version change, and nothing is pushed or released before that.

## How it is checked

- Unit tests of the radar and of the count with the version of an older and a newer server.
- The two-engine tests with the local builds, and with the published 1.7.0 server and the new Bot API.
- A robot on both engines whose handler is slow while a new event comes, to confirm Classic's order.
- A team battle on both engines in which the leader dies.

## What could go wrong

- **Assumption most likely to fail:** that 1.8.0 is released with the rules main has today. The tests are run again with the published release before the change is offered for acceptance.
- **Alternative:** require Tank Royale 1.8.0 and drop the version checks. That is simpler, but breaks the promise about 1.4.0 and later.
