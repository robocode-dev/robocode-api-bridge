---
id: CRIT-006
type: criteria
status: active
links: [CAP-006]
title: Team robot support — acceptance criteria
ac-prefix: TEAM
provenance: inferred
reversal-cost: high
---

# CAP-006 — acceptance criteria

`TEAM-001`, `TEAM-002`, and `TEAM-003` are active against `M-005` with two-engine integration evidence. Name-map conformance was first verified with the matched local Tank Royale 1.4.0 Bot API and runner, and the full two-engine suite passes with the published Tank Royale 1.5.0 pair, and the team tests with the published 1.8.0 pair.

```gherkin
Feature: Team robot support

  @TEAM-001
  Scenario: A team jar produces a runnable Tank Royale bot directory
    Test-type: Integration
    Given a team jar with its descriptor and member robots
    When the wrapper processes it
    Then a bot directory is produced that boots and takes part in a battle
    And the team is no longer recorded as skipped
    # Evidence: TeamSupportConformanceTest.testTEAM001_IntegrationPositive_TeamEntryBootsEveryMember and
    # TeamSupportConformanceTest.testTEAM001_IntegrationNegative_TeamEntryDoesNotCollapseMembers.
    # Plan door: M-005.

  @TEAM-002
  Scenario: A message sent to teammates arrives as classic delivers it
    Test-type: Integration
    Given a team whose members exchange messages by classic name
    When the same battle runs on classic Robocode and on Tank Royale through the bridge
    Then each member reports receiving the same messages from the same senders
    And a message addressed to one teammate does not reach the others
    And getName(), getTeammates(), isTeammate(), and MessageEvent.getSender() expose classic names
    # Evidence: TeamSupportConformanceTest.testTEAM002_IntegrationPositive_TeammateMessagesReachIntendedMembers,
    # testTEAM002_IntegrationPositive_ExposesClassicNamesAndResolvesThem, and
    # testTEAM002_IntegrationNegative_DirectedMessageIsNotBroadcast prove delivery, full names including
    # duplicate suffixes, name resolution, sender identity, and recipient isolation. Plan door: M-005.
    # BlockingTeamMessageConformanceTest.testTEAM002_IntegrationPositive_DeliversAtTheNextTurnDuringBlockingCalls
    # also proves next-turn delivery and ordering before blocking moves, turns and waits, including
    # a broadcast and directed message sent by a status handler while movement remains active.
    # StalledReceiverTeamMessageConformanceTest.testTEAM002_IntegrationPositive_StalledReceiverGetsEveryMessage
    # proves that a receiver which falls three or more turns behind still receives every message (AN-725).
    # With a Tank Royale 1.5.0 or older runner it tolerates a round in which only a late sender's messages were
    # lost, the server fault the register holds as tank-royale-team-message-lost-on-late-turn (AN-723, AN-738),
    # and a missing report in a round whose sender was late right after its end marker, which that fault also explains (AN-739).
    # BurstTeamMessageConformanceTest.testTEAM002_IntegrationPositive_EachMessageOfOneTurnIsQueuedOnItsOwn
    # proves that both engines list, clear, keep and discard the messages of one turn alike in the first one's handler.
    # HeldTeamMessagesTest.testTEAM002_UnitNegative_DiscardsAHeldMessageTwoOfTheRobotsTurnsAfterLoading,
    # testTEAM002_UnitNegative_PeerDiscardsADroppedMessageClassicWouldHaveAged, and
    # testTEAM002_UnitNegative_PeerAgesADroppedMessageInsideAStatusPriorityHandler prove that a recovered
    # message Classic would discard two of the robot's turns after loading it is not delivered (AN-725).

  @TEAM-003
  Scenario: A droid relies on its teammates rather than on its own radar
    Test-type: Integration
    Given a team containing a droid
    When the same battle runs on both engines
    Then the droid receives no scan events of its own on either engine
    And it acts on teammate information identically
    # A droid that receives scans it should not is a fidelity defect that makes the
    # robot stronger, so nothing about the battle looks wrong. Evidence: TeamSupportConformanceTest.testTEAM003_IntegrationPositive_DroidReceivesTeammateInformationWithoutScans and
    # TeamSupportConformanceTest.testTEAM003_IntegrationNegative_DroidNeverReceivesOwnScan. Plan door: M-005.

  @TEAM-004
  Scenario: getOthers() counts living teammates as Classic does
    Test-type: Unit
    Given a team robot with teammates and enemies, where Tank Royale's enemy count leaves the teammates out
    When the robot reads getOthers() or the others count in its status, and robots die
    Then both count every other living robot, teammates included, and fall by one for each death
    And neither the robot's own death nor a death reported twice lowers the count
    # The register's classic-others-count-includes-teammates entry.

  @TEAM-005
  Scenario: A recovered team message is delivered before every newer message the Bot API dispatches
    Test-type: Unit
    Given a team robot that stalled while team messages from several turns arrived
    And the Bot API's queue now holds only the newest of them
    When the Bot API dispatches one of those messages
    Then the robot first receives, in the order they arrived, every older message the queue dropped, each once, and those that arrived during the stall each with the same time
    And a message the queue still holds is left to the Bot API, and a message that arrived after the dispatched one waits for the robot's next execution
    And a message Classic would already have discarded as old is still not delivered
    # Classic loads all the messages that arrived since the robot's last execution at its next execution and
    # delivers them in order. The Bot API's dispatch loop carries on with the newest messages while the robot
    # is still in the handler where it stalled, so the bridge delivers the older ones first (AN-738).

  @TEAM-006
  Scenario: A recovered team message is delivered before a newer event of another type
    Test-type: Unit
    Given a team robot that stalled while team messages arrived that the Bot API's queue has dropped
    When the Bot API dispatches an event that is not a team message, of message priority or lower
    Then the robot first receives every dropped message that arrived by that event's turn or that its own execution has loaded, in the order they arrived, each once
    And a message the queue still holds is left to the Bot API, and a later message the robot has not loaded waits
    And an event of higher priority than a message does not wait for the dropped messages
    # Classic gives everything it loads at one execution the same time and orders it by priority (AN-741).

  @TEAM-007
  Scenario: The team messages recovered together are pending until each is delivered
    Test-type: Unit
    Given a team robot that is handling the first of several recovered team messages from the same stall, each sent in a turn of its own
    When it reads its pending events in that handler
    Then the others that go before the same dispatched event are listed, each with the time it is later delivered with
    And a blocking call in the handler does not lose them until the robot has executed as many turns as Classic keeps a queued message
    And neither the message being handled nor a message from a later turn that the queue has dropped and the robot has not loaded is listed
    # Classic loads them in one step, so the handler of the first sees the rest in the queue (AN-741).
    # Messages one teammate sent in the same turn are TEAM-008.

  @TEAM-008
  Scenario: Each team message a teammate sent in one turn is pending until it is delivered
    Test-type: Unit
    Given a team robot that is handling the first of several messages one teammate sent in the same turn
    When its handler reads the pending events, clears them, makes a blocking call, throws or is interrupted
    Then the others are listed as pending, each with the time it is later delivered with, and a message is no longer listed once it is being handled
    And the others are delivered in the order they were sent, before any newer message, also when the handler threw or was interrupted
    And they are not delivered once the robot has cleared its events, or the handlers of the messages before them, unless the robot made them interruptible, have executed as many turns as Classic keeps a queued message
    And a blocking call in the handler of any other event does not make the bridge discard them
    And the same holds when the bridge recovers the messages for a robot that stalled
    # Classic queues every message as an event of its own. A teammate's bridge packs the messages of one turn into
    # one Bot API message, so the receiving bridge has to take them apart again (AN-741).

  @TEAM-009
  Scenario: The first member of an imported team is its leader
    Test-type: Integration
    Given a Classic team whose first member is destroyed by a teammate
    When the same battle runs on classic Robocode and on Tank Royale 1.8.0 or later through the bridge
    Then on both engines the first member starts with 200 energy, and the others with the usual energy
    And on both engines each living teammate loses 30 energy when the leader is destroyed, or what it has left if that is less
    # Proven by TeamLeaderConformanceTest. Older Tank Royale servers have no team leaders (AN-745).
```
