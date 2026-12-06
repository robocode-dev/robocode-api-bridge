---
id: CH-035
type: change
status: open
links: [P-001, M-155, CAP-006, TEAM-002, IDR-001, C-006, AN-724, AN-725]
title: Deliver team messages a stalled robot would lose, narrowing IDR-001 to allow it
---

# Keep team messages for a robot that falls behind

## Why

A team robot that falls three or more Tank Royale turns behind, for example during a long garbage-collection pause or on a loaded host, loses the team messages that arrived during the first of those turns. The Tank Royale Bot API discards non-critical events more than two turns old, and a team message is not critical. Classic Robocode keeps a robot's team messages until the robot next executes, however many turns it skipped, so [TEAM-002](../../docs/capabilities/CAP-006-team-robot-support/criteria.md) is not met for such a robot. [AN-724](../../docs/analysis/AN-724-tank-royale-1-6-0-standing-check.md) found it in a full conformance run against Tank Royale 1.6.0, and [AN-725](../../docs/analysis/AN-725-stalled-receiver-loses-team-messages.md) reproduced it with a deliberate stall. On 2026-12-06 the maintainer chose to correct it in the bridge first rather than in the Bot API.

The correction makes the bridge deliver some message events itself. [IDR-001](../../docs/decisions/IDR-001-route-events-through-the-bot-api-event-queue.md) decides that the bridge dispatches no events and leaves priority and order to the Bot API's queue, so the maintainer chose to narrow that decision in this tracked change rather than work against it.

## What changes

- **The bridge keeps team messages the Bot API dropped.** A tick's team messages are recorded when the tick arrives, through the Bot API's internal tick notice, which the bridge reaches by reflection on the Bot API it embeds because the Bot API has no public hook at that moment. A message the Bot API dispatches is ticked off. A message that leaves the Bot API's queue undispatched is delivered by the bridge to the robot's `onMessageReceived`, once, in arrival order, before the next message the Bot API dispatches, at the robot's current time, and it is visible through `getAllEvents()` and `getMessageEvents()` during that callback. `clearAllEvents()` and a new round forget held messages, as in Classic.
- **IDR-001 is narrowed.** The Bot API's queue remains the only dispatcher of events, with one named exception: team messages the queue discarded as old, which the bridge delivers because Classic never discards them. The decision states why the exception is bounded and what keeps it honest: a unit test fails when a Bot API upgrade changes the internal path, and the bridge falls back to today's behaviour, with one warning, if the hook is unavailable at run time.
- **Evidence for TEAM-002.** TEAM-002's meaning is unchanged. A two-engine conformance test with a stalling receiver, run with a short Tank Royale turn timeout, proves that every message arrives on both engines, and it fails without the correction. Unit tests cover the bookkeeping, the delivery through the peer and the hook's path through the embedded Bot API.
- **Documentation.** The team capability's design describes the held messages, the design overview's statement that the bridge holds no event queue of its own names the exception, the guide's compatibility limits and the changelog say that bridge 1.0.0 can lose such messages and the next release does not.

## Challenge

The assumption most likely to fail is that reaching package-private Bot API members stays possible. The bridge embeds its own Bot API, so the path changes only when the bridge raises that version, and the hook test fails at that moment. If Tank Royale later stops aging team messages for its own bots, the exception and the hook can be removed.

The credible alternative is to stop team messages from aging in the Bot API itself, in all four languages as C-006 requires. That also helps native Tank Royale bots, but it changes their game rules, needs a Tank Royale release and a bridge release that embeds it, and the maintainer chose the bridge first. Nothing in this change prevents that later; the bridge's exception would then never trigger.

The correction could still deliver a message twice or out of order if the bookkeeping raced with the Bot API's own threads. The bridge reads the Bot API's queue under the same lock that records arrivals, and the unit tests cover a dispatch that happens before its arrival is recorded. One early conformance run with an intermediate version of the code reversed two messages at the start of a round without losing any; it did not recur in later runs and its cause was not established. Delivery time is the robot's current bridge time, which can be a few turns earlier than the time Classic would give the same message.

The repository has no vision artifact. This change serves the parity plan's deviation work (P-001, M-155) and the goal that Classic robots behave on Tank Royale as they do in Classic.
