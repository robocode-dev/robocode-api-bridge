---
id: CH-062
type: change
status: open
title: See a scanned robot from where the robot was in the turn of the scan
links: [G-001, CAP-001, AN-757]
---

# CH-062: See a scanned robot from where the robot was in the turn of the scan

## Why

A `ScannedRobotEvent` tells a bearing and a distance, both seen from the robot that scanned. A robot can handle the event a turn or more late, for example when it calls `fire()` in another handler first. Classic has worked out the numbers in the turn of the scan. The bridge works them out when the robot is about to get the event, from the place and the heading the robot has by then, so the numbers are mixed from two turns. `HitRobotEvent` has the same fault in its bearing. The bridge already does this right for bullets and walls (EVT-033).

`hvilela.HVilela` calls `fire()` in a handler that comes before its scans, so every shot gives it a late scan. Two copies followed Classic turn by turn until the first shot, and parted there (`AN-757`).

## What

- The bearing and the distance of a scanned robot, and the bearing of a robot that was run into, are seen from where the robot was in the turn of the event, in the handlers and in the event lists (EVT-039 in unit tests, EVT-040 for scans on both engines).
- `AN-757` has the turns and the scores, and what is left of HVilela's gap.

The change is plan-less: it follows from the score gap that `AN-756` left without an explanation.

## What stays as it is

- When an event reaches the robot, and which events it gets.
- The bearings of bullets and walls.
