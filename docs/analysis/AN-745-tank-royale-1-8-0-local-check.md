---
id: AN-745
type: analysis
status: active
links: [CAP-001, CAP-006, CAP-008, CAP-007, AN-740, AN-742, AN-743, AN-744]
carried-by: [REG-001]
title: With a local build of Tank Royale 1.8.0, imported teams get a leader, newer scans interrupt handlers and the gun is ready in Classic's turn, while hits on teammates gave points until they were corrected
provenance: inferred
reversal-cost: low
---

# The bridge with a local build of Tank Royale 1.8.0

## Finding and consumer

Tank Royale 1.8.0 removes several differences from Classic that the bridge could not remove by itself. The first member of a team is a leader with 200 energy, and its teammates lose 30 energy when it is destroyed. The gun is ready again after as many turns as on Classic. With the new Bot API a newer scan interrupts a scan handler that allows it. The bridge needs no code for these. It does need code for two rules that Tank Royale has corrected but Classic robots expect or count on: the radar that follows an independent gun, and the number of others after a team robot's own death.

One difference had not been noticed before: Tank Royale gave a team points for hitting its own members. It has been corrected before the release. The consumers are the deviation register, the guide and the changelog.

## Conditions

The battles ran on 2026-12-28 and 2026-12-29 on the maintainer's Windows 11 machine, with Classic 1.12.0 on Java 17. The runner and the Bot API were built from Tank Royale's main branch at `c8b7890f6`, before 1.8.0 was published. The published release is checked below. A robot sweep ran on the same machine at the same time.

## Observations

| Measured | Classic | Tank Royale 1.8.0, local build |
|---|---|---|
| Start energy of a team's first member, another member and a droid | 200, 100, 120 | 200, 100, 120 |
| Energy a living droid loses when its leader is destroyed | 30 | 30, or what it has left |
| Turns from a shot of power 3, 2 and 1 to the next | 16, 14, 13 | 16, 14, 13 |
| Scan handlers interrupted after `setInterruptible(true)` | 44 of 44 | 44 of 44 |
| Scan handlers interrupted after `scan()` | 43 of 43 | 43 of 43 |
| Other scan handlers interrupted | 0 of 44 | 0 of 44 |
| An event that comes during a handler's blocking call, against the turn's `run()` | event first | event first |

The last row decides a test of the bridge. It expected `run()` to go on before a message that had come while a handler was slow. Classic's `EventManager.processEvents` goes on with its queue until nothing is left in it, and the battle shows the same, so the test was corrected.

In the team battle the leader is shot by its own teammate. The fixture's scores were 1539 and 1206 on Tank Royale against 630 and 660 on Classic. Tank Royale's `ScoreTracker` counted a hit by a bullet or by ramming without asking whether the two robots are teammates. Tank Royale has since corrected it on its main branch (`a0c80a0f3`), before 1.8.0 was published. With a build of that, a battle of ten rounds gave one team 120 points for bullet damage and 24 for destroying a robot on each engine, and the other team none, from bullets that hit an enemy.

The test of late statuses (`EVT-020`) allowed a robot on the bridge to miss five turns, because the older Bot API sometimes answered a turn twice (AN-744). With the new Bot API it passed five times in a row without that allowance, on a machine that ran other battles meanwhile, so the allowance was removed.

The whole two-engine suite passed with the local runner and Bot API. With the published 1.7.0 runner and the local Bot API everything passed except one run of the differential observer, and the leader test, which skips there. In that run the record of `sample.SpinBot` from Classic had no start of the first round, while the bridge's had all five. It did not come back in eight repeats, and its cause is not known.

## Rules that depend on the server's version

- **Radar.** Classic takes the body's turn from the radar when the gun is independent of the body and the radar follows the gun. Servers up to 1.7.0 do the same and later ones do not, so the bridge does it for the later ones.
- **Others after death.** Servers up to 1.7.0 count a destroyed bot's living teammates as its enemies, and later ones do not. The bridge adds the living teammates itself on the later ones.

The bridge first read the server's version for both. On 2026-12-31 the maintainer chose to require Tank Royale 1.8.0 instead ([PDR-011](../decisions/PDR-011-require-tank-royale-1-8-0.md)), so it now always follows the later servers' rules.

## The published release

On 2026-12-31 the two-engine suite ran twice with the published 1.8.0 runner and Bot API, while the maintainer used the machine for other work. Every test passed in at least one of the two runs, and one failed in each:

- **Robot with too many threads (`SBX-006`), first run.** Neither of the two robots in the battle was stopped, in any of five rounds. The battle completed, and the consoles held nothing after the connection. The test then passed five times in a row, in 42 battles of one round with up to twelve at a time, and in the second run. The bridge counts the threads in every turn, so one slow turn does not explain it. The cause is not known, because the test did not keep the battle's log. It does now.
- **Scans in a melee (`EVT-010`), second run.** One robot reported 11 scans in a turn with 9 opponents. It counted from one status to the next, and a robot that was too slow for a turn gets that turn's scans but no status for it. The robot now counts by the scans' own time, and the test passed, with 8 as the highest count. Five repeats with the old counting had passed as well.

After the minimum was raised, the suite ran a third time the same day. One test failed (`TEAM-002`, messages during blocking calls), on Classic and not on the bridge: a receiver there missed a turn, and Classic then delivered a message in another order than the test expects. It passed five times in a row afterwards. A robot that misses a turn also moves some units further before it stops, on Classic too: one run measured 63 where the others gave 60. The test of a stopped robot (`ROUTE-022`) allows for that. So every test has passed with the published release, though no single run was without a failure.

A gun test run against the published 1.7.0 server showed the warning about an old server in the console of both robots (`ROUTE-025`).

Tank Royale 1.8.0 also takes 1 energy from every robot in each turn after 450 turns without a hit (`INACTIVITY_DAMAGE` in the server's `rules.kt`), where older versions and Classic take 0.1. That is a new difference from Classic, made on purpose so that such rounds end sooner.

Its server also corrects how robots move and ram, which the bridge cannot do for older servers. Up to 1.7.0 a robot turns after it has moved instead of before, can brake by more than 2 units in a turn when it changes direction, and loses 0.6 energy instead of 1.2 when two robots drive into each other.

## What still differs

Read in the server's code at the same revision: a battle in which everyone scores zero still ranks everyone zero, two robots that destroy each other last can still both be told that they won, and only hits by bullets count as activity. Tank Royale 1.7.0 introduced a longer time limit for the first turn, 300 ms by default, which is still less than Classic gives.
