---
id: CH-043-open-questions
type: open-questions
status: resolved
links: [CH-043]
title: Direction for the sandbox scope decision
---

# Direction supplied by the maintainer

On 2026-12-13 the agent offered two courses for the thread, reflection and socket part of the register entry `raw-java-file-access-not-sandboxed`, which no decision covered: record a decision, or split the entry and leave that part open. The maintainer chose to record a decision ("tag 1").

# Resolved: the thread limit does not need a SecurityManager

While writing `IDR-011`, the agent found that Classic Robocode has, since 1.11.2 (`6c4aa7c55`, "Limit the number of robot threads on Java 24+"), checked a robot's thread count every turn without a `SecurityManager` (`RobotThreadManager.checkThreadCount`). A robot with more than five threads besides its run thread has its energy drained and is punished for a security violation, and its extra threads are interrupted. The bridge's reference Classic is 1.12.0, so the reference has this behaviour, and the bridge does none of it. The proposal's reason, that the restriction needs a `SecurityManager`, is therefore false for the thread limit. It holds for reflection and sockets, which Classic refuses only through its `SecurityManager` and no longer refuses on Java 24 or later.

Options:

1. Narrow `IDR-011` to reflection and sockets, and register the thread limit as an open difference of its own, to be fixed in a later change with a criterion. (Recommended.)
2. Widen this change to reproduce Classic's per-turn thread check in the bridge, with a new criterion and tests, and narrow `IDR-011` to reflection and sockets.
3. Keep `IDR-011` over all three, stating that the thread limit could be reproduced but is not.

On 2026-12-13 the maintainer chose option 1: `IDR-011` covers reflection and sockets only, and the thread limit becomes an open register entry, to be fixed in a later change with its own criterion.
