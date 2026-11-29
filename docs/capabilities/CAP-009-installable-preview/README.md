---
id: CAP-009
type: capability
status: draft
links: [G-003, G-001, P-002, C-007]
goal: G-003
title: Installable bridge and existing-robot setup
provenance: inferred
reversal-cost: low
---

# Installable bridge and existing-robot setup

People with existing Classic Java robot jars can download the bridge's executable jar, find their collection, and create a Tank Royale bot root without development tools or a Classic runtime. The jar carries the runtime and Tank Royale Bot API it installs, their license notices, its version and source revision, and the hashes of its embedded libraries; the same artifacts have Maven Central coordinates for publication. The command discovers conventional Classic installations, reads rumble repository settings and asks when a source cannot be selected unambiguously.

Source collections stay unchanged. Generated bots and their learned data live in a separate output root. Repeated imports preserve learned data, identify duplicate inputs by content and refuse conflicting generated identities or incomplete teams. [The user guide](../../../guide/README.md) explains installation, first battles and recovery.

This capability proves release-artifact assembly and setup. A completed battle is not proof of Classic behavioral parity; the compatibility campaign owns that evidence. The release milestones own the maintainer walkthrough and the publication decision.

## Corpus activation

The implemented package criteria have executable evidence. Capability activation remains pending human verification of the inherited high-cost source-collection constraint (C-007); this does not replace the separate preview-readiness walkthrough.
