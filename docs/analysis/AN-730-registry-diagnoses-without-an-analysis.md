---
id: AN-730
type: analysis
status: active
links: [P-001, M-155, PDR-003]
title: Four bridge causes in the parity registry were diagnosed and repaired without an analysis of their own
provenance: inferred
reversal-cost: low
---

# Registry diagnoses without an analysis

## Finding and consumer

Four bridge-owned causes in the parity registry's diagnosis events are described by no analysis. Each was diagnosed during a registry sweep and repaired by a commit, and the registry records the diagnosis and the retest, but no analysis says what the difference was. This analysis describes them from the registry and the repair commits so that the deviation register (`M-155`) can cite a description for each.

| Cause | Subject | What differed from Classic | Repair |
|---|---|---|---|
| `classic-event-time-alignment` | `teamrumble/Krabb.sliNk.SlartibartfassTeam_0.5.jar` | Scan and message events carried Tank Royale's one-based turn number instead of Classic's time, so a robot that keys its history by event time saw values Classic never produces. | `14d5aba`, in `CH-023` |
| `classic-stop-overwrite-explicitly-rejected-by-bridge` | `meleerumble/jaybot.bots.Oddball_4.0.jar` | `stop(true)`, which Classic accepts to overwrite a stored stop, was rejected by the bridge instead of being routed to the matching Bot API method. | `55de3fc`, in `CH-020` |
| `legacy-author-metadata-exceeds-bot-api-limit` | `meleerumble/dummy.mini.Scimitar_1.01.jar` | The robot's author metadata was longer than the Bot API accepts, so the generated bot failed to start, where Classic ignores the length. | `bab9a5f` |
| `packaged-data-resources` | `roborumble/bvh.fry.Freya_0.82.jar` and four other robots | Data files packaged in the robot jar were not available through `getDataFile`, where Classic copies them into the robot's data directory. | `28d4a79`, in `CH-017` |

## Observation

The causes, owners and subjects are read from `compat-test/parity-registry.json`. The repairs are read from the registry's retest records and the commits named above. The packaged-data subjects all pass after the repair. SlartibartfassTeam and Oddball remain unresolved for other signatures recorded on the same subjects, and Scimitar's latest observation predates the repair.

## Limits

This analysis does not rerun any subject. It records what the registry and the commits already show, and it does not say whether a test proves each repair; the deviation register records that.
