---
id: CH-054
type: change
status: open
links: [P-001, CAP-008, ARCH-002]
title: Count a shot at once, as Classic does
---

On Classic a robot that has called `setFire` sees the cost at once: `getEnergy()` is lower and `getGunHeat()` is higher before the turn is sent, and a second shot in the same turn is refused. On the bridge both show the numbers from the start of the turn, and a second shot replaces the first. No milestone names this change. It serves the parity campaign, and the maintainer approved it on 2026-12-30.

## The rule

Classic's `BasicRobotProxy` keeps what the shots of the present turn cost, `firedEnergy` and `firedHeat`:

- `getEnergy()` is the energy of the turn's status less `firedEnergy`, and `getGunHeat()` is its gun heat plus `firedHeat`.
- `setFire` returns null when `getGunHeat()` is above 0. A shot always heats the gun, so a turn has room for one shot. The first one counts, with its own power.
- Both are set back to 0 when the robot has executed into the next turn, before its events are handled.
- The robot's status, as `onStatus` gives it, is not changed.

The bridge does the same with the shot it has given the Bot API. It forgets the shot where it already notes that the robot has entered a turn, and also before a custom condition is tested, because the Bot API tests conditions before any handler runs.

## How it is checked

- Unit tests of each rule, which fail on today's code.
- The probe for commands on both engines also reads its energy and gun heat right after a shot, and fires twice in one turn.
- Robots with a large difference in score that read their energy or gun heat are measured before and after.

## What could go wrong

- **Assumption most likely to fail:** that the shot is forgotten exactly when the server's numbers contain it. Forgotten too late, the shot counts twice; too early, not at all. The tests cover a handler, the return from the call, a nested call and a custom condition.
- **Alternative:** let Tank Royale's Bot API do it. Its documentation says that the values are those of the turn, and its own bots rely on that, so the bridge follows Classic instead.

## Identities

The identities were reserved through the repository's shared allocator on the remote. The change itself stays local until the maintainer accepts it.
