---
id: CH-041-open-questions
type: open-questions
status: resolved
links: [CH-041]
title: Direction for the differential observer
---

# Direction supplied by the maintainer

On 2026-12-11 the maintainer agreed to start the comparison branch of `M-156` after the spike in AN-731, fixing the deviations the bridge can fix and registering those tied to the Bot API's event flow. The agent had proposed fixing the priority swap, the duplicate custom events and the robot running after its round ends. Reading the code showed that the last of these is produced by the round-end handler running on the network thread, so it is registered with that cause. The negative energy at death, which the spike's targeted run found, is fixed in its place. No blocking question is open.
