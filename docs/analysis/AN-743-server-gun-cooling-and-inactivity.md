---
id: AN-743
type: analysis
status: active
links: [CAP-002, CAP-008, REG-001]
carried-by: [REG-001]
title: Tank Royale's server cools the gun one turn later, drains robots that fire without hitting, and has no weaker bullet than 0.1
provenance: inferred
reversal-cost: low
---

# Gun cooling, inactivity and the weakest shot

## Finding and consumer

Three rules of Tank Royale's server differ from Classic's, and the bridge cannot change them. After every shot the gun is ready one turn later than on Classic. Robots that fire but hit nothing for 450 turns lose energy, where Classic leaves them alone. A robot with less than 0.1 energy cannot fire, where Classic lets it fire with what it has. The consumers are the deviation register, which gains three open entries, and the maintainer, who decides whether to repair the server.

## Conditions

The battles ran on 2026-12-26 on the maintainer's Windows 11 machine, with the bridge as ROUTE-014 to ROUTE-017 describe it, its embedded Bot API, the default Tank Royale 1.4.0 runner and Classic 1.12.0. The probe robot stands still against `sample.Target`, which never fires, and aims away from it. In odd rounds it times its shots and then fires with power 1 whenever its gun is cool. In even rounds it spends its energy down to 0.05 and fires once more.

## Observations

Every round of the same kind gave the same numbers.

| Measured | Classic | Tank Royale through the bridge |
|---|---|---|
| Turns from a shot of power 3 to the next | 16 | 17 |
| Turns from a shot of power 2 to the next | 14 | 15 |
| Turns from a shot of power 1 to the next | 13 | 14 |
| First turn in which energy is drained | none before turn 800 | 451 |
| Energy left at turn 800 | 39.70 | 8.70 |
| A shot with 0.05 energy left | fired with 0.05 | refused |

## Cause

- **Gun cooling.** `GunEngine.coolDownAndFireGuns` either fires a bot's gun or cools it in a turn. Classic adds the heat of the shot and then cools the gun in the same turn (`RobotPeer`), so its gun is ready a turn earlier.
- **Inactivity.** `TurnProcessor.processTurn` restarts the count of inactive turns only when a bullet hits a bot. Classic's `Battle.resetInactiveTurnCount` restarts it for every 10 energy the robots lose, and the energy a robot fires with counts.
- **Weakest shot.** `GunEngine` refuses a power below 0.1. Classic limits the power to at least 0.1 first and to the robot's energy after that, so its last shot can be weaker.

The first two rules read the same in the sources of Tank Royale 1.4.0, 1.5.0, 1.6.0 and 1.7.0.

## How far it reaches

A robot that always fires at full power gets about one shot in seventeen fewer. That applies to every robot that fires whenever it can, on both sides of a battle, so the effect on a score share is smaller than the effect on the number of shots. A robot that waits with firing until it has aimed can lose nothing. The drain needs 450 turns without a hit, which happens when both robots dodge well. No score effect of either was measured. The weakest shot does almost no damage.

## Repair

All three repairs belong in Tank Royale's server. The first two change the outcome of battles between Tank Royale's own bots as well, so they are a decision about Tank Royale's rules and not only about the bridge.

## Evidence

[The evidence archive](AN-743-server-gun-cooling-and-inactivity-evidence.zip) holds the probe robot, the temporary test that ran it and the lines it printed on each engine. The probe is not part of the test suite.
