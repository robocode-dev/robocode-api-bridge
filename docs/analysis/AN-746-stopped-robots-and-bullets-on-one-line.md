---
id: AN-746
type: analysis
status: active
links: [CAP-008, ROUTE-021, ROUTE-022, CAP-007, ARCH-002]
carried-by: [REG-001]
title: The Bot API ignores a stopped robot's orders, which Classic carries out, and Tank Royale lets bullets on exactly the same line collide, which Classic does not
provenance: inferred
reversal-cost: low
---

# Stopped robots, and bullets on one line

## Finding and consumer

Two differences explain several of the largest score gaps in the LiteRumble sweep. A robot that had called `stop()` stood still on the bridge until it called `resume()`, while Classic goes on carrying out its orders. The bridge now follows Classic. The other difference is in Tank Royale's server: two bullets that meet on exactly the same line collide there and pass through each other on Classic. That one remains. The consumer is the deviation register, which gains a closed entry for the first and an open entry for the second.

## Conditions

The battles ran on 2026-12-29 on the maintainer's Windows 11 machine, with Classic 1.11.1 on Java 17 and local builds of Tank Royale's main branch and of the bridge's adaptation to it. Each robot fought a copy of itself. The numbers are from one battle per arm on each engine, so they show large gaps closing and not how small the remaining ones are.

## Stopping

Classic's `StandardRobotProxy` keeps no state that holds a robot back. `stop()` saves what is left of the robot's orders and sets them to 0, and `resume()` puts them back. An order given in between is carried out. The Bot API's `setStop()` instead makes every order wait for `resume()`.

`EdgeStalker` calls `stop(true)` and then turns until it points north. On the bridge the turn never came, so it waited for the rest of the battle.

| Robot | Before | With Classic's rule |
|---|---|---|
| EdgeStalker | -100% | -3% |
| Oddball | -100% | -21% |
| DizzyA | -70% | -7% |
| Corners | -54% | -52% |

A search of the one-on-one robots' classes found the stop calls in 89 of 1126 and the resume calls in 12.

A round starts with the robot marked as stopped, and what was saved is kept between rounds. The first `stop()` of a round therefore saves nothing unless it overwrites, and the `resume()` after it brings back what an earlier round saved last. `StopProbe` shows this on both engines: it goes on with nothing in the first round and with the saved move in later ones.

## Bullets on one line

`Corners` drives to a corner and shoots along the walls. When it meets a copy of itself, both can shoot along the same wall, so their bullets travel towards each other on one line.

Classic's `BulletPeer.intersect` divides by a number that is 0 for parallel lines. The quotients are then not numbers between 0 and 1, and the bullets pass through each other. Tank Royale's `isLineIntersectingLine` has a case for parallel lines and reports that lines on top of each other meet, so the bullets destroy each other before they reach a robot.

A trial server without that case changed Corners from -54% to +1%, with 12307 points on Classic and 12221 on Tank Royale in the comparison. The bullets' line is therefore the cause of its gap. `Eraser`, which scores too much on Tank Royale, did not come closer with the same trial, so its cause is another.

The situation needs two robots that shoot at each other along exactly the same line, which mostly means along a wall at the same distance from it. Bullets that miss that line by the smallest amount follow the same rule on both engines. Corners has not been measured against other opponents.

## Disposition

The maintainer has decided that Tank Royale keeps its own rule here, because Classic's result comes from a division by zero and not from a wish. The bridge cannot change it, since the server decides which bullets meet.
