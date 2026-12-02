---
id: AN-720
type: analysis
status: active
links: [P-002, M-153, CAP-009, CAP-006, IDR-010, C-002, AN-719, C-007]
title: The 1.0.0 jar on the Tank Royale 1.5.0 Bot API passes conformance and the GUI and runner walkthrough with Tank Royale 1.5.0
provenance: inferred
reversal-cost: low
---

# Tank Royale 1.5.0 evidence for 1.0.0

## Finding and consumer

Tank Royale 1.5.0 was released on 2026-12-01. The maintainer decided that the bridge's 1.0.0 embeds the Tank Royale 1.5.0 Bot API and requires Tank Royale 1.5.0. [The managed-bot-root decision](../decisions/IDR-010-stage-collections-in-a-managed-bot-root.md) says such a change of the minimum needs refreshed startup and team evidence. This record provides that evidence for the publication milestone of [the distribution plan](../plans/P-002-build-distribution-and-bot-acquisition.md).

The change caused no conformance failure. The full two-engine conformance suite passes with the published Tank Royale 1.5.0 runner and Bot API. A jar built on Bot API 1.5.0 completes solo and grouped-team battles in the Tank Royale 1.5.0 GUI and runner. That satisfies [the requirement that the Bot API and the server be compatible](../constraints/C-002-bot-api-protocol-compatibility.md) for the pair the release ships. It does not establish Classic parity, and it does not authorize publication.

## Conditions

All runs took place on 2026-12-02 on the prepared Windows 11 Pro 10.0.26300 host used for [the earlier walkthrough](AN-719-release-1-0-0-gui-walkthrough.md), with Eclipse Temurin JDK 25.0.1. The published artifacts matched the Tank Royale 1.5.0 release's `SHA256SUMS`:

- `robocode-tankroyale-runner-1.5.0.jar`: `c61e3d32c6af1de2c27572f37a09c794417833f523515953c96878ebaab58bc3`
- `robocode-tank-royale-gui-1.5.0.msi`: `6423f0c07c01421701f78e64ee40e8d522b00c5125ac37bb92dc28687bb866f6`

Maven Central's `robocode-tankroyale-bot-api-1.5.0.jar` had SHA-256 `a7d0229942111376a9fc645b8622d71258a4ad31ed9ffea1d4a15249bb45dfdc`. At the maintainer's direction the installed Tank Royale GUI was upgraded from 1.4.0 to 1.5.0 with that MSI.

The jar was built from revision `c74e324` with no uncommitted changes. Its SHA-256 was `f33242703e650c83d2567955afc99b2777f1b72e3ceec96497246382f8126a4b`, and `--version` reported Bot API 1.5.0 and Tank Royale minimum 1.5.0. Later commits in the change touch documentation only. The sample robot jars kept their hashes, so [the read-only collection rule](../constraints/C-007-rumble-jars-are-read-only.md) held.

As before, a Claude Code agent operated and observed the GUI at the maintainer's direction while the maintainer had released the screen. The maintainer's GUI configuration was backed up, two of their bot roots were disabled during the run, and the configuration was restored afterwards.

## Observations

**Unit and package tests.** The runtime and command tests pass on Bot API 1.5.0. That includes Classic API coverage and the package tests, with the command running on JDK 11.

**Two-engine conformance.** The full tier-2 suite ran 47 tests with the published 1.5.0 runner and Bot API. All passed and none was skipped. That covers team membership, classic team names, message delivery during blocking movement, directed-recipient isolation and droid behavior.

**Runner battles.** The jar wrapped the four sample jars into each of two bot roots under `run-1.5.0`, with four imports and no failures each. With the published 1.5.0 runner:

- A 10-round Walls vs SpinBot battle ended 849 to 336 points, with bullet damage 365 and 146.
- Two MyFirstTeam entries ended 17365 to 9654, with bullet damage 7113 and 5192.

**GUI battles.** In the Tank Royale 1.5.0 GUI, both roots were added through Indstillinger > Bot-rodmapper:

- The solo battle ended 741 to 268 points, with bullet damage 335 and 80.
- In the team battle, all five members of each entry connected as MyFirstTeam members. It ended 14129 to 12330, with bullet damage 5927 and 5723, so the droids fired.
- No bot process remained after the GUI closed.

[The evidence archive](AN-720-tank-royale-1-5-0-walkthrough.zip) holds the jar hash, version output, the commands, wrap logs, runner results and GUI screenshots. Its SHA-256 is `d0694181c214d283aef26bac88a86683afd8ffca53e0fdce37b1d935fd5837fa`.

## Limits

Only Windows was exercised, on a prepared host, with sample robots for 10 rounds per battle. Tank Royale 1.4.0 is no longer a supported runtime for this bridge, and no evidence was gathered for it with the 1.5.0 Bot API.
