---
id: CH-056
type: change
status: open
links: [P-001, CAP-001]
title: Tell a robot that it dies when every robot has run out of energy
---

On Classic every robot dies when all of them have run out of energy: the inactivity rule destroys a robot that has none left, and each gets `onDeath`. On Tank Royale the round ends as soon as no bot has energy and no bullet flies. No bot is destroyed, so the robot is not told anything but that the round has ended. A robot that changes its play after `onDeath`, such as `dsekercioglu.mega.WhiteFang`, then never does: against itself it scores 0 in all rounds on the bridge. No milestone names this change. It serves the parity campaign, and the maintainer asked for it on 2026-12-30.

If any bot has scored in such a round, Tank Royale also tells the bot with the highest score that it has won. On Classic nobody wins a round where nobody is left.

## The rule

A round has ended with every robot spent when the round's last tick shows the robot without energy, with enemies left and not destroyed. The bridge then calls `onDeath` after `onRoundEnded`, which is Classic's order, and does not call `onWin`. A robot that is without energy when its last enemy is destroyed still wins, and a robot that Tank Royale has destroyed gets one `onDeath` as today.

Tank Royale and the scores do not change.

## How it is checked

- Unit tests of the four cases: spent with enemies left, spent as the last one, destroyed, and with energy left.
- A probe on both engines that stands still against `sample.SittingDuck` until the inactivity rule has taken all energy. It must get `onRoundEnded` and then `onDeath` once in a round, and no `onWin`.
- WhiteFang is measured before and after.

## What could go wrong

- **Assumption most likely to fail:** that the last tick arrives before the message that the round has ended, with the same turn number. The probe runs the real server and fails if it does not hold.
- **Alternative:** let Tank Royale destroy the bots. That would be a change of its rules shortly before a release, for something only old robots rely on.
- `onDeath` runs on the Bot API's network thread here, as `onRoundEnded` does already.

## Identities

The identities were reserved through the repository's shared allocator on the remote. The change itself stays local until the maintainer accepts it.
