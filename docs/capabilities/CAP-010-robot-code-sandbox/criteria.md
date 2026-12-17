---
id: CRIT-010
type: criteria
status: active
links: [CAP-010, IDR-013]
title: Robot code sandbox — acceptance criteria
ac-prefix: SBX
provenance: inferred
reversal-cost: low
---

# CAP-010 — acceptance criteria

```gherkin
Feature: Robot code sandbox

  @SBX-001
  Scenario: A robot class that uses what Classic 1.12.0's verifier denies is refused when it loads
    Test-type: Unit
    Given a robot class that uses a class or member Classic 1.12.0's verifier denies, such as a socket, a process or a class of the bridge itself
    When the bridge loads it
    Then the class is refused with Classic's message, "Preventing <robot> from being loaded: <reason>"
    And the message is printed with "SYSTEM: " and the robot is disabled
    And a robot whose main class is refused stays in the battle, disabled every round
    And a robot class that uses only what Classic allows loads, and nothing is reported
    # Evidence: RobotCodeSandboxTest, DisabledRobotTest.

  @SBX-002
  Scenario: The calls Classic 1.12.0 rewrites are rewritten before the class is verified
    Test-type: Unit
    Given a robot class that calls what Classic rewrites, such as a raw FileOutputStream or Math.random()
    When the bridge loads it
    Then those calls go to Classic's checked classes in robocode.util
    And a robot that holds such a call in code it never runs still loads
    And a robot class without such calls loads unchanged
    # Evidence: RobotCodeSandboxTest.

  @SBX-003
  Scenario: A checked call is allowed where Classic allows it and otherwise stops the robot
    Test-type: Unit
    Given a robot whose classes were rewritten
    When it changes or reads a file, opens a raw file stream, or uses reflection
    Then a change directly in its data directory, a read there or under its root package directory, and reflection on its own classes are allowed
    And any other such call throws Classic's SecurityException with Classic's message, printed with "SYSTEM: "
    And the robot's first violation disables it for the rest of the round: it does not move, turn or fire, by setters or by blocking calls
    And a first violation while the robot loads, in its static initializer or constructor, disables it in the first round
    And its class path holds its bot directory and its jar, or the package root of a robot kept as class files, as on Classic, and a resource lookup finds nothing above it or in another robot's data directory
    # Classic drains the robot's energy instead, which the bridge cannot do on Tank Royale; the register
    # records the difference. Evidence: RobotCodeSandboxTest, DisabledRobotTest, RobotClassPathTest.

  @SBX-004
  Scenario: Classic's own socket and reflection attack robots are stopped on the bridge as they are on Classic
    Test-type: Integration
    Given Classic's attack robots SocketAttack and ReflectionAttack from its test suite
    When each runs a battle on both engines
    Then each is reported as stopped on both engines
    And a robot that writes only through its data file is not stopped on either engine
    # Evidence: SandboxConformanceTest.

  @SBX-005
  Scenario: A robot with more than five threads besides its run thread is stopped as Classic 1.12.0 stops it
    Test-type: Unit
    Given a robot whose run thread passes the robot's class loader to every thread the robot starts, including those started while the robot is created
    When it sends a turn, by execute() or by a blocking call
    Then a robot with more than five such threads besides its run thread is stopped with Classic's message, "Robots are only allowed to create up to 5 threads!", printed with "SYSTEM: ", and those threads are interrupted
    And a robot with five such threads is not stopped
    And threads that do not carry the robot's class loader, and the Bot API's HttpClient threads, are not counted
    And the robot's threads from an earlier round are interrupted when the next round starts and are not counted again
    # Classic counts the threads of the robot's own thread group; the Bot API owns the bridge's robot thread and its
    # group, so the bridge counts by the class loader mark instead (IDR-013). Evidence: RobotThreadLimitTest,
    # RobotCodeSandboxTest.

  @SBX-006
  Scenario: Classic's thread limit attack robot is stopped on the bridge as it is on Classic
    Test-type: Integration
    Given Classic's test robots ThreadLimitAttack, which starts ten threads, and ThreadsWithinLimit, which starts three
    When each runs a battle on both engines
    Then ThreadLimitAttack is reported as having too many threads on both engines
    And ThreadsWithinLimit is not stopped on either engine and its threads finish their work
    # Evidence: SandboxConformanceTest.
```
