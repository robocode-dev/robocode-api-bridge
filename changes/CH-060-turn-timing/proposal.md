---
id: CH-060
type: change
status: open
title: Let blocking calls take as many turns as in Classic, and drop events that are two turns old
links: [G-001, CAP-001, CAP-008, AN-754, AN-755]
---

# CH-060: Let blocking calls take as many turns as in Classic, and drop events that are two turns old

## Why

`AN-754` found four differences in timing that make robots act differently on the bridge:

- A blocking `ahead()` or `back()` from standstill takes one turn more than on Classic, because the bridge also waits for the speed to be 0.
- Some large blocking turns, such as `turnGunRight(360)`, take one turn less. Classic counts in radians, and its rounding leaves a remainder that costs a turn.
- `scan()`, or any blocking call after `setInterruptible(true)`, can let an older scan interrupt the handler before the robot has taken its turn. Classic always takes the turn first.
- A robot still gets events that are two turns old. Classic drops them.

## What

- Blocking calls take as many turns as on Classic (ROUTE-026 on both engines, ROUTE-027 in unit tests).
- A blocking call in a handler first takes its turn, and only then can an event interrupt the handler (EVT-038).
- An event that waits while handlers take turns is dropped when it is two turns old, unless it is critical (EVT-036, EVT-038). That also holds for a bullet hit the bridge has held back.
- The bridge takes in the Bot API's reports of the robot's fired bullets before a handler's turn, so that they are not dropped with the old events, and ends a bullet even when its event is dropped (EVT-036).
- The decision to route events through the Bot API's queue (`IDR-001`) gets a named exception for the turns handlers take, and names the older one for hits of a bullet that `fireBullet()` has not returned yet. Accepting this change approves both.
- The register and the changelog name the differences as corrected, and `AN-755` has the scores.

The change is plan-less: it follows from `AN-754`.

## What stays as it is

- The rules for the age of team messages, which the bridge looks after itself.
- What a robot gets after it has missed turns, which the register holds as `stalled-robot-keeps-outdated-events`.
- A robot that turns with `setTurnGunRight(360)` and waits until nothing is left still finds the turn done one turn earlier than on Classic.
