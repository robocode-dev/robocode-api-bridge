---
id: AN-738
type: analysis
status: active
links: [CAP-006, TEAM-002, AN-723, AN-725, AN-726, AN-733]
carried-by: [REG-001]
title: On a loaded machine a team robot that stalls receives the newest team messages before the older ones the bridge recovers, and Tank Royale 1.4.0 loses messages of a late sender
provenance: inferred
reversal-cost: low
---

# Out of order team messages after a stall, under load

## Finding and consumer

The stalled-receiver probe (TEAM-002) failed once in a full tier 2 run on the 1.1.0 release commit and passed in every repeat on an idle machine. Repeating it while all processors were busy reproduced two different failures. This analysis separates them and names the cause of each. Its consumer is the deviation register (REG-001), which gets one new open entry, and the decision whether to change the bridge or the probe.

1. **Out of order delivery, caused by the bridge.** A team robot that stalls for several turns receives every message sent to it, as AN-725 promised, but not always in the order they were sent. The messages the Bot API's queue still holds when the robot resumes are delivered first, and the older ones the bridge recovers are delivered afterwards. Classic loads all pending messages at the robot's next execution, in order. The mechanism is shown in a trace of the receiver (see Observations). It occurs with the Tank Royale 1.4.0 runner and also with the 1.6.0 runner.
2. **Lost messages of a late sender, caused by Tank Royale 1.5.0 and older.** This is the loss that AN-723 explained and that the register already holds as `tank-royale-team-message-lost-on-late-turn`. The probe's default runner is 1.4.0, so a loaded machine triggers it. Nothing new was found about its cause. A control run with the 1.6.0 runner lost no message, which agrees with AN-723.

The original failure in the full run was the second kind: the sender was late for five turns in the first round and the receiver got 45 of the 50 messages, the first one missing.

## Conditions

All runs took place on 2026-12-17 and 2026-12-18 on the maintainer's Windows 11 machine with 16 logical processors, with the bridge at `2381410` (the 1.1.0 release commit) and its embedded Tank Royale Bot API 1.5.0. The default harness runner is Tank Royale 1.4.0. The control used the published 1.6.0 runner, SHA-256 `bec651a785eb67c8a3aac8fedf6e3677ba6c7783bf958a9bcf01c5851289a005`, which matches Tank Royale's published `SHA256SUMS`; the harness's process list showed that jar in use. Load was 16 busy Python processes, one per logical processor, started for the run and stopped afterwards. The probe is the conformance test `StalledReceiverTeamMessageConformanceTest`, repeated with `-Pconformance.repeats=<n>`, so every run is a full two-engine team battle of several rounds.

The tracing described below was added to temporary copies of the probe and of `HeldTeamMessages` and removed again. The working tree was restored from backups and the tracing is kept only in [the evidence archive](AN-738-stalled-receiver-order-evidence.zip), with local paths replaced.

## Observations

**The idle machine.** In the full tier 2 run the test failed once. It then passed in 3 repeats and later in 10 repeats, both on the idle machine with the 1.4.0 runner.

**The loaded machine, runner 1.4.0.**

| Run | Repeats | Repeats with a late sender failure | Repeats with out of order delivery |
|---|---|---|---|
| plain probe | 10 | 6 | 2 |
| probe traced | 6 | none | 4 |
| bridge traced | 4 | 2 | 2 |

A repeat stops at its first failed assertion, so a check made later in the test counts only in the repeats that reached it. The probe labels a round `StallLost` when a message is missing or out of order and the sender was not late, and `StallSenderLate` when the sender was late. The out of order rounds shown below all had every message delivered. A first traced run wrote its trace file inside the bridge's synchronized methods, and in all four repeats a receiver did not report. It was discarded, and the trace writer was moved to its own thread.

**The loaded machine, runner 1.6.0.** Eight repeats gave no lost message. One round reported `received=48 sent=48` with the first gap at message 2, which is out of order delivery, labelled as a late sender round because the sender was late for two turns. No other round was out of order. That is a smaller share than with 1.4.0, but eight runs on one machine with a different load duration do not show a difference.

**What an out of order round looks like.** A receiver's arrivals in one round, as `message@sendTurn>receiverTurn`, were `0 1 2 3`, then `10 11`, then `4 5 6 7 8 9 12 13 ...`. All 50 messages arrived. Messages 4 to 9 came after 10 and 11, although they were sent earlier. In another round message 1 came after messages 2, 3 and 4.

**The bridge's trace of the same situation.** In the traced receiver the Bot API's dispatch marked messages 13, 14 and 15 as dispatched to the robot. Messages 0 to 12 were still held and no longer in the Bot API's queue. The bridge then noted the robot's execution at turn 58, and only after that, about 200 ms later, delivered messages 0 to 12 and 16. The robot therefore saw 13, 14, 15, then 0 to 12. The excerpt is in the archive as `receiver-trace-reordered-round.log`.

**Not the server.** A script checked the traces of every receiver for a message that arrived in a later tick than a newer message. It found none, so Tank Royale delivered the messages in order and the reordering happens afterwards.

## Mechanism

This is read from the code and fits the trace, but it was not shown by a deliberate experiment. The Bot API 1.5.0 removes team messages that are more than two turns old from its queue when a newer tick arrives (`EventQueue.addEvent`, `removeOldTeamMessages`). A stalled robot therefore has the last few messages in the queue and the older ones only in the bridge's `HeldTeamMessages`. When the stalled handler returns, the Bot API's dispatch loop carries on with the events it still holds and dispatches the newest messages. Before each one the bridge delivers the held messages that are older (`BotPeer.dispatchMessageEvent`), but `HeldTeamMessages.takeNextDropped` skips a held message whose turn is later than the robot's last execution, because Classic has not queued such a message yet (the check `held.event.getTurnNumber() > turn`). All the messages that arrived during the stall are later than that execution, so none is delivered before the newest ones. At the robot's next execution `markLoaded` stamps them, and they are delivered then.

The skip is right for a message that Classic would not have loaded yet. It is wrong when the robot is already being handed a newer message from the same stall, because Classic would load the older ones in the same step and deliver them first.

## Rejected explanations

- **The server reorders messages.** Rejected by the trace check above.
- **Tracing delays caused the failures.** The first traced run did, which is why it was discarded. The failures also occurred in the runs without the bridge trace, with only the probe's own counters.
- **The late sender's loss is new.** It matches AN-723 and the register's existing entry, and it did not recur with the 1.6.0 runner.

## What was not established

The share of rounds that fail depends on how heavily the machine is loaded and was measured on one machine. Classic's own behaviour under the same load was not measured for order: the probe checks only that one Classic round was complete, and Classic's ordering is taken from its source (`TeamRobotProxy.loadTeamMessages` and the event queue). Why the 1.6.0 control showed fewer out of order rounds is unknown. No real robot is known to depend on the order of messages after a stall.

## Not done

The bridge was not changed. A candidate repair is to let `takeNextDropped` deliver every held message that is older than the one the Bot API is dispatching, whatever the robot's last execution, and to date them as Classic would at the next execution. That changes how the bridge keeps IDR-001's exception and needs its own change with a test that forces the situation without load, for example by a unit test driving `HeldTeamMessages` and `BotPeer` with a stalled dispatch. The probe needs a change as well: on runners 1.5.0 and older it should treat a late sender's lost message as the known Tank Royale limit rather than as a bridge fault, as it already does for Classic.
