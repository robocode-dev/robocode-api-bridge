---
id: CH-045
type: change
status: open
links: [G-001, REG-001, CAP-010, IDR-012, AN-735, AN-736]
title: Limit a robot's threads as Classic 1.12.0 does, by counting them every turn
---

# A limit on a robot's threads

## Why

Classic 1.12.0, the bridge's reference version, counts the threads of each robot every turn and stops a robot that has more than five besides its run thread: it prints "SYSTEM: Robots are only allowed to create up to 5 threads!", punishes the robot as for any security violation and interrupts its extra threads (`RobotThreadManager.checkThreadCount`, [AN-735](../../docs/analysis/AN-735-classic-sandbox-without-securitymanager.md)). CH-044 ported the rest of Classic's sandbox and left the count to this change, so the deviation register lists it as open (`robot-threads-not-limited`). The maintainer chose to follow Classic 1.12.0 without exceptions ([IDR-012](../../docs/decisions/IDR-012-follow-classic-1-12-0-sandbox-without-exceptions.md)).

Classic counts the threads in the robot's own thread group. The bridge cannot give a robot its own group. The robot's code runs on the thread the Tank Royale Bot API starts each round, and the Bot API refuses a turn sent from any other thread (`BaseBotInternals`, the same in 1.4.0 and 1.5.0). A spike on 2026-12-17 ran `ak.Fermat` through the bridge with a temporary probe that listed the robot thread's group every turn: the group was the JVM's `main` group and held `main`, the Bot API's HttpClient selector and a varying number of HttpClient workers next to the robot's own threads. Counting that group as Classic does would stop robots that start one or two threads.

The maintainer chose on 2026-12-17 to mark the robot's threads instead. Classic gives the robot's run thread the robot's class loader as its context class loader, and a thread inherits its creator's context class loader, so every thread the robot starts carries that mark. Classic's verifier, which the bridge already runs, refuses a robot class that reads or changes a context class loader, so a robot cannot remove the mark.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode (`G-001`); no plan milestone covers it.

## What changes

- **The robot's run thread carries the robot's class loader** as its context class loader each round, as on Classic.
- **A per-turn count.** Before every turn the robot sends, by `execute()` or by a blocking call, the bridge counts the live threads in the run thread's thread group that carry the robot's class loader, leaving out the run thread itself, the Bot API's HttpClient threads, which on JDKs before 21 can inherit the mark when a send from the robot's thread starts one, and threads left from earlier rounds. When more than five remain, the robot is punished as Classic punishes it, with Classic's message, and the counted threads are interrupted.
- **Threads from an earlier round.** Classic interrupts a robot's threads when its round ends and gives the robot a fresh thread group, so threads from an earlier round never count again. The bridge interrupts them when the next round starts and leaves out any that still run.
- **Criteria in `CAP-010`:**
  - **SBX-005** (Unit): a robot with more than five threads besides its run thread is stopped with Classic's message and its threads are interrupted, and a robot with five, or with threads from an earlier round, or next to the Bot API's own threads, is not.
  - **SBX-006** (Integration): Classic's `ThreadLimitAttack` test robot is stopped on both engines, and `ThreadsWithinLimit` is not.
- **Decision.** `IDR-013` records that the bridge counts a robot's threads by the class loader mark, because the Bot API owns the robot's thread and its group.
- **Register.** `robot-threads-not-limited` closes, with SBX-005's and SBX-006's tests. The guide's compatibility limits and the CHANGELOG stop listing it.
- **Documentation.** CAP-010's README and design describe the count, and IDR-012's consequences stop calling the thread limit open.

## Challenge

The assumption most likely to fail is that no thread the bridge or the Bot API needs carries the robot's mark, other than the HttpClient threads left out by name. If one does, the count stops an honest robot, which is worse than not counting. The cheapest test is the spike already run, repeated with the mark set: a robot that starts no threads, such as a sample robot, must count zero in every turn of a battle, on the JDK the harness uses. A count above zero for such a robot stops the change until the extra thread is understood.

The credible alternative was to move the robot's code onto a thread the bridge creates in a group of its own, which is how Classic counts. It would rebuild the bridge's threading, and the Bot API would still run event handlers on its own thread, so threads started in a handler would escape the count. Leaving the limit unported and making the difference deliberate was the other alternative; the maintainer chose to port it.

An implementation could meet every criterion and still fail the maintainer if a rumble robot that starts threads within Classic's limit were stopped on the bridge. `AN-736` names the few robots that start threads; the guard is to run them on the bridge before the handoff and check that none is stopped unless it starts more than five.

## Identity allocation

`CH-045`, `SBX-005`, `SBX-006` and `IDR-013` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
