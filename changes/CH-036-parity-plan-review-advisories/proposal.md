---
id: CH-036
type: change
status: open
links: [P-001, M-154, M-156, G-001]
title: Fix the observer milestone's branch threshold and fallback scope in the parity plan
---

# Fix the observer milestone's branch threshold and fallback scope

## Why

CH-033 added the systematic parity milestones `M-154` to `M-157` to [the parity campaign](../../docs/plans/P-001-bridge-parity-campaign.md). Its last review pass had no blocking findings and left two advisories about `M-156`, the differential observer. The maintainer asked for them to be settled before the campaign's work starts.

1. **The branch threshold can be chosen after the data is seen.** `M-156` starts with a spike that counts how many reported differences are real deviations and how many are noise, and a threshold decides whether the general comparison is built or the milestone falls back to targeted probes. The plan puts that threshold in the same analysis as the result and does not say it must be set first. A threshold written after the numbers can be argued backwards from them, so a reviewer could not tell an honest fallback from a convenient one.
2. **The fallback's scope differs between the table and the prose, and an out-of-scope row is put in the register.** The `M-156` row says the fallback covers every map row that is uncovered or partly covered; the "What would change this plan" paragraph says only uncovered rows. The row also records a row that is deliberately left unprobed in the deviation register (`M-155`), but the register holds known differences between Classic and the bridge. An unprobed row is a gap in coverage, not a known difference, and a "deliberate" register entry for it could hide an unmeasured surface from the guide's readers.

## What changes

The plan is revised; no other artifact changes.

- The `M-156` row requires the spike's analysis to state the threshold before the spike's battles run.
- The fallback in the `M-156` row marks a row it does not probe as out of scope on the map row itself, with the reason, not in the register.
- The `M-154` row allows a dimension to be marked out of scope with its reason, as well as covered or uncovered, so the map can carry that decision.
- The "What would change this plan" paragraph names uncovered and partly covered rows, as the table does.

`M-155`'s definition of the register is unchanged. No milestone is added, removed or reordered.

## Challenge

The assumption most likely to fail is that an out-of-scope mark on the map is as visible as a register entry. The map is a working instrument, while the register feeds the guide and changelog, so a surface marked out of scope on the map would not reach users. The credible alternative is to give the register a separate coverage-exclusion status. That would keep exclusions visible to users but mix two kinds of record in one list, which is what the advisory warned against. The cheapest test is to ask whether any exclusion is something a user could observe as different behaviour: if it is, it is a known difference and belongs in the register anyway under `M-155`'s own rule. The revision therefore keeps unmeasured surfaces on the map and measured differences in the register. The result that would revise it is an exclusion that turns out to hide a difference a robot can observe, which would then be entered in the register as open.

An implementation could meet every revised criterion and still fail the maintainer by marking awkward rows out of scope to finish `M-156` early. The reason each mark must carry is what a reviewer checks against that.

The repository has no vision artifact. This change proceeds under the goal of behavioural fidelity to Classic Robocode (`G-001`).

## Identity allocation

`CH-036` was allocated with `clue id next CH`, which uses the repository's `clue/id-allocator` branch on `origin`.
