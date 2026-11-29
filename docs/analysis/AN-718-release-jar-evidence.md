---
id: AN-718
type: analysis
status: active
links: [P-002, M-151, CAP-009, CAP-003, CAP-007, ADR-003, IDR-010, AN-717, PDR-002, C-007]
title: The restructured build's executable jar passes the package, conformance and walkthrough checks of the ZIP it replaces
provenance: inferred
reversal-cost: low
---

# Release jar evidence for the build restructure

## Finding and consumer

The build restructure replaces the ZIP package with the executable `robocode-api-bridge-<version>.jar` and the published runtime library ([the distribution decision](../decisions/ADR-003-distribute-as-maven-central-jars.md)). This record shows that the jar keeps what the ZIP proved, for the build-restructure milestone of [the distribution plan](../plans/P-002-build-distribution-and-bot-acquisition.md). No regression appeared. The two-engine conformance tier gives the same result before and after the change, and the jar repeats the solo and team battles that [the Windows walkthrough](AN-717-preview-windows-walkthrough.md) recorded for the ZIP. This is evidence for a release candidate, not a publication decision or a parity claim.

## Conditions

All runs were on a prepared Windows 11 Pro 10.0.26300 host on 2026-11-29. Gradle and the conformance JVMs used Eclipse Temurin JDK 25.0.1. The command's integration tests ran the jar and its generated bots on JDK 11, the bridge's minimum, while JUnit ran on Java 17. The Tank Royale side used the published 1.4.0 runner, SHA-256 `02f6d1d8e9346a4aeae1b91e7abb278c98ac1f1d30c605f867758566f5f327cf`, and the published Bot API 1.4.0 from Maven Central, matching what the jar embeds. Classic was the installation at `C:\robocode` with the classic source repository's compiled test robots. The robot jars were the four sample jars staged for the earlier walkthrough. Their hashes were unchanged afterwards, so [the read-only collection rule](../constraints/C-007-rumble-jars-are-read-only.md) held.

## Observations

**Package and API tests.** The runtime and command unit and integration suites pass. They include:

- the release-artifact, executable-jar and staging-mode criteria, each with a positive and a negative test;
- a nested Gradle run that refuses to publish a build with a locally overridden Bot API;
- the Classic API coverage test against Classic's published `robocode.api` 1.12.0.

The coverage test first found missing members: `getStringX()`/`getStringY()` on the four `robocode.robocodeGL` shapes, `Bullet.toString()`, `BattleResults.serialVersionUID` and the final `_RobotBase.finalize()`. These were added. A test of the missing-JDK check also exposed a defect: on a Java runtime without `java.compiler`, calling `javax.tools.ToolProvider` failed with `NoClassDefFoundError` instead of the intended message. The check now tests for the `jdk.compiler` module, as the old launch scripts did.

**Two-engine conformance.** The full tier-2 suite ran on the base commit before the restructure (`9f91dbc`) and on the candidate, each alone and with the same published Tank Royale pair. Both runs executed 47 tests and failed only the HARN-008 positive test: "the deliberately slow probe must produce skipped turns". The same test also failed with the earlier local Tank Royale build.

The probe did produce skipped turns. Its bots logged them, and the persisted telemetry held them. A harness change on 2026-10-25 (`82e3318`) added a `bot_name` field to each telemetry event, and the test's parser only matched an event that ended right after `turn`, so it found none. The parser now reads `bot_id`, `round` and `turn` separately within each event. After that repair the full tier-2 suite passes all 47 tests, with none skipped, with the published 1.4.0 pair.

In the candidate's first full run, which overlapped other work on the machine, EVT-005 (initial status delivered before `run()`) failed once. It passed in two isolated runs and in every later full run. A single occurrence under load does not establish a regression, but it is a timing sensitivity worth knowing about.

**Publications and signing.** The tests publish both artifacts to a Maven repository inside the build directory, which stands in for Maven Local. With the maintainer's signing key in their Gradle properties, every published file, including the jar, sources, Javadoc and POM, had a signature. The release-artifact test checks that signatures are present for all files or for none.

**Headless walkthrough of the jar.** `robocode-api-bridge-1.0.0.jar` was built from revision `5e6cc36` with no uncommitted changes and had SHA-256 `606f2f2c3e2bda88e22a1e7cdd00573d6c3f3ad4e89704222d85aba3b1a76c21`. Its `--version` reported that revision and Bot API 1.4.0. It ran from a path containing spaces. It wrapped the four sample jars into two bot roots with four imports and no failures in each. With the published runner, a 10-round Walls vs SpinBot battle ended 1166 to 33 points, with bullet damage 487 and 32. A 10-round battle between two MyFirstTeam entries ended 14867 to 12291, with bullet damage 6609 and 5650, so the droids received orders and fired. [The evidence archive](AN-718-release-jar-evidence.zip) holds the version output, wrap logs and battle results; its SHA-256 is `cbb21392080793fcbd99a121e88f3f97376e962731bba8c840c2bcbb0407836c`.

## Limits and next work

The GUI was not used with the jar; the release-preparation milestone repeats the walkthrough in the GUI. Only Windows was exercised. The staging mode used by the harness wraps each jar with the same strict validation as a managed import, where the old entry point skipped invalid jars quietly. Tier 2 passes with it, but the tier-3 watch list was not rerun, so a rumble jar that the old entry point wrapped despite invalid metadata will now be reported as a wrap failure at the next sweep.
