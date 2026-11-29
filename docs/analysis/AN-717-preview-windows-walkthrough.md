---
id: AN-717
type: analysis
status: active
links: [P-002, M-149, CAP-009, CAP-006, AN-714, AN-715, AN-716, C-007, PDR-005]
title: The preview package installs, wraps and battles on Windows in the Tank Royale 1.4.0 GUI and runner
provenance: inferred
reversal-cost: low
---

# Preview Windows walkthrough

## Finding and consumer

The preview package was followed through its own guide on Windows, from checksum to a complete grouped-team battle. No package, wrapper or runtime failure appeared, either headless or in the Tank Royale GUI. This walkthrough is the evidence for [the preview-readiness milestone](../plans/P-002-build-distribution-and-bot-acquisition.md) and records the runtime versions and outstanding limits for the publication decision. It does not authorize publication, and a completed battle is not evidence of Classic parity.

## Conditions

The host was a prepared Windows 11 Pro 10.0.26300 machine with Eclipse Temurin JDK 25.0.1+8 on `JAVA_HOME` and the Tank Royale 1.4.0 GUI already installed. It was not a clean machine. Each run unpacked the ZIP into a new, empty directory whose path contained spaces, wrapped copies of four sample jars from a separate input directory into new output roots, and used no repository checkout, Gradle or repo-built jar. The published 1.4.0 runner matched the release's `SHA256SUMS`: `02f6d1d8e9346a4aeae1b91e7abb278c98ac1f1d30c605f867758566f5f327cf`. The collection originals and staged copies kept their SHA-256 values throughout, so [the read-only collection rule](../constraints/C-007-rumble-jars-are-read-only.md) held.

A Claude Code agent was both operator and observer, at the maintainer's direction. In the GUI it saw the screen through screen captures and acted through synthesized mouse and keyboard input. The maintainer did not operate the GUI. On 2026-11-29 the maintainer decided in conversation that this agent-operated walkthrough on a prepared host satisfies the milestone's walkthrough requirement.

## Observations

The GUI walkthrough used the candidate built from `ccf0c13`. Its guide steps, in the Danish-localized GUI, were:

1. Add both generated bot roots under Config > Bot Root Directories.
2. Boot Walls and SpinBot. Both connected with their original jar metadata.
3. Run a solo battle: 10 rounds, Walls 987 points and SpinBot 93, with bullet damage on both sides.
4. Boot two five-member MyFirstTeam entries from the two roots and run a team battle: 10 rounds, both rows marked as teams, 14761 and 11922 points with 6315 and 5764 bullet damage.

The droids fired on their leaders' orders, which is consistent with [the turn-boundary team-message repair](AN-716-blocking-movement-retains-team-messages.md). No bot process remained after the GUI closed.

The walkthrough produced three guide findings, all fixed before the final package:

- The GUI lists each team directory once per bot root, so running a team against itself needs a second output root.
- Menu labels are localized.
- The compatibility paragraph still described the earlier unarmed-team zero scores.

The rank-zero rows that remain possible when every score is zero follow from Tank Royale's ranking, as [the round-event investigation](AN-715-preview-team-round-observations.md) found. The guide now says so.

The final package is `robocode-api-bridge-0.5.0-preview.gda43633183f3.zip`, built from `da43633`, SHA-256 `d7db3d3d91cd315537c7d92a65dd9b2a20a8e0309e5594c276cda29a76c1143c`. Its unpacked payload differs from the GUI-tested package only in `README.md`, `guide/README.md` and `preview.properties`. The wrapper, adapter, runtime libraries and launchers are byte-identical. The final package was run headless through the same steps with the public runner:

- Solo battle, 10 rounds: Walls 1077 points, SpinBot 160.
- Team battle, 10 rounds: 14475 and 12095 points.

Adapter and wrapper unit tests passed after the guide revision. No bridge source changed after the two-engine team-message conformance evidence recorded in AN-716.

[The evidence archive](AN-717-preview-walkthrough-evidence.zip) holds the walkthrough record, wrapper logs, battle results and GUI screenshots. Its SHA-256 is `2f461ed6cd75291171cab927645f59e970c1cf3c1d5d190f6cce3c36641fdcd2`.

## Supported runtime and outstanding limits for the publication decision

The package requires a JDK 11 or newer and Tank Royale 1.4.0 or a newer 1.x release. The exercised combinations are Oracle JDK 11.0.27 (package checks recorded for M-145) and Temurin JDK 25.0.1 (this walkthrough), each with the Tank Royale 1.4.0 runner and GUI on Windows. Linux and macOS have launchers but no installation evidence, and the guide does not advertise them.

The guide's compatibility limits still apply: anonymous opponent identities, the partial Classic sandbox, and no claim of identical scores. All battles here used sample robots for a few rounds each, so they say nothing about failure frequency or score parity.
