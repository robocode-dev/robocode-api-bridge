---
id: CH-059
type: change
status: open
title: Tell a robot correctly where a bullet and a wall hit it, and of its own hits in time
links: [G-001, CAP-001, AN-754]
---

# CH-059: Tell a robot correctly where a bullet and a wall hit it, and of its own hits in time

## Why

Battles in which both engines give the robots the same start positions show the first turn where a robot does something else on the bridge (`AN-754`). Three differences are wrong information from the bridge, and each of them makes robots turn or move another way than on Classic:

- `HitByBulletEvent.getBearing()` is the direction to the place where the bullet is. Classic gives the direction the bullet came from, against the heading the robot had before the turn. The two agree only when the bullet flies through the middle of the robot. Robots turn by this number to get out of the way, as `sample.MyFirstRobot` does.
- `HitWallEvent.getBearing()` has no meaning at the top and bottom walls, because the bridge gives degrees to a method that takes radians. At a side wall near a corner it can point at the wrong wall.
- After `fire()` or `fireBullet()`, the bridge tells the robot of that bullet's hit only when the robot calls `fire()`, `fireBullet()` or `execute()` again. A robot that drives or turns with blocking calls meanwhile hears of it tens of turns late.

## What

- Both bearings follow Classic's rule, in the handlers and in the event lists.
- A hit is told in the turn it happens in. Only a hit in the same turn as the shot waits for the next turn, as EVT-018 already says.
- EVT-033, EVT-034 and EVT-035 in CAP-001 say so, with unit tests and a test on both engines.
- The register and the changelog name the three differences as corrected.

The change is plan-less: it follows from the gaps found in `AN-754`.

## What stays as it is

- `AN-754` also found four differences in how many turns a call takes and which old events a robot gets. They change the timing of almost every robot, so they are a change of their own.
- Tank Royale's own rules stay: the penalty for inactivity, damage at walls for every bot, and a bot's round outline.
