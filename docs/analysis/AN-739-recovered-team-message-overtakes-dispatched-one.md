---
id: AN-739
type: analysis
status: active
links: [CAP-006, TEAM-002, TEAM-005, IDR-001, AN-723, AN-738]
carried-by: [REG-001]
title: After a stall a recovered team message could overtake the older one the Bot API was dispatching, and a late sender's lost end marker leaves a round unreported
provenance: inferred
reversal-cost: low
---

# A recovered team message overtook the one being dispatched

## Finding and consumer

After the stalled-receiver probe (TEAM-002) learned to tolerate Tank Royale 1.5.0's loss of a late sender's messages, it still failed now and then on a loaded machine. Tracing the probe and the bridge separated three failures:

1. **A recovered message overtook the one being dispatched, caused by the bridge.** The bridge delivers the team messages the Bot API's queue dropped before the message the queue dispatches (CH-047). It took every dropped message up to the newer of the robot's turn and the dispatched message's turn. When the robot had executed again after its stall, and the queue dropped messages newer than the one it was about to dispatch while the robot worked through the older ones, those newer messages came first. The robot received 19 and 20 before 18. This contradicts TEAM-005 and IDR-001, which allow only dropped messages of the dispatched message's turn or earlier to go first.
2. **A round without a report, caused by Tank Royale 1.5.0 and older.** The sender was late for the turns right after it sent its end marker, so the server's known loss of a late sender's messages (AN-723, the register's `tank-royale-team-message-lost-on-late-turn`) took the end marker, and the receiver never reported the round. The sender cannot count a late turn that comes after its end marker, so the probe cannot tell this loss from any other missing report.
3. **A first message lost with no late turn counted, cause not found.** In one untraced run a receiver missed message 0 while the sender counted no late turn. It did not recur in the traced runs.

The consumers are the bridge's fix of the first failure, made directly because it restores TEAM-005 without changing it, the deviation register (REG-001), and the probe changes for the second and third.

## Conditions

All runs took place on 2026-12-21 on the maintainer's Windows 11 machine with 16 logical processors, with the bridge at `3dfb73b`, its embedded Tank Royale Bot API 1.5.0, and the harness's default Tank Royale 1.4.0 runner. Load was 16 busy Python processes, one per logical processor, started for each run and stopped afterwards. The probe is the conformance test `StalledReceiverTeamMessageConformanceTest`, repeated with `-Pconformance.repeats=<n>`.

The tracing came from AN-738's instrumentation script, changed only to write into the JVM's temporary directory. It was applied to copies of `StallSender`, `StallReceiver` and `HeldTeamMessages`, and the originals were restored from backups and compared byte for byte afterwards. The script, the run results and a trace excerpt are in [the evidence archive](AN-739-recovered-team-message-overtakes-dispatched-one-evidence.zip).

## Observations

**The untraced run.** Eight repeats under load. Seven passed. In the eighth a receiver reported `StallLost` with 49 of 50 messages and the first gap at message 0, and the sender reported no late turn.

**The first traced run.** Eight repeats under load. Two failed because a receiver did not report a round. In the example the test reported, the sender had sent all 50 messages and was late for turns 80, 81 and 82, the turns in which it sends its end marker and the turns after it.

**The second traced run.** Ten repeats under load. Two failed with `StallLost`. The example the test reported was a receiver that received all 50 messages with the first gap at message 18. Its arrivals were 0 to 8 on time, then 9 to 17, 19 and 20 dated 51, then 18 dated 49, then 21 dated 53. The sender was late only for turns 24 and 25.

**The bridge's trace of that receiver.** The robot stalled from turn 41. While it stalled the Bot API's queue dropped the older messages, and the bridge held them. The robot then executed at turn 52, which loaded every held message. The queue still held message 18 (turn 50) and dispatched it. Before the handler ran, the bridge delivered the dropped messages 9 and 10, and while the robot worked through them the queue dropped 19 and 20 too. The bridge then delivered 11 to 17, 19 and 20, all stamped with turn 52, and only then message 18. The excerpt is in the archive as `receiver-trace-overtaking.log`.

## Mechanism

`HeldTeamMessages.takeNextDropped` skipped a held message only when it was still in the Bot API's queue, or when it had not been loaded and was newer than both the robot's turn and the dispatched turn. A message the robot's execution had already loaded was taken whatever its turn. Once the robot had executed at turn 52, messages of turns 51 and 52 counted as loaded, so they went before the dispatched message of turn 50 as soon as the queue dropped them. A unit test that forces this sequence without load (`HeldTeamMessagesTest.testTEAM005_UnitNegative_ARecoveredMessageNewerThanTheDispatchedOneWaitsForIt`) failed on that code with `m51` and `m52` before `m50`.

## Rejected explanations

- **The sender reordered or resent messages.** Rejected: the sender's trace shows each message sent once, in order, one per turn.
- **The server reordered messages.** Rejected: the receiver's trace shows each message arriving in its own tick, in order.
- **The missing report is a bridge fault.** Rejected for the traced round: the sender was late for the end marker's turns, which matches the known server loss.

## What was not established

The loss of message 0 with no late turn counted was not reproduced in the eighteen traced repeats, so neither its cause nor whether it is the bridge's, the server's or the probe's is known. The share of failing repeats depends on the load and was measured on one machine. The first and second failures were each traced in one round only, and the 1.6.0 runner was not tried in these runs.

## Done and not done

The bridge now keeps every held message newer than the dispatched one until after it, whether or not the robot has executed since (`1df890e`), and the register's `recovered-team-message-overtakes-dispatched-one` entry is closed by that commit and its test. The sender now reports a late turn that carries its end marker or follows it (`StallSenderLateAfterEnd`), and with a Tank Royale 1.5.0 or older runner the probe tolerates a missing report only in a round with such a report. In ten repeats under load on 2026-12-21 with the 1.4.0 runner all passed: three rounds reported a late sender after its end marker, and in one of them a report was missing and tolerated. The loss of message 0 needs another traced run until it recurs.
