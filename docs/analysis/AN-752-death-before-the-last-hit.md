---
id: AN-752
type: analysis
status: active
links: [CAP-001, EVT-028, EVT-029, EVT-030]
carried-by: [REG-001]
title: A robot's death came before the bullet that destroyed it, so Booring failed and robots that learn missed their last hit
provenance: inferred
reversal-cost: low
---

# The order of events in a robot's last turn

## Finding and consumer

On the bridge a robot got `onDeath` before every other event of the turn it was destroyed in, at every death. On Classic it comes after them. The consumers are the bridge's event handling and the deviation register, which knew the difference as `win-or-death-before-final-status` but knew of no robot that failed from it.

## Conditions

The measurements ran on 2026-12-30 on the maintainer's Windows 11 machine with the published Tank Royale runner 1.7.0 and Bot API 1.5.0, and Classic 1.14.0. Each robot met itself in 35 rounds on an 800 by 600 battlefield, with four battles at a time. The bridge before the change was `f493380`. A temporary trace in the bridge wrote each handler with its round and turn.

## What each engine does

`LastTurnProbe` stands still until `sample.Walls` has shot it down, and writes the events of its last turn. In each of six rounds it wrote `status,hit,death` on Classic. On the bridge it wrote only `death` before the change, because the status and the hit came later, and `status,hit,death` with the change.

A win comes before the turn's status on both engines. `AN-731` says that a win comes last on Classic, which this probe did not confirm: Classic's `WinEvent` has priority 100 and its `StatusEvent` 99.

The Bot API's `EventQueue` sorts critical events first, and by priority only after that. Classic's `EventQueue` sorts by time and priority, and uses the critical mark only to keep an event that is old.

If a destroyed robot makes a blocking call in a handler, Classic's `RobotPeer.executeImpl` throws a `DeathException`. The remaining events are then dropped, and only `onDeath` follows.

A robot can also be destroyed while one of its handlers waits for a turn, for example in `onScannedRobot`. The Bot API then hands over only events with a higher priority than that handler. Its own death stood first with the lowest priority of all, so nothing behind it came through and the robot never learned of the hit. The unit test for this case failed until the bridge gave that event a priority above every handler.

## The two faults in Booring

`jw.Booring` forgets its target when a round has ended for it, in `onDeath` and in `onWin`. Its `onHitByBullet` needs the target.

1. When it was destroyed, the hit came after `onDeath`, and it failed with a `NullPointerException`.
2. When it won in the turn it was hit, it failed too. Its `onWin` is a dance without end. On Classic it dances until the robots are stopped, after about 120 turns, and never gets the hit. On Tank Royale the first call in the dance ends at once, and the Bot API went on with the hit.

## Effect on robots

Booring had no score on the bridge, because the harness stops a battle when a robot fails in a way it does not on Classic. With both corrections it had a score in each of three measurements, from -6% to -4%.

`simonton.beta.LifelongObsession` still fails, and so does `gre.svman4.Morfeas` in some battles. Morfeas clears a list in `onRoundEnded`, which the bridge calls on another thread while the robot still goes through that list (`round-end-handlers-on-network-thread`). LifelongObsession has not been explained. `dam.MogBot` and `xiongan.Xiongan` fail on reading their own data files, on Classic too.

No other robot with a large difference moved by more than its score varies from battle to battle. A robot that saves its data in `onDeath` now also has its last hit, but no measurement here shows what that is worth.

## What remains

A robot whose dance would have ended by itself within a turn or two gets the other events of the turn on Classic. On the bridge the call ends the handler, and the events are dropped. It has the same cause as `round-end-handler-has-no-more-turns`.

A bullet that a destroyed robot fired can still hit something later in the round. Tank Royale tells the robot so, and Classic does not. The bridge now keeps such events from the robot.

When a robot is destroyed, the Bot API stops its thread. In a battle with eight copies of a robot that shoots all the time, every one of 84 deaths on the bridge still came at once and on the robot's own thread, with the status, the hit and the death in that order and nothing after them, as on Classic. If the thread stops before it has handed the turn over, the Bot API hands it over when the round ends. A hit that is more than two turns old by then is lost, and the robot gets `onDeath` without it. That did not happen here, so it is known only from the code.

## Disposition

Fixed in the bridge. Tank Royale's Bot APIs put a death first in all four languages, and their shared tests require it. Whether a Tank Royale bot should also learn of its last hit before its death is a question for Tank Royale.
