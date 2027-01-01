---
id: AN-754
type: analysis
status: active
links: [CAP-001, EVT-033, EVT-034, EVT-035]
carried-by: [REG-001]
title: Seven faults in the bridge and two rules of Tank Royale made robots with large score gaps act differently from Classic
provenance: inferred
reversal-cost: low
---

# What makes the scores of some robots so different

## Finding and consumer

Eleven robots from the LiteRumble collection whose scores differ most were compared turn by turn. Three times the bridge told the robot something wrong, and four times a call or an event had another timing than on Classic. Two of Tank Royale's own rules explain much of the rest for some robots. HVilela, Eraser and ButtHead remain unexplained, and so does part of the difference of GangBang and Prototype. The consumers are the bridge's event handling, the deviation register, and the change that is to correct the timing.

## Conditions

The measurements ran on 2027-01-01 on the maintainer's Windows 11 machine, which other programs used at the same time. They used Classic 1.14.0, a Tank Royale runner built from its main branch at `3cbe2e39d`, Bot API 1.8.0 and the bridge at `b7cafc7`. In the score measurements each robot met itself in 35 rounds on an 800 by 600 battlefield, with four battles at a time.

## Method

Scores say that two engines differ, not where. A robot was therefore given the same random start positions on both engines, for one round at a time, and wrote its position, heading, energy and events every turn. The first line that differs is where to look. This found one cause at a time: the next one shows only when the one before it has been corrected, so each correction was tried in a trial build of the bridge before the search went on.

## What the bridge told wrongly

1. `HitByBulletEvent.getBearing()` was the direction to the place where the bullet was. Classic gives the direction the bullet came from, and takes it against the heading the robot had before the turn, because it moves the bullets before the robots. In 39 hits on a turning robot on Classic, the bearing matched the heading of the turn before without error, and was up to 10 degrees from the current one.
2. `HitWallEvent.getBearing()` had no meaning at the top and bottom walls, because a method that takes radians was given degrees. At a side wall near a corner it could point at the wrong wall.
3. After a blocking `fireBullet()`, the bridge held that bullet's hit back until the robot fired or called `execute()` again. A robot that meanwhile drove and turned with blocking calls was told up to 13 turns late in the test's battle. `Robot.fire()` is not affected, because it returns no bullet.

## What had another timing

4. A blocking `ahead()` or `back()` from standstill takes one turn more on the bridge, which also waits for the speed to be zero. Classic waits only for the distance. Without the extra wait, 20 different distances took the same number of turns on both engines.
5. `scan()` in a scan handler takes a turn on Classic before an older scan that waits can interrupt the handler. Through the bridge the waiting scan can interrupt first, and the call then takes no turn.
6. Classic drops an event that is two turns old, unless it is critical. The Bot API keeps it for that turn.
7. `turnGunRight(360)`, and turns of the body by 130 degrees or more in steps of ten, take one turn more on Classic. It counts what is left in radians, and the rounding leaves a remainder that costs a turn.

## Tank Royale's rules

- Tank Royale takes energy when nothing has been hit for 450 turns, and Classic only when the robots have not spent energy for as long. On an experimental server with Classic's rule, and all the corrections above, DOne came within 5% of Classic in the one battle it had, and A1176183 from about -45% to between -25% and -22%. The maintainer has decided that Tank Royale keeps its rule.
- Tank Royale takes energy at walls from every bot. Classic spares the robots that do not extend `AdvancedRobot`. An experimental server without that damage changed the scores by little.
- Two robots that shoot at each other's middle fire bullets on the same line. Tank Royale lets them collide. On Classic 1.14.0 most of them pass when the line is slanted, because of rounding.
- A bot is round on Tank Royale and square on Classic. A bullet can therefore hit a turn earlier or later.

## Scores

The differences are in percent of Classic's score. Each column has two battles, and a robot's score varies a lot from battle to battle. The trial build had every correction except the one for walls.

| Robot | Bridge before | Trial build |
|---|---|---|
| `davv.DOne` | -47, -42 | -37, -55 |
| `mwj.A1176183` | -43, -44 | -43, -34 |
| `lw.LuthersTest` | -31, -30 | -22, -21 |
| `nexus.Prototype` | -31, -32 | -20, -21 |
| `hvilela.HVilela` | +65, +60 | +68, +68 |
| `slugzilla.ButtHead` | +184, +82 | +66, +88 |
| `traker.Eraser` | +109, +96 | +88, +116 |
| `dvogon.GangBang` | +77, +69 | +58, +43 |
| `uccc.Scrapple` | +326, +261 | +206, -19 |
| `Legend.Qetro` | +75, +6 | +36, -3 |
| `logiblocs.Fire` | -20, +4 | +8, -31 |
| `sadoner.killer`, for comparison | -8, +5 | -7, -10 |

Prototype, LuthersTest and GangBang come closer to Classic in both battles. Scrapple, Qetro, Fire and ButtHead vary too much for two battles to say anything.

With only the three pieces of wrong information corrected, measured side by side with the bridge before, two battles each:

| Robot | Bridge before | Only the information corrected |
|---|---|---|
| `davv.DOne` | -44, -50 | -45, -46 |
| `mwj.A1176183` | -33, -43 | -32, -46 |
| `lw.LuthersTest` | -32, -41 | -19, -30 |
| `nexus.Prototype` | -22, -25 | -17, -27 |
| `hvilela.HVilela` | +59, +75 | +52, +56 |
| `slugzilla.ButtHead` | +131, +52 | +103, +120 |
| `traker.Eraser` | +105, +105 | +131, +85 |
| `dvogon.GangBang` | +109, +125 | +60, +85 |
| `sadoner.killer`, for comparison | -1, -4 | -12, -3 |

GangBang, LuthersTest and HVilela were closer in both battles than in either battle before. The ranges of several robots are wide enough that two battles do not prove an improvement, and no robot clearly became worse.

## A test that fails now and then

`ObserverConformanceTest` compares two sample robots event by event, and it failed in 6 of 35 runs with the corrections and in 1 of 44 without them, with the same kind of difference: the robot missed a turn or two and was told of it at another time than Classic tells it. The robots of that test use none of the corrected code. In a direct count, with both builds running at the same time, neither missed a turn in about 400,000 turns each. The failures therefore most likely come from pauses of the busy machine and not from the corrections. What the bridge tells after such a pause is a difference of its own, and it has not been examined here.

## What remains

HVilela, Eraser and ButtHead score much higher than on Classic, and nothing found here explains it. Part of GangBang's and Prototype's difference also remains.

On the experimental servers four battles ended with the message that the battle was aborted. The cause was not examined.

## Disposition

The three pieces of wrong information are corrected in `CH-059`. The four timing faults are open in the register until a change of their own corrects them. Tank Royale's rules stay as they are, and the register holds them.
