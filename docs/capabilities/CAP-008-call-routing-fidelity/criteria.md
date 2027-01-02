---
id: CRIT-008
type: criteria
status: active
links: [CAP-008]
title: Bot API call-routing fidelity — acceptance criteria
ac-prefix: ROUTE
provenance: inferred
reversal-cost: low
---

# CAP-008 — acceptance criteria

Proven by unit tests driving the peer against a recording fake, with no engine present, except `ROUTE-017`, `ROUTE-019`, `ROUTE-022`, `ROUTE-026` and `ROUTE-028`, which run a robot on both engines. Each test carries its criterion, proof type, and direction in its own name.

```gherkin
Feature: Bot API call-routing fidelity

  @ROUTE-001
  Scenario: Movement and turning reach their own Bot API calls
    Test-type: Unit
    Given a robot that moves or turns a component
    When the call is routed
    Then it reaches the Bot API method for that component, in degrees, with the direction preserved
    And it does not reach any other component's call

  @ROUTE-002 @retired
  Scenario: Firing routes with its power unchanged
    Test-type: Unit
    Given a robot that fires
    When the call is routed
    Then the Bot API receives the same power
    And no movement or turning call is made

  @ROUTE-014
  Scenario: Firing follows Classic's limits on power and energy
    Test-type: Unit
    Given a robot that fires
    When the call is routed
    Then the Bot API receives the power limited to 0.1 to 3
    And a robot with less energy than that fires with the energy it has left
    And a robot with too little energy for Tank Royale's smallest shot does not fire
    And the firing call makes no movement or turning call
    And once the energy has run out, every move and turn the robot had left is cancelled and its blocking calls return

  @ROUTE-024
  Scenario: A shot counts at once, as in Classic
    Test-type: Unit
    Given a robot that has fired in its present turn
    When it reads its energy or gun heat, or fires again, before the turn is sent
    Then its energy is lower by the power of the shot, and its gun heat is higher by the heat of the shot
    And the second shot is refused and the first one stays as it was
    And once the server has fired the shot, the robot's handlers, custom conditions and run() read the server's numbers alone
    And a turn that ends before the shot has reached the server does not give the energy back
    And the status of the turn keeps the numbers the turn began with

  @ROUTE-003
  Scenario: Each colour reaches its own Bot API setter
    Test-type: Unit
    Given a robot that sets one of its colours
    When the call is routed
    Then that colour's Bot API setter receives it, including where the two engines name the part differently
    And no other colour is set

  @ROUTE-004
  Scenario: State getters read the matching Bot API value in the Robocode frame
    Test-type: Unit
    Given a Bot API state
    When a robot reads its own position, energy, headings, or remaining amounts
    Then each value comes from the corresponding Bot API value, converted into Robocode's frame
    And no getter returns a neighbouring component's value

  @ROUTE-005 @retired
  Scenario: Stopping, resuming, and the independence flags route individually
    Test-type: Unit
    Given a robot that stops, resumes, or sets one independence flag
    When the call is routed
    Then it reaches that call alone, carrying its argument rather than an assumed value
    And an unsupported variant is refused rather than silently downgraded

  @ROUTE-013 @retired
  Scenario: Stopping, resuming, overwrite, and independence flags route individually
    Test-type: Unit
    Given a robot that stops with an overwrite flag, resumes, or sets one independence flag
    When the call is routed
    Then it reaches the matching Bot API call alone, carrying its argument rather than an assumed value
    And stop(overwrite) reaches IBot.stop(overwrite) with the boolean preserved

  @ROUTE-015 @retired
  Scenario: Stopping, resuming and the independence flags take effect as in Classic
    Test-type: Unit
    Given a robot that stops with an overwrite flag, resumes, or sets one independence flag
    When the call is routed
    Then it reaches the matching Bot API call, carrying its argument rather than an assumed value
    And the radar's independence of the gun also decides its independence of the body, until the robot sets that flag itself
    And no other independence flag changes

  @ROUTE-018
  Scenario: A radar that follows an independent gun turns against the body, as in Classic
    Test-type: Unit
    Given a robot whose gun and radar are independent of the body, while the radar follows the gun
    When a turn in which the body turns is sent
    Then the body's turn is taken once from the turn the radar has left
    And no other combination of the flags takes anything from the radar

  @ROUTE-023
  Scenario: The independence flags take effect as in Classic
    Test-type: Unit
    Given a robot that sets or reads one independence flag, or turns its radar
    When the call is routed
    Then it reaches the matching Bot API call, carrying its argument rather than an assumed value
    And the radar's independence of the gun also decides its independence of the body, until the robot sets that flag itself
    And no other independence flag changes

  @ROUTE-021
  Scenario: Stopping and resuming replace the robot's orders as in Classic
    Test-type: Unit
    Given a robot that stops, with or without overwriting, and resumes
    When the calls are routed
    Then stopping saves what is left of its orders and sets them to 0, and resuming brings them back
    And a second stop, or the first of a round, saves only when it overwrites
    And a stopped robot's new orders are carried out
    And resuming a robot that has already resumed changes nothing
    And resuming before the first stop of a round replaces its orders with what was saved last, also in an earlier round, or with none

  @ROUTE-022
  Scenario: A robot stops, moves while stopped and resumes on both engines
    Test-type: Integration
    Given a robot that stops on its way, moves and turns while it is stopped, and resumes
    When it runs on Classic and on Tank Royale through the bridge
    Then it turns as far on both, and moves as far to within a few units, because a robot that misses a turn stops later
    And its first stop of the battle leaves nothing to go on with, while a later round's first stop goes on with what an earlier round saved

  @ROUTE-016
  Scenario: Fire assistance and the start of a round follow Classic
    Test-type: Unit
    Given a robot that starts a round
    When its commands reach the Bot API
    Then only a robot that is not an advanced robot gets fire assistance, whatever its independence flags
    And the independence flags are off, and the maximum turn rate and velocity are Classic's full ones
    And its colors stay as they were

  @ROUTE-017
  Scenario: Commands have the same effect on the robot on both engines
    Test-type: Integration
    Given a robot that sets limits and independence flags, turns, moves and fires with powers inside and outside Classic's limits
    When it runs on Classic and on Tank Royale through the bridge
    Then its turns, velocity, energy and bullet powers are the same on both
    And each round starts with the same limits and flags on both

  @ROUTE-019
  Scenario: The gun is ready again after as many turns as on Classic
    Test-type: Integration
    Given a robot that fires as soon as its gun is ready
    When it runs on Classic and on Tank Royale through the bridge
    Then the turns from each shot to the next are the same on both
    # Proven by GunCoolingConformanceTest (AN-743, AN-745).

  @ROUTE-025
  Scenario: A robot's console says when the Tank Royale server is too old
    Test-type: Unit
    Given a robot that starts a battle on a server whose version it can read
    When that version is older than the oldest one the bridge supports
    Then the robot's console names both versions once in the battle
    And it says nothing on a supported server, or when the version is not known

  @ROUTE-006
  Scenario: A queued command is queued, not executed
    Test-type: Unit
    Given a robot that queues a movement or turn
    When the call is routed
    Then the Bot API's queued setter receives it
    And the turn is not completed, and the blocking form is not used
    And a non-numeric amount becomes zero, as classic treats it

  @ROUTE-007
  Scenario: Conditions, priorities and interruptibility route by identity
    Test-type: Unit
    Given a robot that waits on, adds, or removes a condition, or changes an event priority
    When the call is routed
    Then the Bot API receives the same condition instance that was registered
    And an event priority is addressed by its mapped Tank Royale event class
    And an event type with no counterpart is ignored rather than mapped to a neighbour

  @ROUTE-008
  Scenario: Event lists, round bookkeeping and data access answer correctly
    Test-type: Unit
    Given a robot reading its events, round numbers, or data locations
    When each is routed
    Then every per-type event list answers without consuming the queue
    And round numbering is rebased to classic's while the round total is not
    And a data file resolves inside the directory the robot was given

  @ROUTE-009
  Scenario: Team messaging routes by translated identity
    Test-type: Unit
    Given a robot addressing its team
    When a broadcast or directed message is routed
    Then a broadcast reaches every teammate and a directed message only its addressee
    And a name with no Tank Royale identity is refused rather than silently dropped

  @ROUTE-010
  Scenario: The junior combined move converts only its angle
    Test-type: Unit
    Given a junior robot turning and moving in one call
    When the call is routed
    Then the angle is converted to degrees and the distance is passed through unchanged

  @ROUTE-011
  Scenario: Every method on the peer surface is tested or exempt for a stated reason
    Test-type: Unit
    Given the peer interfaces a robot is handed, enumerated reflectively
    When the routing tests are checked against them
    Then every method is exercised by a test, or carries an exemption naming why it routes nothing
    And an exemption for a method that no longer exists is itself a failure

  @ROUTE-012
  Scenario: The peer and the status report the same state
    Test-type: Unit
    Given one Bot API state
    When a robot reads it through the peer and through the status it is handed
    Then both report the same value for every field, including sign

  @ROUTE-026
  Scenario: A blocking call takes as many turns on both engines
    Test-type: Integration
    Given a robot that moves, and turns its body, gun and radar, with one blocking call at a time from standstill
    When it runs on Classic and on Tank Royale through the bridge
    Then each call takes the same number of turns on both, for short and long moves and for turns up to a full circle
    # Proven by TurnTimingConformanceTest with the bridge-owned TurnCountProbe. The median of the rounds counts,
    # because a robot that is late for a turn can count too many or too few.

  @ROUTE-027
  Scenario: A blocking turn takes the extra turn that Classic's rounding costs
    Test-type: Unit
    Given a robot that makes a blocking turn
    When Classic's count in radians leaves a remainder after the last whole turn
    Then the call takes one turn more, in either direction
    And a turn that comes out even takes no turn more

  @ROUTE-028
  Scenario: The first shot of a round comes in the same turn on both engines
    Test-type: Integration
    Given a robot that fires as soon as its gun is ready, or asks for a shot in every turn
    When a round starts on Classic and on Tank Royale through the bridge
    Then on both engines it reads a gun heat of 3 in the first turn, which falls by the cooling rate in every turn
    And its first shot comes when that heat is 0, and no earlier
    # Proven by FirstShotConformanceTest with the bridge-owned FirstShotProbe (AN-756).

  @ROUTE-029
  Scenario: The gun is as hot as in Classic until it is ready for the first time in a round
    Test-type: Unit
    Given a server that has cooled the gun once before the robot's first turn
    When the robot reads its gun heat, from its peer or its status, or asks for a shot
    Then it reads the heat of Classic, and the shot is refused while that heat is above 0
    And the heat after a shot is the server's, down to the little that rounding leaves
    And nothing changes on a server that shows the heat of 3 in the first turn
```
