---
id: AN-753
type: analysis
status: active
links: [CAP-006, CAP-008, TEAM-002, AN-723, AN-738, AN-745]
carried-by: [REG-001]
title: Tank Royale's server can handle a late robot's next orders before the late ones, so two team messages change places
provenance: inferred
reversal-cost: low
---

# A late robot's orders can change places

## Finding and consumer

When a robot is too slow for a turn, its late orders and those for the next turn reach Tank Royale's server right after each other. The server can handle the newer ones first. Two team messages then arrive in the wrong order, and the older orders to move, turn and fire replace the newer ones for that turn. The fault is in Tank Royale, and the bridge cannot see it. The consumers are the deviation register, the guide and the changelog.

## The cause

`ClientWebSocketsHandler.processMessage` in the server hands every message from a client to a pool with as many threads as the machine has processors. Two messages from the same robot can therefore run at the same time. Each waits for the lock in `GameServer.handleBotIntent`, and nothing says that the older one gets it first. `BotIntent.mergeLater` then puts the messages of the one that came last behind the others, and lets its other orders win. Read in Tank Royale at `93271a27c`, just after the 1.8.0 release.

The ticks the server sends to a robot do not go through the pool, so they keep their order.

## Observation

On 2026-12-31 the test of a receiver that falls behind ran with the published Tank Royale 1.8.0. In the first round, where the programs are still slow, a sender in each team was late. Both receivers got all 50 messages, and message 1 before message 0. The rounds after it were in order. The same had been seen a few times before without an explanation. In an ordinary run the fault does not show, because it needs a late robot and two threads that overtake each other within a moment.

## Consequence

The test allows a round in which a sender was late to have messages in another order, but still requires each of them exactly once. The correction is on Tank Royale's main branch since 2026-12-31, after 1.8.0: the server handles the messages of one client one at a time, in the order they arrive. The first release with it is not published yet.
