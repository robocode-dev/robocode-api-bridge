---
id: AN-748
type: analysis
status: active
links: [CAP-008, ROUTE-024, ROUTE-017]
carried-by: [REG-001]
title: Classic counts a shot at once, and the bridge counted it a turn later
provenance: inferred
reversal-cost: low
---

# A shot counts at once

## Finding and consumer

In Classic `getEnergy()` falls and `getGunHeat()` rises as soon as the robot calls `setFire`, and a second shot in the same turn returns null. On the bridge both kept the numbers from the start of the turn, and the second shot replaced the first. The bridge now does as Classic does. The consumer is the deviation register, which gains a closed entry.

## The cause

Classic's `BasicRobotProxy` adds up what the turn's shots cost in `firedEnergy` and `firedHeat`, and sets both to 0 when the robot has executed. The Bot API's getters show the turn's tick and do not change until the next one. Its `setFire` checks the gun heat of that tick, so it accepts a second shot, and only the last one is sent.

## The two engines

`CommandEffectProbe` reads the energy and the gun heat right after each shot, and fires again in the same turn. With the repair it prints the same lines on Classic and on the bridge, both with the published 1.7.0 runner and 1.5.0 Bot API and with builds of Tank Royale's main branch.

## What it does to scores

Eleven one-on-one robots with a large difference in score were measured on 2026-12-30 with two builds of the bridge that differ only in this rule. They ran on the maintainer's Windows 11 machine, with Classic 1.11.1 on Java 17 and a build of Tank Royale's main branch. The bridge had the first form of the rule, which forgot the shot when the robot entered the next turn. The final form also counts a shot that reaches the server a turn late, which a robot on time never meets. Each robot fought a copy of itself once per build. The figures are the difference from Classic's score.

| Robot | Before | With the rule |
|---|---|---|
| Legend.Qetro 1.6 | +133% | +114% |
| blir.nano.Cabbage R1.0.1 | +31% | +40% |
| jrm.Test0 1.0 | -96% | -98% |
| logiblocs.Fire 1.0 | -37% | -49% |
| reeder.caden.Grover 1.0 | +5% | -18% |
| slugzilla.ButtHead 2.0 | +46% | +49% |
| slugzilla.SNGLinear 1.0 | +41% | +5% |
| stelo.MirrorNano 1.4 | +40% | +57% |
| traker.Eraser 1 | +126% | +87% |

The other two, `com.sociesc.T1000` and `slugzilla.OscillateLinear`, score close to nothing on Classic, so a percentage says nothing about them. One battle per build cannot tell these changes from the usual spread. The rule therefore explains none of the large differences, and their causes are still unknown.
