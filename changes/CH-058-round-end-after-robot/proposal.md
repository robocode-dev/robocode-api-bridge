---
id: CH-058
type: change
status: open
title: Tell a robot that the round has ended only when its other code has stopped
links: [G-001, CAP-001, AN-731, AN-752]
---

# CH-058: Tell a robot that the round has ended only when its other code has stopped

## Why

On Classic, one thread runs all of a robot's code, so `onRoundEnded` and `onBattleEnded` never run while another of its methods does. On the bridge they can. The Bot API calls `onRoundEnded` on the thread of its server connection, and only afterwards stops the thread the robot runs on. A robot that is still working on its last turn then has two threads in its code at once. `gre.svman4.Morfeas` empties a list in `onRoundEnded`, and fails in some battles with a `ConcurrentModificationException` because it is going through that list at the same moment (`AN-752`). The guide and the deviation register (`round-end-handlers-on-network-thread`) name this as an open difference.

## What

- When a round or a battle ends, the bridge stops the robot's thread before it calls the robot's handler. It uses the Bot API's own way of stopping it, which the Bot API would use right after the handler.
- EVT-031 and EVT-032 in CAP-001 say so, with a unit test and a test on both engines.
- The register entry is closed, and the guide no longer names the difference.

The change is plan-less: it follows from the gaps found in `AN-752`.

## What stays as it is

- The Bot API waits at most one second for the robot's thread. A robot that calculates for longer than that in its last turn, without a blocking call, can still overlap. Waiting longer would hold back the server's messages, and with them the start of the next round.
- Tank Royale still gives the robot no turns after a round (`round-end-handler-has-no-more-turns`).
