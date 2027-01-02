---
id: AN-757
type: analysis
status: active
links: [CAP-001, EVT-039, EVT-040, AN-756]
carried-by: [REG-001]
title: HVilela scores more because Tank Royale's radar hits a circle, and its late scans were seen from the wrong turn
provenance: inferred
reversal-cost: low
---

# HVilela, late scans and the shape of the radar

## Finding and consumer

`AN-756` left `hvilela.HVilela` without an explanation. Following two copies of it turn by turn led to two differences. The bridge worked out the bearing and the distance of a scan when the robot handled it, not when the robot scanned. That is a fault of the bridge, and `CH-062` corrects it, but it does not explain the score. The score comes from the radar: Classic's hits the square around a robot, and Tank Royale's hits a circle inside that square. The consumers are the deviation register, `CH-062`, and the maintainer, who decides about Tank Royale's radar.

## Conditions

The measurements ran on 2027-01-02 on the maintainer's Windows 11 machine with Classic 1.14.0, a Tank Royale runner built from its main branch at `3cbe2e39d`, and Bot API 1.8.0. The bridge before the change was `d183a09`. Each robot met itself in 35 rounds on an 800 by 600 battlefield, with four battles at a time. To follow HVilela turn by turn, a class that extends it printed its state. The jars were only read and run.

For the radar, a private copy of Tank Royale was built in which the two edges of the radar's sweep hit the square of 36 by 36 around a robot. Nothing else was changed, and the copy is not published.

## Late scans

HVilela calls `fire()` in the handler of a custom event, which comes before its scans. `fire()` takes a turn, so the scan of that turn is handled a turn late. From shared starts both engines agreed in every turn until the first shot. The first scan after it was:

| Scan of time 30, handled at time 31 | Bearing in radians | Distance |
|---|---|---|
| Classic | -1.4518 | 275.69 |
| The bridge before the change | -1.4807 | 274.85 |

The bridge took the enemy's place from the turn of the scan and the robot's own place and heading from the turn after it. With the change the battle followed Classic until time 63 instead of 31.

## The radar

HVilela turns its radar to the enemy's last place and no further, so the radar stops beside an enemy that moves. At time 63 it passed 21.9 from the enemy's centre. A corner of the square is 25 from the centre and the circle's edge 18, so Classic scanned the enemy and Tank Royale did not. When HVilela loses its enemy, it stops and turns its radar all the way round. On Tank Royale both copies then stand still more often, and a shot hit 59% of the time in ten rounds, against about 25% on Classic.

## Scores

The differences are in percent of Classic's score.

| Robot | Before | With `CH-062` | Square radar only | Both |
|---|---|---|---|---|
| `hvilela.HVilela` | +48, +54 | +49, +65, +66, +69 | -7, -9 | -11, -3, -1, +3 |
| `slugzilla.ButtHead` | +1, +4 | +17, +26, +42, +84 | +55, +62 | +79, +84, +134, +199 |
| `nexus.Prototype` | -17, -22 | -18, -19 | | -25, -26 |

- The radar's shape is HVilela's whole gap. The late scans are not part of it, and with the circle the score may be a little further off than before.
- ButtHead does not come closer with the square. `AN-756` measured -23% to +87% for it with the build of the first column, so the two battles here are at the low end, and two to four battles say little about it. Its gap remains with the square, where two of six battles were higher than any seen with that build. It therefore has another cause, which the circle may partly hide.
- Prototype shows no sure change.

## What remains

- The radar's circle. Tank Royale's documentation describes the circle as a choice, also for bullets and for robots that meet, so the bridge can only tell users about it.
- The bearing of a collision can still differ by a turn's rotation. Classic works it out while the robots of a turn are moved one by one, and the bridge from the places and headings at the end of the turn.
- ButtHead's and Prototype's difference.

## Disposition

The late scans are corrected in `CH-062`. The radar stays open in the register, now with a robot whose score depends on it.
