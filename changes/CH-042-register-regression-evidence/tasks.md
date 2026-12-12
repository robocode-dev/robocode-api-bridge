---
id: CH-042-tasks
type: tasks
status: open
links: [CH-042]
title: Tasks for the register regression evidence
---

# Tasks

- [x] Add criteria API-011 and API-012 to CAP-003, EVT-018 to CAP-001, TEAM-004 to CAP-006, PKG-012 and PKG-013 to CAP-009, and FIO-006 to CAP-004.
- [x] Prove that a bullet's hit callback waits until the firing call has returned the bullet, with positive and negative Unit tests (serves EVT-018).
- [x] Prove the Classic time on bullet-missed, bullet-hit, hit-by-bullet and bullet-hit-bullet events (serves API-011).
- [x] Prove that a fired bullet is the same object in its later events, for both `setFire` and blocking `fire()` (serves API-012).
- [x] Prove that `getOthers()` and the status count living teammates and fall as robots die (serves TEAM-004).
- [x] Prove the run-loop rewrite on a terminal `do ... while (true)` loop and on a robot type without `getEnergy()` (serves PKG-012).
- [x] Prove the wrapper's JSON escaping, UTF-8 encoding and author trimming and length limit (serves PKG-013).
- [x] Prove the pre-1.8.2 missing data file behaviour and its newer counterpart (serves FIO-006).
- [x] Revert each fix in turn and confirm its test fails; restore the fix.
- [x] Close the entries in the register with their tests, keep the two that stay open with their reason, and regenerate the evidence manifest.
