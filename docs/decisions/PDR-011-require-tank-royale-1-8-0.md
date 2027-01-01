---
id: PDR-011
type: decision
status: inferred
author: agent
accepted-by: []
links: [P-001, CAP-006, CAP-008, CAP-009, C-002, IDR-010, PDR-008, AN-745]
title: The bridge requires Tank Royale 1.8.0
---

# PDR-011 — The bridge requires Tank Royale 1.8.0

## Decision

From version 1.2.0 the bridge supports Tank Royale 1.8.0 and every later 1.x release. It does not make up for the rules of older servers. When a battle runs on an older server, each robot says so in its console. Bridge 1.1.0 stays available for Tank Royale 1.4.0 to 1.7.0.

## Why

Tank Royale 1.8.0 corrects many rules that differed from Classic, most of them found with this bridge ([AN-745](../analysis/AN-745-tank-royale-1-8-0-local-check.md)). The bridge cannot make up for several of them on an older server, such as when the gun is ready again, how robots brake and ram, and that a team has a leader. Supporting those servers would mean code that depends on the server's version, two sets of known limitations and the two-engine tests on several servers, and the battles there would still differ from Classic. Tank Royale is free and simple to upgrade.

## Alternatives not chosen

Supporting Tank Royale 1.4.0 and later with a check of the server's version was built first and then removed for these reasons. Refusing to run on an older server would be clearer than a warning, but a battle there can still be useful, and the wrong scores have an explanation in the console.

## Consequences

The minimum is stated in the command's `compatibility.properties`, in the runtime's `ServerVersion`, in the guide and at the top of the changelog. Entries in the deviation register for faults of older servers no longer limit any user, and close where a bridge test proves the behaviour (`PDR-008`).

## Approval

Flemming N. Larsen asked on 2026-12-31 whether the newest bridge needs to work with anything but 1.8.0, and then chose to raise the minimum to 1.8.0 and to name the version 1.2.0.
