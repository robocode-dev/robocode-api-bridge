---
id: CH-029
type: change
status: open
links: [P-002, M-147, M-150, M-152, G-003, ADR-003, PDR-007]
title: Plan legacy-robot import from a folder or LiteRumble in the Tank Royale GUI, with bridge problem reports
---

# Plan legacy-robot import in the Tank Royale GUI, with bridge problem reports

The maintainer wants a Tank Royale GUI user to get legacy robots in two ways: from a folder they already have, or downloaded from LiteRumble (https://rumble.robowiki.net/). The GUI should then run the bridge on them, run them in battles, and let the user report a problem with the bridge as its own kind of issue. The distribution plan already has the GUI milestone (M-150) and an acquisition investigation (M-147), but neither promises this flow or a problem report. This change revises the plan only. It changes no code.

## What changes

- **M-152, release preparation:** gains a structured GitHub issue form for bridge problems. The guide already sends users to the bridge's issues, so 1.0.0 should ask for the versions, Java, robot jar and logs that a report needs.
- **M-147, bot acquisition:** becomes a command capability. The bridge's command can fetch LiteRumble participants' robot jars into the user's own local collection, as far as the investigation finds this feasible and permitted. A program can then drive the same command the GUI uses. Nothing is redistributed by the bridge project.
- **M-150, GUI use:** gains the concrete GUI flow:
  1. choose a local folder or LiteRumble as the source;
  2. import through the bridge;
  3. select the legacy robots for a battle like any other bot;
  4. open the bridge's problem form, prefilled with the facts it needs.

  The Tank Royale side is delivered in the Tank Royale repository.

The command and artifact keep the name `robocode-api-bridge`, which the versioning decision makes stable from 1.0.0. The GUI may present the action under its own label.

## Challenge

The assumption most likely to fail is that LiteRumble's participant lists can be used for automated download in a way the robowiki operators and robot authors accept. The credible alternative is that the GUI only imports from a local folder, with a documented manual way to fetch jars. The cheapest useful test is M-147's own investigation: read the participant lists and the site's terms, try a small polite fetch, and ask the operators if that is unclear. If automated download is not acceptable, M-147 delivers the documented manual path instead and M-150 drops the LiteRumble source. The folder route and the problem report do not depend on it.

A GUI flow could meet every criterion and still fail users if it hid why a robot did not import or run. The problem report must therefore carry the import summary and the failing jar's identity, not just versions.

The repository has no vision artifact. This change proceeds under the goal of making legacy robots easy to obtain, wrap and run on Tank Royale (G-003).
