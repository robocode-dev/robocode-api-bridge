---
id: CH-044-tasks
type: tasks
status: open
links: [CH-044]
title: Tasks for the robot code sandbox
---

# Tasks

- [x] Spike the robot class loader: load a sample of rumble robots, including heavy and team robots, through a child class loader, and measure their load time (SBX-002). Done as a scratch spike over the whole rumble collection rather than a tier-1 test, since the collection is not part of the build: every robot loaded and ran its constructor as before except the ones AN-736 names, and preparing classes before the battle kept turn-time loading at its old cost
- [x] Copy Classic 1.12.0's `RobotClassRewriter` and `RobotClassVerifier` into the runtime with their EPL 1.0 headers, and record the licensing in `PDR-010` and the bridge's licensing note (SBX-001, SBX-002)
- [x] Add the robot class loader: rewrite, then verify, then define, with the robot's own class files (its jar and the bot directory) prepared before the battle; keep the `run()` loop rewrite at wrap time, in the loader's first root; refuse a class with Classic's message (SBX-001, SBX-002)
- [x] Port Classic's checked classes into `robocode.util` with a bridge-side check service for the data and class directories (SBX-003)
- [x] Disable a robot after a security violation or a refused class, with Classic's `SYSTEM:` messages (SBX-001, SBX-003)
- [x] Change the wrapper and the bot's class path so the robot loads only through the robot class loader (SBX-001, SBX-002)
- [x] Write CAP-010 with SBX-001 to SBX-004 and their positive and negative tests (SBX-001, SBX-002, SBX-003, SBX-004)
- [x] Add the tier-2 conformance case with Classic's attack robots and an honest robot, and prove `FIO-004` with it (SBX-004, FIO-004)
- [x] Write `IDR-012`; update the register entries; update CAP-004, C-005, the architecture overview, the guide and the CHANGELOG
- [x] Run tier 1, tier 2 and the tier-3 regression watch list, and compare heavy robots' load time before and after. Tier 1 is green. Tier 2 passed except three timing-sensitive cases (`TEAM-002` blocking and stalled receiver, and the observer's invariant I1), which failed only under heavy load from other programs on the machine and failed the same way on main under the same load. The watch list has no recorded baselines, so it gave no verdict; its scores showed no robot moved by the sandbox, and `ag.Gir`, the one watched robot with a raw write, scored as on main without a security message. The comparison found that preparing every class under the bot directory's parent directories added about five seconds to each bot's start; the loader now prepares only the robot's own class files ahead of the battle, and the start time is back to main's
