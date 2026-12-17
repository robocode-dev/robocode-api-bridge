---
id: CH-045-tasks
type: tasks
status: open
links: [CH-045]
title: Tasks for the robot thread limit
---

# Tasks

- [x] Write SBX-005 and SBX-006 in CAP-010's criteria, and IDR-013
- [x] Give the robot's run thread the robot's class loader each round, and interrupt threads left from earlier rounds (SBX-005)
- [x] Count the robot's threads before every turn it sends and punish more than five as Classic does (SBX-005)
  - [x] Unit tests, positive and negative, with real threads (SBX-005)
- [x] Check that a robot starting no threads counts zero in a real battle
- [x] Run Classic's ThreadLimitAttack and ThreadsWithinLimit on both engines in SandboxConformanceTest (SBX-006)
- [x] Run the rumble robots AN-736 names as starting threads on the bridge and check none is stopped unless it starts more than five
- [x] Close `robot-threads-not-limited` in the register; update the guide's limits, the CHANGELOG, CAP-010's README and design, and IDR-012
