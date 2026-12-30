---
id: AN-751
type: analysis
status: active
links: [CAP-001, EVT-025, EVT-026, EVT-027]
carried-by: [REG-001]
title: Robots that had all run out of energy were not told that they died, so WhiteFang never began to fight
provenance: inferred
reversal-cost: low
---

# Rounds that end because no robot has energy left

## Finding and consumer

When every robot has run out of energy and no bullet flies, Classic destroys them all and each gets `onDeath`. Tank Royale ends the round at once without destroying anyone, so on the bridge a robot was only told that the round had ended. The consumers are the bridge's handling of the end of a round and the deviation register.

## Conditions

The measurements ran on 2026-12-30 on the maintainer's Windows 11 machine with the published Tank Royale runner 1.7.0 and Bot API 1.5.0, and Classic 1.14.0. Each robot met itself in 35 rounds on an 800 by 600 battlefield. The bridge before the change was `1a2043d`.

## Classic's rule

After too many inactive turns, Classic's `RobotPeer.zap` takes energy from every robot, and it destroys a robot that has none left at the next turn. A robot destroyed so gets a `DeathEvent`, and only a living robot gets a `WinEvent`. The robot handles its death after `onRoundEnded`.

Tank Royale's `TurnProcessor.isRoundOver` ends the round when no bot has energy and no bullet flies. The bot with the highest score wins it, if any bot has scored.

## Effect on robots

`dsekercioglu.mega.WhiteFang` begins by only shooting down its enemy's bullets. Against itself nobody fires, so both stand until their energy is gone. Its `onDeath` turns that play off, and from then on it fights. On the bridge it stood still in every round and scored 0.

| Robot | Before | After |
|---|---|---|
| WhiteFang | -100% | -2% |

The change only matters to robots that act on their own death, or on a win, in such a round.

## Blocking calls after the last turn

The bridge calls `onDeath` right after `onRoundEnded`, on the Bot API's own thread. There the Bot API ends a blocking call with an error. In the published Bot API 1.5.0 nothing catches that error around `onRoundEnded`, and it then reaches the connection to the server, which stops delivering messages to the bot. The bridge therefore keeps the error to itself. The probe turns in `onDeath` and still plays the next round.

The same fault already hit robots with a blocking call in `onRoundEnded`. `RoundEndTurnProbe` shoots down `sample.SittingDuck` and turns when a round has ended. In four rounds it scored 720 on Classic. The bridge before the change scored 180, because the robot was cut off after the first round, and the bridge with the change scored 720. The change therefore covers both handlers.

## What remains

Classic lets the robots that are alive go on for about 120 turns after a round (`Battle.shutdownTurn`), so a robot that has won can turn in `onRoundEnded` and then finish the handler. The probe did so in each of the four rounds. On the bridge the handler ends at the call in every round. A destroyed robot's handler ends there on Classic too.

Tank Royale 1.7.0 and earlier can also end a round with teams while a teammate still has energy. A member without energy then gets `onDeath`, although the team would fight on in Classic. The early end is a fault in Tank Royale, corrected for 1.8.0.

The Bot API queues the message that a round is won just before the bridge sees the tick it came with. A robot that catches up in exactly that moment could still get `onWin`.

The first round of the probe's battle on Classic shows neither the end of the round nor the death in the robot's console. The later rounds do. The cause was not examined.

`bvh.hdr.Hodur` scores about three quarters less on the bridge for another reason. It is blind and mostly fires at random. On Classic the energy its shots cost counts as activity, so its rounds last up to about 4900 turns, and on Tank Royale only a hit counts, so they end after about 1500. That is the registered difference `inactivity-counts-hits-only`.

## Disposition

Fixed in the bridge. Tank Royale could have destroyed the bots instead, but its own robots know the round's end from the event for it.
