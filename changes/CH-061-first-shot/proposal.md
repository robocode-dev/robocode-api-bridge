---
id: CH-061
type: change
status: open
title: Let the first shot of a round come in the same turn as in Classic
links: [G-001, CAP-008, AN-756]
---

# CH-061: Let the first shot of a round come in the same turn as in Classic

## Why

A gun starts a round with a heat of 3 and cannot fire before it has cooled to 0. Classic shows a robot the 3 in the first turn and cools the gun after it. Tank Royale has cooled the gun once before the robot sees it, so the robot reads 2.9, and its gun is ready one turn earlier. Every robot can therefore fire its first shot of every round a turn too early, and two robots that followed each other turn by turn until then part (`AN-756`).

## What

- A robot reads the gun heat of Classic until the gun is ready for the first time in a round, from `getGunHeat()` and from its status (ROUTE-029).
- The bridge refuses a shot while that heat is above 0, so the first shot comes in the same turn as in Classic (ROUTE-028 on both engines, ROUTE-029 in unit tests).
- The design of `CAP-002` names the cases in which the bridge works out a value itself, the gun heat among them.
- `AN-756` has the turns, the scores, and the cause of `Eraser`'s score gap, which is not in the bridge.

The change is plan-less: it follows from the score gaps that `AN-755` left without an explanation.

## What stays as it is

- The turns from one shot to the next, which already are the same (ROUTE-019).
- Tank Royale's own rule. The bridge works with a server that starts a round with a heat of 3, too.
