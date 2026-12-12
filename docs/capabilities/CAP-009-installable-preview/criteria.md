---
id: CRIT-009
type: criteria
status: active
links: [CAP-009]
title: Installable bridge acceptance criteria
ac-prefix: PKG
provenance: inferred
reversal-cost: low
---

# Installable bridge acceptance criteria

```gherkin
Feature: Install and prepare existing robots with the bridge's executable jar

  @PKG-001 @retired
  Scenario: Assemble a complete revision-pinned preview
    Test-type: Integration
    Given published runtime dependencies and a clean revision-pinned source tree
    When the preview archive is built
    Then it includes launchers, wrapper, adapter, Bot API, guide and dependency notices
    And its manifest and SHA-256 checksums identify its revision and every payload
    And local dependency overrides or dirty tracked input are rejected
    # Retired: the ZIP archive is replaced by Maven Central artifacts and an executable jar (ADR-003); successor PKG-006.

  @PKG-002
  Scenario: Resolve an existing robot source without guessing
    Test-type: Unit
    Given an explicit source, remembered source or conventional Classic installation
    When the source is resolved
    Then Classic BOTSREP paths resolve relative to the installation
    And equivalent paths are deduplicated
    And ambiguous or missing sources require a choice rather than an arbitrary selection

  @PKG-003
  Scenario: Stage unchanged jars and preserve learned data
    Test-type: Integration
    Given an existing robot collection and a separate managed output root
    When robots are imported or reimported with a newer package
    Then source files remain unchanged and duplicate jar content is imported once
    And generated bots are direct children of the output root with packaged libraries installed
    And existing learned data and unowned files are preserved
    And unsafe overlapping roots or symbolic-link destinations are rejected

  @PKG-004
  Scenario: Report unusable robots and teams as failures
    Test-type: Integration
    Given robot jars that may contain conflicting identities or incomplete teams
    When the packaged command wraps them
    Then successful imports and failures are reported separately with a nonzero result for failures
    And conflicting or incomplete results do not replace an installed robot

  @PKG-005 @retired
  Scenario: Use the packaged command independently of the development checkout
    Test-type: Integration
    Given an unpacked preview and a JDK with no Classic installation or development classpath
    When its documented command is used from a path containing spaces
    Then help and version describe the package and wrapping produces launchable Java-source bots
    And invalid arguments or unavailable libraries give actionable errors and nonzero results
    # Retired: there is no unpacked package or launch script any more (ADR-003); successor PKG-007.

  @PKG-006
  Scenario: Build the release artifacts with their libraries, licenses and provenance
    Test-type: Integration
    Given published runtime dependencies and a source tree whose version is set in one place
    When the release artifacts are built
    Then the executable jar is named with the bridge version and carries the command, the runtime library and the Tank Royale Bot API it installs
    And the jar and the runtime library each contain the Apache-2.0 and EPL-1.0 notices and identify the version and source revision
    And the runtime and command publications each include sources, Javadoc and a POM naming both licenses
    And a release build that uses a locally overridden Bot API is refused

  @PKG-007
  Scenario: Use the executable jar independently of the development checkout
    Test-type: Integration
    Given the executable jar and a JDK with no Classic installation or development classpath
    When `java -jar` runs it from a path containing spaces
    Then help and version describe the bridge and wrapping produces launchable Java-source bots
    And invalid arguments, a Java without the compiler module or unavailable embedded libraries give actionable errors and nonzero results

  @PKG-008
  Scenario: Wrap robots in caller-owned staging for compatibility evidence
    Test-type: Integration
    Given a caller-owned staging directory of robot jars and, optionally, a locally built runtime or Bot API jar
    When the command wraps the directory in its documented staging mode
    Then bot directories are generated beside the jars and use the supplied libraries instead of the embedded ones
    And each jar gets the same strict robot metadata and team validation as an import into a managed bot root, with a failing jar reported and the result nonzero
    And a supplied library that is missing or not a jar is reported as an error with a nonzero result

  @PKG-009
  Scenario: Report the bridge's version and compatibility to a program
    Test-type: Integration
    Given the executable jar
    When a program runs it with `--version --json`
    Then standard output is exactly one JSON document with format 1 that states the bridge version and source revision, the embedded Bot API version, the minimum Tank Royale version and its compatible major version, and the minimum Java version
    And the exit code is zero, as without `--json`

  @PKG-010
  Scenario: Report an import's result and failures to a program
    Test-type: Integration
    Given the executable jar and a robot collection
    When a program runs an import with `--json`
    Then standard output is exactly one JSON document with format 1 that states the outcome, the bot root to add, the robot sources and, for each unique jar, its path, SHA-256, whether it was imported, reused or failed, its bot directories and any error, while human-readable progress goes to standard error
    And a failure before the import, such as invalid arguments, a Java without the compiler module or a source the command would have to ask for, gives a JSON document with a stable error code and a message, and the same nonzero exit code as without `--json`

  @PKG-011
  Scenario: Never ask a program for input
    Test-type: Unit
    Given the command runs with `--json`
    When discovery would otherwise ask the person to choose or enter a robot source
    Then the command does not ask for the system console at all, so it cannot prompt whatever Java runs it
    And without `--json` the command still uses the system console to ask the person

  @PKG-012
  Scenario: The run-loop rewrite ends a robot's endless run loop when its round ends
    Test-type: Unit
    Given a robot whose run() loops forever, including a terminal do-while(true) loop that the compiler turned into a single backward jump
    When the wrapper rewrites the robot's class and the bridge reports the end of the round as negative energy
    Then the rewritten loop ends, reading energy through what the robot's own type offers: getEnergy(), a JuniorRobot's energy field, or the bridge for a robot that implements the robot interfaces itself
    And a robot type without getEnergy() is never given a call to it, and a run() without an endless loop is left as it was
    # The register's terminal-do-while-run-loop-not-transformed and wrapper-run-loop-rewrite-calls-missing-get-energy entries.

  @PKG-013
  Scenario: The wrapper's bot and team metadata reads back as the robot's own text
    Test-type: Unit
    Given robot and team properties whose text holds quotes, backslashes, control characters, non-ASCII characters and surrounding whitespace
    When the wrapper writes the bot's and the team's JSON metadata
    Then each file is valid JSON in UTF-8 that holds only printable ASCII, and reads back as the properties' text
    And the author is trimmed and cut to the Bot API's author length limit without splitting a character, and no text can add or remove a field
    # The register's wrapper-json-encoding, wrapper-author-whitespace-normalization and legacy-author-metadata-exceeds-bot-api-limit entries.
```
