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

# Resolved: Classic enforces its whole sandbox without a SecurityManager

Checking that reflection and sockets need a `SecurityManager`, the agent found that they do not. Classic 1.11.2 (`f35392b24`, "Enforce robot sandbox on Java 24+", security advisory GHSA-h2ch-39mm-r68h) verifies a robot's bytecode before loading it (`RobotClassVerifier`): it allows only listed packages and denies listed members, among them every `setAccessible`, `FileOutputStream`'s constructors and the network classes. It also rewrites file calls so that each one checks the robot's access (`RobotClassRewriter`). The reference Classic, 1.12.0, has both. So the reason `IDR-011` was to give is false for reflection and sockets as well as threads, and the reason `IDR-007` gives for raw file access, that it needs a `SecurityManager` this bridge cannot have, is false for the reference version too. The bridge already rewrites robot bytecode in its wrapper.

Options:

1. Record no decision. Mark the whole of `raw-java-file-access-not-sandboxed` open rather than deliberate, with `AN-735` recording how Classic enforces each part today, correct `IDR-007`'s reason, and leave porting Classic's verifier and rewriter to a later change. (Recommended.)
2. Record `IDR-011` as a decision not to port Classic's verifier and rewriter, for a reason that holds, such as cost or the risk of rejecting robots Classic accepts, and keep the entry deliberate.

On 2026-12-13 the maintainer chose option 1: no decision is recorded, the whole entry becomes open, `IDR-007`'s reason is corrected, and porting Classic's verifier and rewriter is left to a later change.
