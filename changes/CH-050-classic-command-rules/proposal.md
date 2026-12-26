---
id: CH-050
type: change
status: open
links: [G-001, CAP-008, CRIT-008, REG-001]
title: Apply Classic's rules to the commands a robot gives
---

# Classic's rules for a robot's commands

## Why

The sweep over all registered robots on 2026-12-26 found that the bridge hands several commands to the Bot API as the robot wrote them, where Classic applies a rule first. The largest effect comes from firing. Classic limits a shot to a power from 0.1 to 3. Tank Royale limits the bullet the same way, but takes the whole requested power from the robot's energy, in every version from 1.4.0 to 1.7.0. A robot that calls `setFire(getEnergy() - 2)` falls from 100 to 2 energy with one shot. With the limit in the bridge, most of the measured robots with much too low scores come within the normal spread of Classic: NanoStalker from -69% to 0%, Muffin from -81% to -7%, Serunyr from -41% to +1%.

Two accepted criteria demand the present behaviour. `ROUTE-002` says the Bot API receives the same power, and `ROUTE-013` says an independence flag reaches its own call alone. Both describe the routing correctly and Classic wrongly.

The change is plan-less. It serves behavioural fidelity to Classic Robocode (`G-001`).

## What changes

- **Firing (`ROUTE-014`, replaces `ROUTE-002`).** The power is limited to Classic's 0.1 to 3. A robot with less energy than the shot costs fires with the energy it has left, where the Bot API refuses the shot today.
- **Independence flags (`ROUTE-015`, replaces `ROUTE-013`).** `setAdjustRadarForGunTurn` also sets the radar's independence of the body, unless the robot has set that flag itself. Stop, resume and the other flags keep their meaning.
- **Fire assistance and a new round (`ROUTE-016`).** Only a robot that is not an `AdvancedRobot` gets fire assistance, whatever its flags. A new round starts with the flags off and with the full turn rate and velocity, because Classic gives the robot fresh commands and the Bot API keeps the old ones.
- **A two-engine measurement (`ROUTE-017`).** One probe robot gives these commands on both engines and reports what each did to its energy, headings and velocity. The unit tests check what the bridge calls, and one of them demanded a wrong unit for `setMaxTurnRate` until `6d1422e`. Only the measurement catches such an error.
- **Documentation.** CAP-008's criteria and README, the register, the observable-surface map and the changelog.

## Challenge

The assumption most likely to fail is that a shot with all the remaining energy can be reproduced. The server refuses a shot that costs the robot's whole energy. The bridge therefore leaves a remainder so small that the server treats the robot as disabled, as Classic does at zero. The two-engine probe tests this first; if a robot can still move afterwards, the bridge keeps refusing the shot and the register says so.

The alternative is to repair only Tank Royale's server. That is wanted too, but the bridge promises to work with every release from 1.4.0, so it needs the limit in any case.

An implementation could meet the criteria and still fail a robot author if the energy changes between the robot's call and the server's turn. A bullet that hits the robot in between can make the last shot fail, where Classic uses the energy the robot has when the turn runs.

## Identity allocation

`CH-050` and `ROUTE-014` to `ROUTE-017` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`. The change stays on a local branch and is not pushed.
