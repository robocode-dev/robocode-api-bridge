---
id: CRIT-007
type: criteria
status: draft
links: [CAP-007]
title: The compatibility harness — acceptance criteria
ac-prefix: HARN
provenance: inferred
reversal-cost: low
---

# CAP-007 — acceptance criteria

`HARN-001` through `HARN-007` remain `@draft` against `M-001` because their evidence is not yet supported; `AN-003` records why Python-only tests do not prove them. `HARN-008` is active with the JVM integration evidence required by `M-006`, `HARN-009` keeps the deviation register of `M-155` consistent with the analyses, the parity registry and the user-facing limits, and `HARN-010` makes a conformance verdict repeatable for `M-157`.

```gherkin
Feature: The compatibility harness

  @HARN-001 @draft
  Scenario: An interrupted sweep resumes without repeating completed work
    Test-type: Unit
    Given a sweep that has completed some robots and recorded its progress
    When the run is interrupted and started again
    Then it continues from the first untested robot
    And a completed robot is not re-run unless a retry is explicitly requested
    # Works today. Untested. Plan door: M-001.

  @HARN-002 @draft
  Scenario: A hanging robot is killed with its process tree and recorded as failed
    Test-type: Integration
    Given a robot that does not terminate
    When its per-side timeout expires
    Then the worker and every server, booter, and bot process beneath it are terminated
    And the robot is recorded as failed rather than stalling the sweep
    # Works today. Untested. Plan door: M-001.

  @HARN-003 @draft
  Scenario: Each result is classified by the documented vocabulary
    Test-type: Unit
    Given scores and error counts from both engines
    When a result is classified
    Then it carries the documented status for that combination
    And a known false positive is excluded from the error count without being hidden from the log
    # A pure function of its inputs, and therefore exactly what a unit test is for.
    # Works today. Untested. Plan door: M-001.

  @HARN-004 @draft
  Scenario: A regression verdict averages repeats before comparing
    Test-type: Unit
    Given repeated measurements for a watched bot
    When the regression verdict is computed
    Then the averaged delta is compared against the baseline band
    And a bot marked as noise never fails the run
    # Does not exist. Plan door: M-001.

  @HARN-005 @draft
  Scenario: A trace emits per-turn state from both engines for one robot
    Test-type: Integration
    Given a robot and a turn count
    When a trace is requested
    Then per-turn position, headings, and energy are emitted for both engines in a comparable form
    # The diagnostic the score gaps need and nothing currently provides. Plan door: M-001.

  @HARN-006 @draft
  Scenario: A Tank-Royale-only exception aborts the battle at once
    Test-type: Integration
    Given a classic run that produced a known set of normalized exception signatures
    When the Tank Royale run emits a class-and-legacy-origin signature not in that set
    Then the battle is stopped at that point and the signature is recorded
    # The rule C-004 states. A signature is exception class plus the first legacy callback or application frame. Plan door: M-001.

  @HARN-007 @draft
  Scenario: Each division runs at its official parameters
    Test-type: Unit
    Given a division
    When its battle setup is resolved
    Then the battlefield, round count, and participant count are that division's official values
    # The harness currently uses one setup for every division. Plan door: M-001.

  @HARN-008
  Scenario: Skipped-turn telemetry preserves events and distinguishes missing capture from zero
    Test-type: Integration
    Given a completed Tank Royale compatibility run with telemetry enabled
    When the bridge receives skipped-turn events
    Then the observation records one event per distinct bot ID, round, and skipped turn number, including warm-up turns
    And a completed enabled run with no events is captured with an empty event list
    And disabled, unavailable, or incomplete capture has a distinct status and does not claim zero events
    # Callback-level telemetry is opt-in and does not claim to see server events that never reach the bridge. The JVM integration bed checks the normal parity sweep's persisted checkpoint and registry against the bot callback logs. Plan door: M-006.

  @HARN-009
  Scenario: The deviation register accounts for every known difference from Classic and agrees with the user-facing limits
    Test-type: Unit
    Given the deviation register, the active analyses, the parity registry, the guide's compatibility limits and the known limitations of the changelog's newest entry, the Unreleased entry or, while a release is prepared, its dated entry
    When the register is checked
    Then every entry has a status of open, closed or deliberate, at least one analysis and a one-sentence lesson
    And a closed entry names the change and the test that closed it, and a deliberate entry names its decision
    And every analysis, change identity, decision and test the register names exists
    And every active analysis is cited by an entry or classified under a reason it records no difference, and by nothing else
    And every parity-registry diagnosis cause whose owner is not the robot, the harness or the collection is covered by an entry, as are the unresolved cases with no diagnosis
    And the wording of every open or deliberate user-facing entry appears in both the guide's limits and the changelog's known limitations
    And every open or deliberate entry says how it reproduces, as deterministic, as intermittent with a cause analysis it cites, or as not established
    # A commit named in place of a change identity is checked for form only, because continuous integration clones without history; review checks that it holds the fix. Whether an intermittent entry's analysis names a mechanism rather than load alone, and whether "not established" is used only for differences without a located cause, is checked in review (PDR-009). Plan door: M-155, M-157.

  @HARN-010
  Scenario: A conformance case run a stated number of times reports each difference as deterministic or intermittent
    Test-type: Unit
    Given a conformance case and a repeat count above one
    When the case has run that many times, each run with fresh battles and fresh directories
    Then a case that passes every run passes and reports that no run showed a difference
    And each distinct failure is reported as deterministic when every run shows it and as intermittent when only some do, with the number of runs that showed it
    And failures that differ only in per-run detail, such as a battle summary, a matched line or a number, count as one difference, while errors of one class with different messages count as different ones
    And a case that skips on its first run because the environment is absent is skipped rather than counted, while a skip after earlier runs is counted as a difference so their results are not lost
    And with a repeat count of one the case runs once and keeps its own failure message
    # Proven against fixture cases through the JUnit Platform test kit, so no engine is needed. A run stops at its first failed assertion, so a difference checked later in a case is counted only in the runs that reached it. Plan door: M-157.

  @HARN-011
  Scenario: The observer comparison reports where two engines' records of the same probe disagree
    Test-type: Unit
    Given the observer probe's records from Classic and from the bridge
    When the two are compared
    Then two event types handled in the same turn on both engines are reported when one engine shows an order the other never does
    And an event type handled on both engines is reported when the delays between its time and the turn it is handled in differ
    And an invariant broken on one engine only is reported, while one broken on both is not, because that is a defect in the probe
    And a round's start time, the rounds of the battle, the order of a round's terminal events among rounds with the same outcome for the probe, and the rounds battle-ended arrives in are reported when they differ
    And an event type handled on one engine only is listed without failing the comparison, because two battles rarely meet the same situations
    And identical records produce no difference, while an injected swap of two events and an injected one-turn delay are each reported
    # Proven against fixed records, so no engine is needed. AN-731 measured the comparison on two sample robots before it was built. Plan door: M-156.

  @HARN-012
  Scenario: Every difference the observer reports on the sample robots is accounted for
    Test-type: Integration
    Given the observer probe against sample.SpinBot and against sample.Walls on both engines
    When the comparison runs, once or a stated number of times
    Then every difference it reports is accounted for by an open entry in the deviation register
    And a difference that no open entry accounts for fails the case with its dimension, subject and an example from each engine
    # Each accounted difference names its register entry in a table the case checks against the register. Classic gets a different seed on each repeat, so its repeats are different battles. Plan door: M-156.
```
