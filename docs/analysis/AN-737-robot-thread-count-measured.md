---
id: AN-737
type: analysis
status: active
links: [IDR-013, CAP-010, AN-735, AN-736]
carried-by: [IDR-013, REG-001]
title: On the bridge a robot's thread shares the JVM's main group with the Bot API's threads, the class loader mark counts only the robot's own threads in battles, and none of the rumble robots that start threads exceeds Classic's limit
provenance: inferred
reversal-cost: low
---

# Measuring the robot thread count

## Finding and consumer

The risk: Classic 1.12.0 counts the threads in a robot's own thread group, and the bridge counts the threads that carry the robot's class loader instead (`IDR-013`). Either way of counting could stop an honest robot, if the bridge or the Bot API owns threads that are counted as the robot's. The measurements below were made on 2026-12-17, with temporary probes in the bridge that were not committed, through the tier-3 harness's conformance mode (`compat_test.py --conformance <jar> --engine tr`), which runs the bot on the `java` on the path, JDK 25, against the harness's default Tank Royale runner.

- **The robot's thread is not alone in its group.** A probe listed the robot thread's thread group at every turn of a battle of `ak.Fermat`. The group was the JVM's `main` group, and besides the robot's threads it held `main`, the Bot API's `HttpClient-1-SelectorManager` and a varying number of `HttpClient-1-Worker-<n>` threads. Counting the group as Classic counts its own would count those threads as the robot's.
- **The class loader mark counts only the robot's threads.** With the count of CH-045 in place, a probe printed the count whenever it changed. `jk.micro.Cotillion`, which starts no threads, counted none in every turn. `ak.Fermat` and `jasolo.Sonda` counted one thread in each round, and a thread from an earlier round was not counted again in the next.
- **No rumble robot that starts threads exceeds the limit.** The robots `AN-736` names as starting threads (`TNT.TNT`, `ak.Fermat`, `dam.MogBot`, `florent.XSeries.X2`, `florent.test.Toad`, `jasolo.Sonda`, `rapture.Rapture`, `seed.Anastasia` and `techdude.forest.FlamingForest`) each ran ten rounds against a copy of itself on the bridge. None was stopped for its threads, and none printed a `SYSTEM:` message.
- **On older JDKs the Bot API's threads can carry the mark.** The JDK's HttpClient creates its threads without inheriting thread locals. A small program set a context class loader on its main thread and created one thread that way and one the ordinary way. On JDK 11 and 17 both threads got the main thread's context class loader; on JDK 24 and 25 only the ordinary one did. So on JDK 11 and 17 an HttpClient worker started by a send on the robot's thread can carry the robot's mark, which is why the count leaves out threads named as HttpClient names them.

The consumer is `IDR-013`, whose reasons rest on these measurements.

## What was not established

The battles ran on JDK 25 only, so the HttpClient case was not seen in a battle on JDK 11 or 17. Which JDK release first stopped giving such a thread its creator's context class loader was not narrowed down beyond lying after 17 and by 24. Classic was not run for the robots above, since none was stopped on the bridge.
