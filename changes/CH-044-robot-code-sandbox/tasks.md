---
id: CH-044-tasks
type: tasks
status: open
links: [CH-044]
title: Tasks for the robot code sandbox
---

# Tasks

- [ ] Spike the robot class loader: load a sample of rumble robots, including heavy and team robots, through a child class loader in a tier-1 test, and measure their load time (SBX-002)
- [ ] Copy Classic 1.12.0's `RobotClassRewriter` and `RobotClassVerifier` into the runtime with their EPL 1.0 headers, and record the licensing in `PDR-010` and the bridge's licensing note (SBX-001, SBX-002)
- [ ] Add the robot class loader: rewrite, then verify, then define; move the `run()` loop rewrite into it; refuse a class with Classic's message (SBX-001, SBX-002)
- [ ] Port Classic's checked classes into `robocode.util` with a bridge-side check service for the data and class directories (SBX-003)
- [ ] Disable a robot after a security violation or a refused class, with Classic's `SYSTEM:` messages (SBX-001, SBX-003)
- [ ] Change the wrapper and the bot's class path so the robot loads only through the robot class loader (SBX-001, SBX-002)
- [ ] Write CAP-010 with SBX-001 to SBX-004 and their positive and negative tests (SBX-001, SBX-002, SBX-003, SBX-004)
- [ ] Add the tier-2 conformance case with Classic's attack robots and an honest robot, and prove `FIO-004` with it (SBX-004, FIO-004)
- [ ] Write `IDR-012`; update the register entries; update CAP-004, C-005, the architecture overview, the guide and the CHANGELOG
- [ ] Run tier 1, tier 2 and the tier-3 regression watch list, and compare heavy robots' load time before and after
