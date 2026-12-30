---
id: CH-057
type: change
status: open
links: [P-001, CAP-001]
title: Give a robot its death after the other events of its last turn
---

On Classic a robot handles the events of its last turn by priority, and its death has the lowest of all. It learns of the bullet that destroyed it in `onHitByBullet` and then gets `onDeath`. Tank Royale's Bot API puts the death ahead of everything else in the turn, so on the bridge `onDeath` comes first, at every death. A robot that saves what it has learned in `onDeath` never saves its last hit, and one that clears its data there can fail on the hit that follows: `jw.Booring` stops with a `NullPointerException` that it never has on Classic.

The register has had this difference as `win-or-death-before-final-status`, with the note that no robot was known to fail from it. No milestone names this change. It serves the parity campaign, where the maintainer has asked for the robots with the largest differences to be explained and their causes corrected.

## The rule

- The bridge keeps the Bot API's death event back and puts it at the end of the same queue, so the robot gets `onDeath` after the turn's other events, once.
- When a handler of a destroyed robot makes a blocking call, the robot gets `onDeath` at once. Classic ends the handler there, drops the other events and calls `onDeath`. On Tank Royale the handler waits for a turn that does not come.
- A robot that clears its events in its last turn still gets `onDeath`, and `getAllEvents()` lists the death that waits. Both are as on Classic, which keeps its system events when a robot clears the others.
- Nothing follows the death. Classic tells a dead robot nothing more, while Tank Royale still sends it what its last bullets hit.
- A robot that is destroyed while one of its handlers waits still gets the hit first, when the hit has a higher priority than that handler.
- When the Bot API ends a blocking call in `onWin` because the round is over, the turn's other events are dropped. On Classic the robot goes on for about 120 turns there, and those events are gone by then. Booring showed this while the change was made: it dances in `onWin` and failed on a hit that came after the dance.

The order of `onWin` does not change. A win comes before the status on both engines.

## How it is checked

- Unit tests with the Bot API's real queue.
- A probe on both engines that writes down the events of its last turn, one that dies in a plain fight and one that turns in `onHitByBullet`.
- Booring, Morfeas and other robots with large differences are measured before and after.

## What could go wrong

- **Assumption most likely to fail:** that nothing empties the queue between the death and its place at the end. The robot can (`clearAllEvents`), and that is handled. The Bot API does at the start of the next round, after it has handed over what is left.
- **Alternative:** change the order in Tank Royale's Bot APIs. They treat a death and a win as critical events that come first, which their shared tests require. That would be a rule for all four languages, and the bridge must still work with the released versions.

## Identities

The identities were reserved through the repository's shared allocator on the remote. The change itself stays local until the maintainer accepts it.
