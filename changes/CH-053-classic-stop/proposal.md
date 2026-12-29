---
id: CH-053
type: change
status: open
links: [P-001, CAP-008, ARCH-002]
title: Stop and resume a robot as Classic does
---

On Classic, a robot that has called `stop()` can still move and turn. On the bridge it cannot: the Bot API ignores its orders until it calls `resume()`. Some robots therefore stand still for whole battles. No milestone names this change. It serves the parity campaign, and the maintainer approved it on 2026-12-29.

## What was found

The robots `EdgeStalker` and `Oddball` scored nothing on Tank Royale. `EdgeStalker` calls `stop(true)` and then turns until it points north. The turn never happened, so it waited for the rest of the battle. With a trial of Classic's rule it went from -100% to -3% of its Classic score, `Oddball` from -100% to -21% and `DizzyA` from -70% to -7%, in one battle each.

## The rule

Classic's `StandardRobotProxy` has no stopped state that holds a robot back:

- `stop()` saves what is left of the robot's orders and sets them to 0. The robot is then marked as stopped.
- A second `stop()` saves nothing, unless it is told to overwrite. It still sets the orders to 0.
- `resume()` brings the saved orders back if the robot is marked as stopped, in place of any given since.
- An order given while the robot is stopped is carried out.
- Each round starts with the robot marked as stopped. The first `stop()` of a round therefore saves nothing unless told to overwrite, and a `resume()` before it brings back what was saved last, also from an earlier round.

The bridge does this itself, with the orders the Bot API already has, and no longer uses the Bot API's own stop.

## How it is checked

- Unit tests of each rule above, which fail on today's code.
- A robot on both engines that stops, moves and turns while stopped, and resumes.
- The robots named above, again.

## What could go wrong

- **Assumption most likely to fail:** that no robot does better today because it stands still after `stop()`. Its result would then move towards the one it has on Classic.
- **Alternative:** change the Bot API's stop. Its rule is documented and right for Tank Royale's own bots, so the bridge follows Classic instead.
