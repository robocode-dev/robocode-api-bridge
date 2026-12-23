---
id: CH-049
type: change
status: open
links: [G-001, CAP-006, CRIT-006, REG-001, IDR-001, AN-741, AN-742]
title: Treat each team message a teammate sent in one turn as a pending message of its own
---

# Team messages of one turn, each on its own

## Why

The bridge packs the messages a robot sends in one turn into one Bot API message, because Tank Royale limits how many a bot may send. On arrival the robot's handlers for them run one after another as one event. While the first is handled, the others are in no queue: `getMessageEvents()` does not list them, `clearAllEvents()` does not remove them, and they never grow old. If the first handler is interruptible and an event of the same priority interrupts it, the others can be lost (`AN-741`, `AN-742`). The register holds this as the open entry `same-turn-team-messages-not-pending`.

Classic queues every message as an event of its own. This needs no stall, so it is the most common of the team-message differences the register still holds. The loss is rare today only because of a defect in the Bot API's queue, which Tank Royale has since repaired. The bridge must handle it before it embeds a Bot API with that repair.

The change is plan-less. It serves behavioural fidelity to Classic Robocode (`G-001`) by closing a register entry.

## What changes

- **A new criterion.** `TEAM-008`: while the first message of a turn is handled, the others from the same teammate are pending, can be cleared, grow old by the robot's own turns, and are not lost when the handler is interrupted. `TEAM-007` keeps its meaning.
- **The bridge.** When a packed event is due, whether the Bot API dispatches it or the bridge recovers it, the peer delivers its first message and puts the others in the list of held messages, which already lists, clears, ages and delivers a message as Classic does.
- **IDR-001.** Its exception covers only messages the queue discarded. It is widened to the messages behind the first in a packed event. This needs the maintainer's approval, which the acceptance of this change gives or withholds.
- **Evidence.** Unit tests for `TEAM-008`, and a two-engine probe for `TEAM-002` in which one teammate sends several messages in a turn.
- **Documentation.** CAP-006's design, the register, `AN-741`'s and the register's wording on which handler can lose messages, and the changelog.

## Challenge

The first design replaced the packed event in the Bot API's queue with one event per message. It fails: that queue takes the oldest turn first and stops at an event it may not dispatch, so the second message would hold back the next turn's status event while the first message's handler makes a blocking call. Classic runs `onStatus` there. The held list has no such effect, and the bridge does not have to write to the queue.

The assumption most likely to fail is that Classic really discards the other messages when the first handler blocks for two turns, because the bridge delivers them today and a robot author could see the change as a loss. The cheapest test is the two-engine probe, run before the bridge is changed.

An implementation could meet the criterion and still fail a robot author by changing the order between teammates, or by losing the others when the handler throws. The tests cover both.

What stays different: an interruptible handler is not restarted by the next message of the same turn, as with every message the bridge holds. The register has this as `interruptible-message-handler-holds-dropped-message`.

## Identity allocation

`CH-049` and `TEAM-008` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`. The change stays on a local branch and is not pushed.
