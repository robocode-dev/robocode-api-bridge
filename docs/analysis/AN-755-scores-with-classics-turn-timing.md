---
id: AN-755
type: analysis
status: active
links: [CAP-001, CAP-008, EVT-036, EVT-038, ROUTE-026, ROUTE-027, AN-754]
carried-by: [REG-001]
title: With Classic's turn timing in blocking calls and handlers, GangBang scores as on Classic
provenance: inferred
reversal-cost: low
---

# What Classic's turn timing does for the scores

## Finding and consumer

`AN-754` found four differences in timing between the bridge and Classic. With all four corrected, `dvogon.GangBang`, which had scored twice as much as on Classic, scores as there, and several other robots come closer. The consumers are the deviation register and the change that corrects the timing.

## Conditions

The measurements ran on 2027-01-02 on the maintainer's Windows 11 machine with Classic 1.14.0, a Tank Royale runner built from its main branch at `3cbe2e39d`, and Bot API 1.8.0. The bridge before the change was `3c783a8`. Each robot met itself in 35 rounds on an 800 by 600 battlefield, with four battles at a time, so that both builds ran under the same load. The counts of turns ran with Classic 1.11.1 and Tank Royale 1.8.0.

## How many turns the calls take

`TurnCountProbe` makes one blocking call at a time from standstill. On the bridge before the change, each of 16 moves took one turn more than on Classic, and 7 of 25 turns took one turn less: the body's turns of 130, 180, 270 and 360 degrees, one of 40 degrees at a limit of 4, and the gun's turn of 360. With the change every call takes as many turns as on Classic.

`HandlerTurnProbe` scans in nearly every turn. Before the change, 146 of 223 handlers began in the turn in which the handler before had asked for a turn, and some scans were two turns old. On Classic and with the change, no handler does so, and no scan is more than one turn old.

## Scores

The differences are in percent of Classic's score, two battles in each column unless more are given. The battles ran before the review of the change, which then repaired what happens to a robot's own bullets while a handler takes several turns, and a `JuniorRobot`'s turn on the spot. They were not repeated after that.

| Robot | Before | With Classic's timing |
|---|---|---|
| `dvogon.GangBang` | +108, +122 | -11, -2 |
| `uccc.Scrapple` | +223, +99 | +139, +7 |
| `traker.Eraser` | +111, +152 | +83, +90 |
| `slugzilla.ButtHead` | +124, +88 | +76, +81 |
| `sample.TrackFire` | -25, -29 | -11, -12 |
| `lw.LuthersTest` | -32, -34 | -11, -28 |
| `nexus.Prototype` | -20, -28 | -17, -18 |
| `sadoner.killer` | -11, -8 | -1, -1 |
| `hvilela.HVilela` | +47, +65 | +52, +74 |
| `davv.DOne` | -40, -44 | -39, -48 |
| `mwj.A1176183` | -38, -44 | -41, -44 |
| `logiblocs.Fire` | -47, -53 | -27, -56 |
| `Legend.Qetro`, seven battles | -24 to +127 | +15 to +132 |
| `sample.Fire`, seven battles | -41 to -22 | -41 to -29 |

`sample.RamFire`, `supersample.SuperRamFire` and `supersample.SuperTrackFire` stayed within 14% of Classic in every battle.

GangBang, TrackFire and killer now score about as on Classic. Eraser, ButtHead, LuthersTest and Prototype came closer in both battles than in either battle before, but a score varies so much that two battles do not prove it. Scrapple varies even more.

## Why sample.Fire did not come closer

`sample.Fire` was on average 30% below Classic before the change and 38% below with it. It stands still and shoots at the middle of its enemy, so against itself the bullets fly towards each other on one line. In a copy that counted, 33% to 46% of the bullets that ended on Tank Royale hit another bullet, in both builds, and 9% to 26% on Classic. Fewer bullets then hit a robot, and the rounds end sooner because Tank Royale takes energy when nothing is hit. Both are known differences between the engines (`bullets-on-one-line-collide` and `inactivity-counts-hits-only` in the register). Whether two copies that act in step meet this more often has not been shown: the counts do not differ between the builds.

## What remains

- HVilela, Eraser and ButtHead still score much higher than on Classic without an explanation.
- A robot that turns with a queued call, such as `setTurnGunRight(360)`, and waits until nothing is left, finds the turn done one turn earlier than on Classic. No robot is known to act differently from it.
- What a robot gets after it has missed turns was not examined. By reading the code, its `Bullet` stays active for the rest of the round when the Bot API drops the event that ends the bullet. Classic ends the `Bullet` in the turn of the hit, whether or not the robot gets the event.

## Disposition

Corrected in `CH-060`. The queued turns are open in the register.
