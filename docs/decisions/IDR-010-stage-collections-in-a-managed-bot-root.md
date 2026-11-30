---
id: IDR-010
type: decision
status: inferred
author: agent
accepted-by: []
links: [CAP-009, P-002, ARCH-001, C-007, C-002, ADR-003, PDR-002]
title: Stage existing collections in a separate managed bot root
---

# Stage existing collections in a separate managed bot root

The bridge's command reads existing LiteRumble collections or Classic installations and stages unchanged jars into a separate managed bot root. Conventional location discovery and Classic's `BOTSREP` configuration help find a source; a missing or ambiguous result asks the user rather than selecting an arbitrary path. Noninteractive calls supply an unambiguous source. [The runtime topology](../architecture/README.md) places this command before the battle, with no dependency on starting Classic.

Keep generated bot directories directly below one output root because Tank Royale discovers direct children. Identify source jars by content, preserve learned data across package upgrades and track generated runtime files before replacing them. Generating directly into the original collection would mix transformed classes and launcher files into Classic's repository and tie upgrades to the user's measurement inputs, so the command uses a separate root. Its documented staging mode is the one exception: the compatibility harness and conformance tests own a staging directory, so the command generates beside those jars there, keeps no ownership state, and installs the runtime and Bot API the caller names. That lets development conformance use a Bot API built from the same Tank Royale revision as its runner (PDR-002) without a second wrapping entry point.

Pin the libraries inside the released command for reproducibility; it carries them as unmodified jar resources and checks their hashes before installing them. State a minimum Tank Royale version and compatible major separately from the exact versions tested; users can run newer compatible stable releases without replacing the package's libraries themselves. A change to the minimum or compatible major requires refreshed startup and team evidence. The full JDK is an end-user requirement while generated bots use Java source launching.
