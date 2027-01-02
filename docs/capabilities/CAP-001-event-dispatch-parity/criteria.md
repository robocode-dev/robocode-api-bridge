---
id: CRIT-001
type: criteria
status: active
links: [CAP-001]
title: Event dispatch and timing parity — acceptance criteria
ac-prefix: EVT
provenance: inferred
reversal-cost: low
---

# CAP-001 — acceptance criteria

All non-retired criteria here are active against `M-001`. Each names the classic test robot or bridge-owned probe that proves it, because classic's own conformance suite already encodes these expectations and the conformance tier restates them against both engines.

```gherkin
Feature: Event dispatch and timing parity

  @EVT-001 @retired
  Scenario: Events dispatch in classic priority order
    Test-type: Integration
    Given a robot that records the order in which its handlers are entered
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then the recorded order is the same on both engines
    # Retired: the named EventPriorityFilter robot does not record handler order. See IDR-005; successor EVT-015.

  @EVT-002
  Scenario: A blocking call inside a handler does not discard pending same-priority events
    Test-type: Integration
    Given a robot that calls a blocking method from within onScannedRobot
    When the same battle runs on both engines
    Then every scan event the classic run delivered is also delivered under the bridge
    # Proven by BlockingScanConformanceTest with the bridge-owned BlockingScanProbe and sample.Target. Positive evidence requires repeated scan callbacks after the blocking handler; negative evidence requires that neither engine complete without a scan callback. Plan door: M-001.

  @EVT-003 @retired
  Scenario: An interruptible handler is re-entered when a higher-priority event arrives
    Test-type: Integration
    Given a robot that turns its radar from inside onHitWall and marks when it is scanned
    When the same battle runs on both engines
    Then the robot reports being scanned on both engines
    # Retired: no robot in the source tree exercises genuine higher-priority re-entry, and
    # classic's own InteruptibleEvent deliberately uses the SAME priority. See IDR-003.
    # Superseded by EVT-013.

  @EVT-004
  Scenario: A robot's own death reaches its death handler
    Test-type: Integration
    Given a robot that reports from onDeath
    When the robot is destroyed on each engine
    Then the report appears on both engines
    # Proven by the ported BattleWin robot in RoundOutcomeEventsConformanceTest against a locally
    # built matched Tank Royale Bot API and runner pair. AN-009 establishes the original server
    # cause; PDR-002 records why bridge evidence uses this local upstream build. Plan door: M-001.

  @EVT-005
  Scenario: New-turn events arrive at the classic point in the turn
    Test-type: Integration
    Given a robot that records the turn number at each handler entry
    When the same battle runs on both engines
    Then each handler is entered at the same point in the turn on both engines
    # Proven by TurnBoundaryConformanceTest with the bridge-owned TurnBoundaryProbe across multiple turns, and InitialStatusConformanceTest with InitialStatusProbe for the initial time-zero status before run() and no duplicate from the queued first tick. The two tests once tagged EVT-005 proved round/battle completion instead and are now EVT-011; see G-002. Plan door: M-001.

  @EVT-006
  Scenario: Custom events fire and can be removed
    Test-type: Integration
    Given a robot that registers a custom condition, reports when it fires, then removes it
    When the same battle runs on both engines
    Then the firing and the silence after removal match on both engines
    # Proven by CustomEventsConformanceTest with classic's CustomEvents robot for registration and priority delivery, plus the bridge-owned CustomEventRemovalProbe for removal and post-removal silence. Plan door: M-001.

  @EVT-007 @retired
  Scenario: The death of another robot reaches the survivors
    Test-type: Integration
    Given a robot that reports each robot death it observes
    When the same battle runs on both engines
    Then the same deaths are reported in the same order on both engines
    # Retired: Tank Royale has no deterministic seed, so cross-engine death ordering cannot be
    # compared honestly. Superseded by EVT-014; see IDR-004.

  @EVT-014
  Scenario: A survivor receives another robot's death event
    Test-type: Integration
    Given two robots that report from onRobotDeath
    When one robot is destroyed on each engine
    Then a surviving robot reports the other robot's death on both engines
    # Proven by the bridge-owned DeathEventProbe in RobotDeathEventsConformanceTest. Successor
    # to EVT-007; see IDR-004. (single-direction): a battle with a death necessarily has a
    # survivor, so the missing marker is the behavior this criterion detects.

  @EVT-015
  Scenario: A lower-priority scan is suppressed while a higher-priority wall handler is blocked
    Test-type: Integration
    Given a priority probe runs against sample.Target, moves to a wall, and turns its radar from onHitWall
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then neither engine's robot output contains the scan marker
    # Proven by EventPriorityConformanceTest with a bridge-owned probe and sample.Target fixture. The probe first raises scan priority and requires a scan callback inside onHitWall, then lowers scan priority and requires that callback to be absent. Successor to EVT-001; see IDR-005. Plan door: M-001.

  @EVT-008
  Scenario: Skipped turns are reported to the robot
    Test-type: Integration
    Given a robot that deliberately overruns its turn and reports each skipped turn
    When the same battle runs on both engines
    Then skipped turns are reported on both engines
    # Proven by SkippedTurnsConformanceTest with a bounded-overrun bridge-owned probe that reports skipped-turn callbacks on both engines and rejects duplicate delivery. Plan door: M-001.

  @EVT-009
  Scenario: An exception thrown out of a handler is handled as classic handles it
    Test-type: Integration
    Given a robot that throws from inside an event handler
    When the same battle runs on both engines
    Then the robot survives or dies identically, and the exception is reported on both engines
    # Proven by ThrowingConformanceTest with classic's Throwing robot. Both battles complete and report the same NullPointerException signature; IDR-006 records the bridge callback boundary that makes the failure observable. Plan door: M-001.

  @EVT-010
  Scenario: A melee turn delivers every scan event it carries
    Test-type: Integration
    Given a robot that counts the scan events it receives per turn
    And a melee battle at the official melee parameters
    When the same battle runs on both engines
    Then the per-turn scan counts match on both engines
    # Proven by MeleeScanConformanceTest with the bridge-owned MeleeScanProbe at the official melee participant count. Both engines emit per-turn counts, and every count is bounded by the number of opponents in the staged battle. Plan door: M-001.

  @EVT-011
  Scenario: Round and battle completion each reach their handler exactly once
    Test-type: Integration
    Given a robot that reports from onRoundEnded and onBattleEnded
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then both handlers are reported on both engines
    And a round ending is reported exactly once per round the robot saw end
    # Proven by the ported BattleWin robot in RoundOutcomeEventsConformanceTest. Named for what
    # those tests actually assert, after G-002 found them mistagged EVT-005. Plan door: M-001.

  @EVT-012
  Scenario: Winning a round reaches the win handler
    Test-type: Integration
    Given a robot that reports from onWin
    When the robot wins a round on each engine
    Then the report appears on both engines
    # Proven by the ported BattleWin robot in RoundOutcomeEventsConformanceTest. Named for what
    # that test actually asserts, after G-002 found it mistagged EVT-004. Plan door: M-001.

  @EVT-013
  Scenario: An interruptible handler is re-entered for a same-priority event once marked interruptible
    Test-type: Integration
    Given a robot that turns its radar from inside onHitWall, at the same event priority as a scan,
      and has called setInterruptible(true)
    When the same battle runs on both engines
    Then the robot reports being scanned on both engines
    # Proven by the ported InteruptibleEvent robot in InterruptibleEventConformanceTest. Successor
    # to the retired EVT-003; see IDR-003 for why the claim is scoped to same-priority re-entry.

  @EVT-016
  Scenario: Every event's default priority is Classic's
    Test-type: Unit
    Given a robot that has not changed any event priority
    When the bridge sets up its peer
    Then each event class's priority is the default Classic gives it, so a robot hit by a bullet in the turn it hits a wall or another robot handles the hit-by-bullet event last
    # Proven against the peer's priorities for every event class the robot API names. AN-731 found hit-by-bullet and hit-robot swapped. Plan door: M-156.

  @EVT-017
  Scenario: A custom condition is tested once per turn at that turn's time
    Test-type: Unit
    Given a robot with a custom condition
    When the Bot API tests the condition, before or after the bridge has delivered the turn's status, and once or several times in that turn
    Then the robot's condition runs at most once per turn, with getTime() showing that turn
    And a condition that is true in one turn only fires in that turn only
    # AN-731 found a condition true at turn 50 firing again at turn 51, because the Bot API tests conditions on every dispatch while the bridge's clock still showed the previous turn. Plan door: M-156.

  @EVT-018
  Scenario: A bullet's hit callback waits until the firing call has returned the bullet
    Test-type: Unit
    Given a robot that fires with a blocking fire(), during which the Bot API reports the bullet fired and hitting another robot
    When fire() returns
    Then the robot's hit handler has not yet run, so the robot can keep the returned Bullet before its hit is reported, as in Classic
    And the hit is delivered once, at the robot's next execution, carrying that Bullet
    # The register's bridge-firebullet-callback-ordering entry.

  @EVT-019
  Scenario: A late status still arrives, and the time does not wait for it
    Test-type: Unit
    Given a robot that makes blocking calls in an event handler while an older event waits in the queue
    When a turn it has executed into ends, and the status of that turn comes behind the waiting event
    Then getTime() and getOthers() show that turn as soon as the robot goes on
    And the robot gets the status late, with the state and time of its own turn
    And a turn the robot was too slow for gives no status

  @EVT-020
  Scenario: Blocking calls in a handler move the time and give their statuses on both engines
    Test-type: Integration
    Given a robot that makes blocking calls in its scan handler while it scans in every turn
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then the time moves on with every call on both engines
    And the turns give their statuses on both engines, apart from those the robot was too slow for
    # Proven by LateStatusConformanceTest with the bridge-owned LateStatusProbe.

  @EVT-021
  Scenario: A newer scan ends an interruptible scan handler at its blocking call
    Test-type: Integration
    Given a robot that scans in nearly every turn, and that makes blocking calls in its scan handler
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then on both engines a handler that has called setInterruptible(true), or that calls scan(), is interrupted by the newer scan
    And on both engines a handler that has done neither comes to its end
    # Proven by InterruptedScanConformanceTest with the bridge-owned InterruptedScanProbe (AN-742, AN-745).

  @EVT-022
  Scenario: A custom event has the priority of its condition
    Test-type: Unit
    Given a robot with custom conditions of different priorities
    When some of them are true in a turn with other events
    Then the events reach the robot by priority, whatever order the conditions were added in, and an engine event comes before a custom event of the same priority
    And the priority is the one the condition has when it is true, no lower than 0 and no higher than 99
    And while a custom event is handled, only events of higher priority are handled inside it, or one of the same priority if the handler is interruptible
    And setEventPriority for custom events does not change the priority of a condition
    And a condition the robot has added twice gives two events, and each removal takes away one of them

  @EVT-023
  Scenario: Events come in the same order on both engines when a robot changes their priorities
    Test-type: Integration
    Given a robot that changes the priorities of the engine's events and has custom events of several priorities
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then every turn's events come by priority on both engines, in every round
    And a robot that acts in a custom event of the lowest priority sees its enemy meanwhile on both engines
    # Proven by EventOrderConformanceTest with the bridge-owned EventOrderProbe and OwnEventLoopProbe.

  @EVT-024
  Scenario: A robot sets and reads the priority of an event class by Classic's rules
    Test-type: Unit
    Given a robot that calls setEventPriority or getEventPriority
    When it names an event class, with or without the package
    Then the priority of the class changes, kept from 0 to 99 with a message to the robot when it was outside
    And a system event keeps its priority, and an unknown class is reported, without stopping the robot
    And the priority of an event the bridge never sends can be set and read
    And an event the robot has received keeps its priority when the robot calls setPriority on it

  @EVT-025
  Scenario: A robot without energy dies when the round ends with enemies left
    Test-type: Unit
    Given a robot that has run out of energy, or has only a remainder the server counts as none
    When the round ends while the robot is not destroyed and enemies are left
    Then the robot gets onDeath once, and no onWin
    And a robot without energy that is the last one left wins, a destroyed robot gets onDeath once, and a robot with energy gets neither

  @EVT-026
  Scenario: Every robot dies when no robot has energy left
    Test-type: Integration
    Given two robots that never fire
    When the inactivity rule has taken all their energy on classic Robocode and on Tank Royale through the bridge
    Then the robot gets onRoundEnded and then onDeath once, and no onWin
    And it plays the next round, also when its onDeath makes a blocking call
    # Proven by SpentRobotConformanceTest with the bridge-owned SpentRobotProbe against sample.SittingDuck.

  @EVT-027
  Scenario: A robot plays the next round after a blocking call in onRoundEnded
    Test-type: Integration
    Given a robot that turns in onRoundEnded, when Tank Royale has no turn left for it
    When a battle of several rounds runs on both engines
    Then the robot starts and ends every round once on both engines
    # Proven by RoundEndTurnConformanceTest with the bridge-owned RoundEndTurnProbe against sample.SittingDuck.

  @EVT-028
  Scenario: A robot handles its death after the other events of its last turn
    Test-type: Unit
    Given a robot that is destroyed in a turn with other events
    When it handles that turn
    Then it gets onDeath once, after the turn's other events
    And a blocking call in a handler brings onDeath at once
    And a robot that is destroyed while a handler waits still gets the turn's events of a higher priority before its death
    And no other event of the round follows onDeath
    And the robot dies also when it has cleared its events, and finds the death that waits on its event list
    And a robot that is not destroyed does not get onDeath

  @EVT-029
  Scenario: A robot gets its death after the bullet that destroyed it
    Test-type: Integration
    Given a robot that stands still until it is shot down, and that turns in onHitByBullet in every other round
    When a battle of several rounds runs on classic Robocode and on Tank Royale through the bridge
    Then on both engines its last turn begins with the status and ends with the death, in every round
    And it does not go on after the turn it asked for, and no other event follows its death
    And the same holds for a robot that is destroyed in a battle that goes on, while bullets it has fired are still in the air
    # Proven by LastTurnConformanceTest with the bridge-owned LastTurnProbe against sample.Walls and MeleeDeathProbe against copies of itself.

  @EVT-030
  Scenario: A winner that waits for a turn in onWin gets no more events of its last turn
    Test-type: Unit
    Given a robot that wins a round in a turn with other events
    When its onWin makes a blocking call after the round's last turn
    Then the robot gets none of the turn's other events
    And a robot whose onWin makes no blocking call gets them after onWin

  @EVT-031
  Scenario: A robot's code has stopped when it is told that the round or the battle has ended
    Test-type: Unit
    Given a robot that is still at work in its last turn, for no longer than the Bot API waits for its thread
    When the round ends, or the battle
    Then its thread has finished before onRoundEnded or onBattleEnded is called
    And an endless loop in its run() ends at once, also when it catches every error, while the handlers of a robot that calls getEnergy() read the energy it has
    And a robot whose code has already stopped gets each of them once, and is not interrupted in them

  @EVT-032
  Scenario: onRoundEnded does not run beside the robot's other code
    Test-type: Integration
    Given a robot that calculates for a while in the last turn of a round
    When a battle of several rounds runs on classic Robocode and on Tank Royale through the bridge
    Then on both engines its onRoundEnded finds that calculation finished, or not begun
    # Proven by RoundEndOverlapConformanceTest with the bridge-owned RoundEndOverlapProbe against sample.SittingDuck.

  @EVT-033
  Scenario: The bearings of a bullet and a wall that hit a robot follow Classic's rule
    Test-type: Unit
    Given a robot that is hit by a bullet, or hits a wall, while it moves and turns
    When it reads the bearing of the hit, in the handler or from the event lists
    Then the bearing of a bullet is the direction the bullet came from, against the robot's heading before the turn of the hit
    And the bearing of a wall is the direction of that wall, against the heading after that turn
    And in a corner it is the top or the bottom wall when the robot ran into both walls in the turn, and the side wall when it drove along the top or the bottom wall
    And a robot that handles the event in a later turn reads the same bearing

  @EVT-034
  Scenario: A robot is told the same about its hits on both engines
    Test-type: Integration
    Given a robot that drives and turns with blocking calls, runs into all four walls and along the top wall into a corner, fires with fireBullet() and is shot at
    When a battle with the same start positions runs on classic Robocode and on Tank Royale through the bridge
    Then on both engines the bearings of the bullets and the walls follow that rule
    And no hit by one of its own bullets reaches it more than a turn late
    # Proven by HitInformationConformanceTest with the bridge-owned HitInformationProbe against sample.TrackFire. The probe leaves out walls it hits at a slant near a
    # corner, and hits by bullets that it handles late.

  @EVT-035
  Scenario: A robot is told of a hit by a bullet from fireBullet() without waiting for its next shot
    Test-type: Unit
    Given a robot that has fired with a blocking fireBullet() and goes on with other blocking calls
    When the bullet hits another robot in a later turn
    Then the robot is told at once, with the Bullet that fireBullet() returned
    And a hit in the turn of the shot is told before the robot's next turn, whichever blocking call sends it
    And a handler that waits for a turn is not told of it while fireBullet() has not returned, or when the handler's event has a higher priority

  @EVT-036
  Scenario: An event that is two turns old is dropped when a handler has taken a turn
    Test-type: Unit
    Given a robot whose handler takes a turn while other events wait
    When the turn has passed
    Then an event that is two turns old by then does not reach the robot, nor does such a hit by one of its bullets that the bridge has held back
    And a newer event stays, and so do a critical event and a team message of any age
    And a bullet the robot has fired is still the robot's own Bullet when it hits
    And a bullet whose event the bridge drops is then no longer active, and knows its victim if it hit a robot
    And outside a handler, or on another thread than the robot's, the bridge drops nothing and leaves the call to the Bot API

  @EVT-038
  Scenario: A handler gets its turn before another scan interrupts it, on both engines
    Test-type: Integration
    Given a robot that scans in nearly every turn, and whose scan handlers take several turns, call scan(), or take a turn after setInterruptible(true)
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then on both engines no handler begins in the turn in which the one before asked for a turn
    And on both engines the oldest scan the robot gets is one turn old
    # Proven by TurnTimingConformanceTest with the bridge-owned HandlerTurnProbe against sample.SittingDuck.

  @EVT-039
  Scenario: A robot that is scanned or run into is seen from where the robot was in the turn of the event
    Test-type: Unit
    Given a robot that scans or runs into another robot, and then moves and turns
    When it reads the event, in the handler or from the event lists
    Then the bearing and the distance of a scanned robot are seen from the robot's place and heading after the turn of the scan
    And the bearing of a robot it ran into is seen from its place and heading after the turn of the collision
    And a robot that handles the event in a later turn reads the same values

  @EVT-040
  Scenario: A scan that is handled late says the same on both engines
    Test-type: Integration
    Given a robot that drives in a circle near an enemy that stands still, and fires with fire() in a handler that comes before its scans
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then on both engines every scan puts the enemy where it stands, seen from where the robot was in the turn of the scan
    And on both engines some of those scans are handled a turn late
    # Proven by LateScanConformanceTest with the bridge-owned LateScanProbe against sample.SittingDuck.
```
