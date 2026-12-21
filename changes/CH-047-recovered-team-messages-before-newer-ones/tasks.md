---
id: CH-047-tasks
type: tasks
status: open
links: [CH-047]
title: Tasks for delivering recovered team messages before newer ones
---

# Tasks

- [ ] Add criterion TEAM-005 to CAP-006's criteria (TEAM-005)
- [ ] Deliver every older held message before a team message the Bot API dispatches (TEAM-005)
  - [ ] Positive unit test of the order, the single delivery and the shared time (TEAM-005)
  - [ ] Negative unit tests: a newer message waits, a queued message is left to the Bot API, an aged message stays discarded (TEAM-005)
- [ ] Update CAP-006's design
- [ ] Close the register entry, remove its wording from the guide and the changelog, and add the fix to the changelog
