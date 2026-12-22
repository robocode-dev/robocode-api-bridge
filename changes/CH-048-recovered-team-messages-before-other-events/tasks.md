---
id: CH-048-tasks
type: tasks
status: open
links: [CH-048]
title: Tasks for delivering recovered team messages before other events
---

# Tasks

- [ ] Add criteria TEAM-006 and TEAM-007 to CAP-006's criteria (TEAM-006, TEAM-007)
- [ ] Deliver dropped messages before any dispatched event of message priority or lower (TEAM-006)
  - [ ] Positive and negative unit tests, including a message the robot has loaded that is newer than the event (TEAM-006)
- [ ] Date the messages delivered together before the first is delivered, apart from the turn ageing uses (TEAM-007)
  - [ ] Positive and negative unit tests, including a handler that blocks for several turns (TEAM-007)
- [ ] Widen IDR-001's exception and update CAP-006's design
- [ ] Close the two register entries, record the two remaining differences in AN-741 and the register, and update the changelog
