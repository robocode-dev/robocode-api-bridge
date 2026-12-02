---
id: AN-719
type: analysis
status: active
links: [P-002, M-152, M-153, CAP-009, AN-717, AN-718, ADR-003, C-007]
title: The 1.0.0 jar installs, wraps and battles in the Tank Royale 1.4.0 GUI and runner on Windows
provenance: inferred
reversal-cost: low
---

# 1.0.0 walkthrough in the GUI and runner

## Finding and consumer

The release-preparation milestone of [the distribution plan](../plans/P-002-build-distribution-and-bot-acquisition.md) required the installation walkthrough to be repeated with the 1.0.0 jar in the Tank Royale GUI and runner. It was. The walkthrough used `robocode-api-bridge-1.0.0.jar` from a path containing spaces, wrapped unchanged sample jars into two bot roots, added those roots in the GUI, and completed a solo battle and a grouped-team battle in the GUI and again with the published runner. No package, wrapper or runtime failure appeared. This record is the walkthrough evidence for the publication decision. It does not authorize publication, and a completed battle is not evidence of Classic parity.

## Conditions

The host was a prepared Windows 11 Pro 10.0.26300 machine with Eclipse Temurin JDK 25.0.1 and the installed Tank Royale 1.4.0 GUI, in Danish locale. It was not a clean machine, as in [the earlier walkthrough](AN-717-preview-windows-walkthrough.md). The jar was built from revision `d27aa7a` with no uncommitted changes. Its SHA-256 was `690bfec552435de741d62e5e8266cd4103bf9c70bf14193ce4dd6372904ea195`, and its `--version` reported 1.0.0, that revision, Bot API 1.4.0 and a JDK 11 minimum.

Later commits of the release-preparation change touched only documentation, release tooling and workflows, not the runtime or command sources. The four sample jars were copies whose hashes matched the LiteRumble collection originals before and after, so [the read-only collection rule](../constraints/C-007-rumble-jars-are-read-only.md) held.

A Claude Code agent operated and observed the GUI at the maintainer's direction, as for AN-717. It used screen captures and synthesized mouse and keyboard input. The maintainer released the screen for the walkthrough. Their GUI configuration was backed up, two of their bot roots were disabled during the run so that only generated bots were selectable, and the original file was restored after the GUI closed.

## Observations

1. The jar wrapped the four sample jars into each of two bot roots, `Tank Royale bots` and `Tank Royale bots 2` under `run-1.0.0`: four imports, no failures.
2. Both roots were added through Indstillinger > Bot-rodmapper > Tilføj, the Danish form of the guide's Config > Bot Root Directories > Add.
3. **Solo battle.** Walls and SpinBot connected with their original jar metadata. After 10 rounds Walls had 1164 points with 481 bullet damage, and SpinBot had 65 points with 64 bullet damage.
4. **Team battle.** Two complete five-member MyFirstTeam entries, one from each root, booted and connected as MyFirstTeam members. After 10 rounds the two team rows had 15521 points with 6423 bullet damage and 11999 points with 6307 bullet damage, so the droids received orders and fired.
5. After the GUI closed, no bot process was left running.
6. **Runner battles.** The same bot roots then ran with the published Tank Royale 1.4.0 runner, whose SHA-256 `02f6d1d8e9346a4aeae1b91e7abb278c98ac1f1d30c605f867758566f5f327cf` matches the release's `SHA256SUMS`. After 10 rounds Walls had 1171 points with 493 bullet damage and SpinBot 50 with 48. The two MyFirstTeam entries had 14750 points with 6441 bullet damage and 12279 with 5910.

The GUI placed the team result window behind its main window. The agent raised it to capture it; this is a Tank Royale GUI window-ordering detail, not a bridge behavior.

[The evidence archive](AN-719-release-1-0-0-gui-walkthrough.zip) holds the jar hash, version output, the commands run (the jar was run from its own path containing spaces), wrap logs, GUI screenshots and the runner battle results. Its SHA-256 is `8c1a601b605311e44bf4c91978b662c3e318b5f2b95dad871464222ae97ca1df`.

## Limits

Only Windows was exercised, on a prepared host. Each battle was 10 rounds with sample robots, so the results say nothing about failure frequency or score parity. The release jar that is finally published will be built from a later revision. Because the runtime and command sources are unchanged, that jar differs only in its recorded revision, and the release procedure's own build, smoke test and SHA-256 checks apply to it.
