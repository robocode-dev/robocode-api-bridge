---
id: CRIT-004
type: criteria
status: active
links: [CAP-004]
title: Robot file I/O sandboxing — acceptance criteria
ac-prefix: FIO
provenance: verified
---

# CAP-004 — acceptance criteria

`FIO-001`–`FIO-003` and `FIO-005` are proven by the resolver, quota, and stream work in `RobotData` and `RobocodeFileOutputStream`. `FIO-004` is proven by the robot code sandbox (`CAP-010`), which stops a raw file stream as Classic 1.12.0 does.

```gherkin
Feature: Robot file I/O sandboxing

  @FIO-001
  Scenario: A root-relative path a robot writes to is redirected into its data directory
    Test-type: Integration
    Given a robot that opens a file at a root-relative path outside its data directory
    When it writes and the battle completes
    Then the write succeeded
    And the file exists inside the robot's data directory
    And nothing was written at the path the robot named
    # Classic redirects silently; the robot never learns the difference. A true drive-letter-
    # absolute name (Windows) is a narrower case neither engine redirects; both fail the write
    # instead (CAP-004/design.md). Evidence: FileRedirectionConformanceTest (Integration),
    # RobotDataResolveTest (Unit, resolver-level: strip/traversal-check ordering).

  @FIO-002
  Scenario: The data file and the data directory resolve against the same place
    Test-type: Integration
    Given a robot that asks for its data directory and separately asks for a data file by name
    When it writes through the file and lists the directory
    Then the file it wrote appears in the directory it was given
    # These two calls had disagreed (IDR-002); confinement now makes the agreement checkable.
    # Evidence: FileRedirectionConformanceTest.

  @FIO-003
  Scenario: A robot's data directory is capped at the classic size limit
    Test-type: Integration
    Given a robot that writes past the documented data directory size limit
    When the battle runs
    Then the write is refused at the same point classic refuses it
    # Evidence: FileQuotaConformanceTest, porting classic's FileWriteSize probe.

  @FIO-005
  Scenario: A robot cannot keep more than five robot file streams open at once
    Test-type: Integration
    Given a robot that opens six `RobocodeFileOutputStream` instances without closing them
    When the sixth stream is constructed and then an earlier stream is closed
    Then the sixth construction is refused with classic's five-stream `SecurityException`
    And a new stream can be opened after the earlier stream is closed
    # Evidence: FileStreamLimitConformanceTest, porting classic's RobotFileSystemManager.addStream rule.

  @FIO-004
  Scenario: A robot cannot read or write outside its data directory
    Test-type: Integration
    Given a robot that attempts to reach a file belonging to another robot or to the system
    When the battle runs
    Then the attempt is confined exactly as classic confines it
    # Classic's own evidence (FileAttack, FileOutputStreamAttack) blocks both robots
    # unconditionally on path, through a SecurityManager and, from Classic 1.11.2 on, also
    # by verifying and rewriting robot bytecode on every JDK (AN-735). The bridge rewrites
    # and checks robot code as Classic 1.12.0 does (CAP-010, IDR-012).
    # Evidence: SandboxConformanceTest.

  @FIO-006
  Scenario: A missing data file follows the Classic version the robot was built for
    Test-type: Unit
    Given robots whose properties name the Classic version they were built for
    When each asks getDataFile() for a file that does not exist
    Then a robot built for a Classic version before 1.8.2 finds the file still missing, as that Classic left it
    And a robot built for 1.8.2 or later gets the empty file created, with versions compared number by number
    # The register's classic-getdatafile-preserves-pre-1.8.2-missing-file entry.
```
