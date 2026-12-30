---
id: AN-747
type: analysis
status: active
links: [CAP-006, CAP-008, ROUTE-009, TEAM-002]
carried-by: [REG-001]
title: Classic counts a robot as its own teammate, and the bridge did not
provenance: inferred
reversal-cost: low
---

# A robot is its own teammate

## Finding and consumer

`isTeammate` answers true in Classic when a robot asks about its own name, whether it has a team or not. The bridge answered false. `cb.fire.Firestarter` keeps itself on its list of robots and sorts that list with `isTeammate`, so on the bridge it was its own enemy and often aimed at the place where it had just been. The bridge now answers as Classic does. The consumer is the deviation register, which gains a closed entry.

## Conditions

The battles ran on 2026-12-29 on the maintainer's Windows 11 machine while a robot sweep ran beside them, with Classic 1.11.1 on Java 17, the Tank Royale 1.7.0 runner and the 1.5.0 Bot API. Each entry fought a copy of itself for five rounds. The two arms differ only in the bridge, built from the same source with and without the fix. There is one battle per arm on each engine, so the numbers show a large gap closing and not how small the remaining one is.

## The cause

Classic's `TeamRobotProxy.isTeammate` compares the name with the robot's own before it looks at the teammates. The bridge looked the name up among the teammates only, and `getTeammates()` leaves the robot itself out on both engines.

A subclass of the unchanged Firestarter wrote down its position and its gun every turn. On Tank Royale both robots drove backwards in a straight line and pointed their guns at the place they came from, wherever the opponent was.

| Entry | Before | With Classic's answer |
|---|---|---|
| FirestarterTeam | -42.5% | -0.6% |
| Firestarter alone | -81.2% | +10.0% |

The members' own statistics agree. Over the whole battle on Tank Royale they hit with 6 to 7 percent of their bullets before and with 16 to 21 percent after, against about 14 to 17 percent on Classic. The share that hit teammates fell from between 8 and 18 percent to between 2 and 5.

## What it was not

A measuring team found no difference in names, scans, message order, bullet data or deaths, because it never asked about its own name. Hiding the opponents' names on Classic, as Tank Royale does, changed nothing for Firestarter there.

## Reach

A search of the LiteRumble robots' classes found the call in 40 of 382 melee robots, 55 of 1126 one-on-one robots and 37 of 44 teams. Only a robot that asks about its own name is affected, and the search does not show which ones do. The robots that score far too much on Tank Royale, such as `Eraser`, do not call it, so their cause is another.
