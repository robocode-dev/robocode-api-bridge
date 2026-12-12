---
id: CRIT-003
type: criteria
status: active
links: [CAP-003]
title: Robocode API surface fidelity — acceptance criteria
ac-prefix: API
provenance: inferred
reversal-cost: low
---

# CAP-003 — acceptance criteria

These are the corpus's only machine-proven criteria. Each is proven by unit tests carrying its identity, proof type, and direction in the test method name, running with no engine present.

```gherkin
Feature: Robocode API surface fidelity

  @API-001
  Scenario: Angles convert from the Tank Royale convention to the Robocode convention (single-direction)
    Test-type: Unit
    Given an angle expressed in Tank Royale's convention
    When it is converted to Robocode's convention
    Then the result is the same direction expressed in Robocode's convention
    And the discontinuity where the circle wraps is handled rather than producing a reflected angle
    # The adapter converts only this direction: outbound turn commands are relative rotations
    # in the same winding sense on both engines and need no conversion, so nothing in the
    # bridge ever converts a Robocode-convention angle back to Tank Royale's. AN-010 found the
    # round-trip clause this scenario once had was untestable because no such method exists,
    # and the asymmetry is architectural rather than a gap.

  @API-002
  Scenario: Colours convert between Robocode's Color and Tank Royale's representation
    Test-type: Unit
    Given a robot colour
    When it is converted for Tank Royale and read back
    Then the colour is preserved
    And an absent colour stays absent rather than becoming a default

  @API-003
  Scenario: Battle results map to Robocode's BattleResults with classic field semantics
    Test-type: Unit
    Given a Tank Royale battle result
    When it is mapped for a robot
    Then each score component lands in the field a classic robot reads it from
    And a participant with no score maps to zeroes rather than to absent fields

  @API-004
  Scenario: Bullets map to Robocode's Bullet with owner, power, and heading preserved
    Test-type: Unit
    Given a Tank Royale bullet whose owner id does not match any bot currently in the battle
    When it is mapped for a robot
    Then its power, heading, and owning robot are preserved
    And a bullet whose owner is no longer in the battle still maps rather than failing

  @API-005
  Scenario: Tank Royale bot state maps to the Robocode robot status fields
    Test-type: Unit
    Given a Tank Royale bot state for a turn
    When it is mapped to the status a robot reads
    Then energy, position, headings, velocity, and gun heat carry across
    And a state field the classic API has no equivalent for is dropped rather than approximated

  @API-006
  Scenario: Each Tank Royale event maps to its Robocode event class
    Test-type: Unit
    Given a Tank Royale event
    When it is mapped for a robot
    Then it becomes the Robocode event class a classic robot would have received
    And an event with no Robocode counterpart does not become an unrelated class

  @API-008
  Scenario: Scans and teammate messages use Classic event time
    Test-type: Unit
    Given a Tank Royale scan and teammate message from the same one-based turn
    When the bridge maps them for a robot
    Then both events report the matching zero-based Classic time
    And the first Tank Royale turn is reported as Classic time zero

  @API-007
  Scenario: Available bot names stay unchanged and unavailable names receive stable aliases
    Test-type: Unit
    Given the Tank Royale bot-name map provides a name for one bot ID and no name for another
    When the bridge maps both IDs into Classic bot-name fields
    Then it uses the provided name unchanged
    And the unavailable name has the form `tankroyale.anonymous.Bot<id> 1.0`
    And repeated uses of the same unmapped ID produce the same alias
    And different unmapped IDs produce different aliases

  @API-009
  Scenario: The runtime offers every robot-facing member of the pinned Classic API
    Test-type: Unit
    Given Classic's published robocode.api jar at the version pinned as the reference
    When the robot-facing public and protected members of its robocode packages are compared with the bridge runtime's
    Then every class, constructor, method and field a robot can reference is present in the runtime with the same signature
    And Classic's battle-control and robot-loading internals, which a compiled robot never references, are excluded by name rather than by pattern
    And a member missing from the runtime is reported by its full signature

  @API-010
  Scenario: The observable-surface map has one consistent row for every robot-facing member of the pinned Classic API
    Test-type: Unit
    Given Classic's published robocode.api jar at the version pinned as the reference, with the robot-facing members API-009 compares
    And the observable-surface map MAP-001
    When each member is looked up in the map under its class
    Then every robot-facing member has exactly one row and nothing else has a row
    And each dimension that the map's rules say does not apply to the member is marked not applicable, and each that applies names tests, is uncovered, or is out of scope with a reason
    And every test a cell names exists among the repository's tests
    And each row's status is covered, partly covered or uncovered as its cells make it
    And a member without a row is reported with a row ready to add

  @API-011
  Scenario: Bullet events carry the Classic time of the turn they happened in
    Test-type: Unit
    Given Tank Royale bullet-hit-wall, bullet-hit-bot, hit-by-bullet and bullet-hit-bullet events, each from its own one-based turn
    When the bridge delivers them to a robot as bullet-missed, bullet-hit, hit-by-bullet and bullet-hit-bullet events
    Then each event's getTime() is the zero-based Classic time of its own turn, not the robot's current time
    And an event from Tank Royale's first turn reports Classic time zero
    # The register's projectile-event-time-missing entry: these events once carried no time. API-008 covers scans and messages.

  @API-012
  Scenario: A fired bullet is the same object in every later event about it
    Test-type: Unit
    Given a robot that fires bullets, with setFire() and with a blocking fire()
    When the bullets hit a robot, miss, or hit another bullet
    Then the bullet-hit, bullet-missed and bullet-hit-bullet events carry the very Bullet object the firing call returned, updated to where the bullet ended
    And a bullet another robot fired is never taken for the robot's own, even when the two share a bullet id
    # The register's bridge-bullet-identity-and-blocking-fire entry: robots that compare Bullet objects across events need the same instance.
```
