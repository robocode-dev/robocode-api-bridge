---
id: IDR-013
type: decision
status: inferred
author: agent
accepted-by: []
links: [CAP-010, IDR-012, REG-001, AN-735, AN-736, AN-737]
title: The bridge counts a robot's threads by the class loader its run thread passes on, not by a thread group of its own
---

# IDR-013 — The bridge counts a robot's threads by the class loader its run thread passes on

## Decision

The bridge applies Classic 1.12.0's thread limit by counting the live threads in the robot's run thread's group that carry the robot's class loader as their context class loader, leaving out the run thread, the Bot API's HttpClient threads and the robot's threads from earlier rounds. The run thread gets the robot's class loader as Classic's run thread does, and so does the thread that creates the robot, while it creates it, so every thread the robot starts inherits it (`CAP-010`, `SBX-005`).

## Context

Classic counts the threads of a thread group it creates for each robot, which holds the robot's run thread and every thread the robot starts (`RobotThreadManager.checkThreadCount`, [AN-735](../analysis/AN-735-classic-sandbox-without-securitymanager.md)). On the bridge, the robot's code runs on the thread the Tank Royale Bot API starts each round. That thread sits in the JVM's main group next to the Bot API's HttpClient threads, whose number changes during a battle ([AN-737](../analysis/AN-737-robot-thread-count-measured.md)). The Bot API refuses a turn sent from any other thread than its own, in every release from 1.4.0 on, so the bridge cannot move the robot to a thread in a group of its own.

## Why this way

The class loader is a mark Classic already gives the robot's threads, and Classic's verifier refuses a robot class that reads or changes a context class loader, so a robot cannot change the mark of a thread it has. The count needs no change to the Bot API and no change to which thread runs the robot. In battles, a robot that starts no threads counted none in every turn, and none of the rumble robots that start threads was stopped (`AN-737`).

## Alternatives not chosen

Counting the run thread's whole group, as Classic does, would count the Bot API's threads and stop robots that start one or two threads. Running the robot's code on a thread the bridge creates in a group of its own would follow Classic most closely, but every turn would have to be passed to the Bot API's thread, and the Bot API would still run event handlers on its own thread, so threads started in a handler would not be counted. Leaving the limit unported and recording it as a deliberate difference was the maintainer's other option.

## Consequences

The JDK's HttpClient creates its threads without inheriting thread locals. On JDK 11 and 17 such a thread still gets its creator's context class loader, and on JDK 24 and 25 it does not (`AN-737`), so on the older JDKs a worker started by a send from the robot's thread can carry the mark; the bridge leaves out threads named as HttpClient names its threads. A thread the robot starts through a JDK pool whose threads are created by another thread does not carry the mark and is not counted; Classic counts such a thread only when the pool creates it on a robot thread. From JDK 19 on, a thread created without inheriting thread locals gets the system class loader instead of its creator's, and Classic's verifier refuses neither way of creating one, so a robot that creates its threads that way on such a JDK escapes the count, which Classic's group count would not; the robots in the rumble collection were written for older Java and do not. Threads from an earlier round are interrupted when the next round starts rather than when the round ends, as Classic interrupts them, and nothing is counted between a round's end and the next round's start, when the Bot API's next run thread can carry the mark before it is the run thread.

## Approval

Flemming N. Larsen chose on 2026-12-17 to count by the class loader mark, before `CH-045` was proposed.
