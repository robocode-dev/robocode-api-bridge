---
id: AN-743
type: analysis
status: active
links: [CAP-002, CAP-008, REG-001]
carried-by: [REG-001]
title: Tank Royale's server cools the gun one turn later, drains robots that fire without hitting, has no weaker bullet than 0.1, and stops the gun and radar of a robot without energy
provenance: inferred
reversal-cost: low
---

# Gun cooling, inactivity, the weakest shot and turning without energy

## Finding and consumer

Four rules of Tank Royale's server differ from Classic's, and the bridge cannot change them. After every shot the gun is ready one turn later than on Classic. Robots that fire but hit nothing for 450 turns lose energy, where Classic leaves them alone. A robot with less than 0.1 energy cannot fire, where Classic lets it fire with what it has. A robot without energy cannot turn its gun or radar, where Classic still turns them. The consumers are the deviation register, which gains four open entries, and the maintainer, who decides whether to repair the server.

## Conditions

The battles ran on 2026-12-26 on the maintainer's Windows 11 machine, with the bridge as ROUTE-014 to ROUTE-017 describe it, its embedded Bot API, the default Tank Royale 1.4.0 runner and Classic 1.12.0. The probe robot stands still against `sample.Target`, which never fires, and aims away from it. It measures one thing per round, in three kinds of rounds. In the first it times its shots and then fires with power 1 whenever its gun is cool. In the second it spends its energy down to 0.05 and fires once more. In the third it fires its last energy and then asks its body, gun and radar to turn 90 degrees each. The battle was run twice.

## Observations

Every round of the same kind gave the same numbers in both battles.

| Measured | Classic | Tank Royale through the bridge |
|---|---|---|
| Turns from a shot of power 3 to the next | 16 | 17 |
| Turns from a shot of power 2 to the next | 14 | 15 |
| Turns from a shot of power 1 to the next | 13 | 14 |
| First turn in which energy is drained | none before turn 800 | 451 |
| Energy left at turn 800 | 39.70 | 8.70 |
| A shot with 0.05 energy left | fired with 0.05 | refused |
| Turned without energy: body, gun, radar | 0, 90, 180 | 0, 0, 0 |

The gun carries the radar, so Classic's radar turned twice as far as it was asked to.

## Cause

- **Gun cooling.** `GunEngine.coolDownAndFireGuns` either fires a bot's gun or cools it in a turn. Classic adds the heat of the shot and then cools the gun in the same turn (`RobotPeer`), so its gun is ready a turn earlier.
- **Inactivity.** `TurnProcessor.processTurn` restarts the count of inactive turns only when a bullet hits a bot. Classic's `Battle.resetInactiveTurnCount` restarts it for every 10 energy the robots lose, and the energy a robot fires with counts.
- **Weakest shot.** `GunEngine` refuses a power below 0.1. Classic limits the power to at least 0.1 first and to the robot's energy after that, so its last shot can be weaker.
- **Turning without energy.** `TurnProcessor` drops every movement of a bot whose energy is zero. Classic cancels the move and the turn of the body, but `RobotPeer.updateGunHeading` and `updateRadarHeading` do not look at the energy.

The rules for cooling and inactivity read the same in the sources of Tank Royale 1.4.0, 1.5.0, 1.6.0 and 1.7.0.

## How far it reaches

A robot that always fires at full power gets about one shot in seventeen fewer. That applies to every robot that fires whenever it can, on both sides of a battle, so the effect on a score share is smaller than the effect on the number of shots. A robot that waits with firing until it has aimed can lose nothing. The drain needs 450 turns without a hit, which happens when both robots dodge well. No score effect of either was measured. The weakest shot does almost no damage. A robot without energy can no longer scan by turning its radar, which matters if it gets energy back from a bullet that hits. By then the Bot API and the bridge have also dropped the turns it had ordered, so a robot that ordered its radar to turn forever only once has to order it again, where on Classic the radar never stopped. Such a robot also stops at once, where on Classic it slows down over a few turns.

## Repair

All four repairs belong in Tank Royale's server. Those for cooling and inactivity change the outcome of battles between Tank Royale's own bots as well, so they are a decision about Tank Royale's rules and not only about the bridge.

## Evidence

[The evidence archive](AN-743-server-gun-cooling-and-inactivity-evidence.zip) holds the probe robot, the temporary test that ran it and the lines it printed on each engine. The probe is not part of the test suite.
