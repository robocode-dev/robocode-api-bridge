---
id: AN-756
type: analysis
status: active
links: [CAP-008, ROUTE-028, ROUTE-029, AN-708, AN-754, AN-755]
carried-by: [REG-001]
title: Every robot could fire its first shot of a round one turn earlier than on Classic, and Eraser's gap comes from its own name
provenance: inferred
reversal-cost: low
---

# The first shot of a round, and why Eraser scores more

## Finding and consumer

`AN-755` left three robots that score much higher than on Classic without an explanation. `slugzilla.ButtHead` led to a difference that concerns every robot: on Tank Royale its first shot of each round could come one turn earlier. `traker.Eraser` scores more because Tank Royale hides its opponent's name. `hvilela.HVilela` is still not explained. The consumers are the deviation register and the change that corrects the first shot.

## Conditions

The measurements ran on 2027-01-02 on the maintainer's Windows 11 machine with Classic 1.14.0, a Tank Royale runner built from its main branch at `3cbe2e39d`, and Bot API 1.8.0. The bridge before the change was `376cb27`. Each robot met itself in 35 rounds on an 800 by 600 battlefield, with four battles at a time, so that both builds ran under the same load. Private copies of Eraser and ButtHead were compiled from the source in their jars. The jars were only read and run.

## The first shot

Two copies of ButtHead were followed turn by turn from four shared starts. In three of them both engines agreed until the first shot, and in all four that shot came one turn earlier on Tank Royale. ButtHead turns around when its enemy fires, so the robots then went different ways.

A robot that prints its gun heat shows the reason:

| Robot's time | Classic | Tank Royale before the change |
|---|---|---|
| 0 | 3.0 | 2.9 |
| 1 | 2.9 | 2.8 |
| 29 | 0.1 | 0, and the robot can fire |
| 30 | 0, and the robot can fire | 1.1 after a shot of power 1 |

Both engines start a round with a heat of 3. Classic shows the first turn before it cools the gun, and Tank Royale after it. From one shot to the next the turns were already the same.

With the change the heats agree in every turn. Three of the four starts then followed Classic for more than 100 turns instead of 30.

## Scores

The differences are in percent of Classic's score, in six battles of each build unless fewer are given. Three of the six with the change ran with a trial that corrected the heat in the same way.

| Robot | Before | With Classic's first shot |
|---|---|---|
| `slugzilla.ButtHead` | +49 to +158, mean +92 | -3 to +87, mean +34 |
| `logiblocs.Fire` | -65 to -37, mean -48 | -43 to +10, mean -17 |
| `nexus.Prototype` | -26 to -16, mean -20 | -40 to -7, mean -26 |
| `sample.TrackFire`, three battles | -22 to -6, mean -14 | -11 to -5, mean -7 |
| `dvogon.GangBang`, three battles | -23 to +11, mean -10 | -15 to +7, mean -2 |
| `sample.Fire`, three battles | -47 to -24, mean -34 | -34 to -23, mean -30 |
| `hvilela.HVilela`, three battles | +43 to +68, mean +57 | +52 to +61, mean +55 |

ButtHead and `logiblocs.Fire` came closer. The means of the others differ by less than their battles do, so nothing follows for them. `uccc.Scrapple` varied from -91% to +141% and shows nothing.

## Where ButtHead parts next

In the three starts that were examined, the robots parted again when the radar stopped just beside the enemy. At a distance of 190 the radar ended 7.5 degrees from the enemy's centre. Classic scanned the enemy, and Tank Royale did not. Classic's radar hits the square of 36 by 36 around a robot, whose corners are 25 from its centre. Tank Royale's radar hits a circle with a radius of 18, which is 5.4 degrees at that distance. Most robots sweep the radar past the enemy and do not notice the difference.

## Eraser

Eraser compares the scanned robot's name with its own. When they are equal it does not shoot. In a battle against itself it therefore never shoots on Classic, and always shoots on Tank Royale, which hides the name. `AN-708` found this earlier. Two copies, two battles each, now show that it is the whole gap: a copy that always shoots scored 4% and 10% below Classic. A copy that never shoots scored 94% and 97% below, because the rounds without a hit end by Tank Royale's inactivity rule, which takes the last energy from both robots in the same turn.

## What remains

- HVilela, and part of Prototype's, ButtHead's and Scrapple's difference.
- The radar against the corners of a robot, which the bridge cannot correct because the server decides what is scanned.

## Disposition

The first shot is corrected in `CH-061`. The radar is open in the register, and Eraser belongs to the deliberate entry for hidden names.
