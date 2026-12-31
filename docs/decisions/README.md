---
type: index
title: Decisions
---

# Decisions

Why future changes are constrained — each future-shaping choice is routed by subject to exactly one concise record.

- **ADR-xxx** — Architectural Decision Records: software structure and corpus-format choices.
- **PDR-xxx** — Project/Process Decision Records: choices about how the project or its methodology works.
- **IDR-xxx** — Implementation Decision Records: implementation choices that constrain future implementation.

Subject alone selects the type. Reversal cost does not route a record, and routine facts, chronology, and implementation history are not decision records. A rejected future-shaping choice routes by the same subject test.

A new or modified record keeps enduring context and the decision. Add considered alternatives only when they materially explain the choice, and consequences only when they help a future reader act on it. Triggering incidents, review history, carrier inventories, and implementation walkthroughs belong in analysis, the change workspace, the pull request, or Git history.

Decision records carry provenance in their status: a record an agent writes during a change starts `inferred`; explicit human approval (review approval or a stated "approved") promotes it to `verified`, with each approver signed in `accepted-by:`. Merging a change makes its decisions binding either way — approval changes their standing, not their force. Rejected records stay in the corpus as history, and a rejection that would be expensive to revisit is itself a decision that earns its own record rather than a paragraph in a findings document.

`accepted-by:` records only approval given under this repository's own merge boundary, never acceptance a record already carried before it entered the corpus. A record extracted from a source with its own acceptance history preserves that history as body prose with its original names, roles, and dates, and keeps `accepted-by: []`, exactly the shape any unsigned record already has.

A decision that adopts a well-established practice cites it by name and records only the local why.

Decision records are timeless: state what is decided and only the enduring context and rationale needed to understand it; include a historical fact only when removing it would make the decision unintelligible.

A decision that changes a methodology contract inventories every live carrier that states the affected contract and updates that complete inventory in the same change. Live carriers include current corpus truth, canonical and generated skills, templates, public or contributor guidance, implementation explanations, CLI text, and distribution metadata. Historical analyses, completed plans, and changelog entries remain pinned history. Focused guards hold stable repaired claims, but no current mechanism derives an arbitrary contract's complete carrier set, so the general obligation remains agent-enforced.

<!-- clue:index:start -->
- [ADR-001 — Link a Bot API whose event queue preserves deferred same-priority events](ADR-001-upgrade-to-bot-api-1-0-2.md) · `verified` — Why 0.33.1 is forbidden: it discarded deferred events, and produced plausible scores for battles that were not Robocode.
- [IDR-001 — Route robot events through the Bot API's event queue](IDR-001-route-events-through-the-bot-api-event-queue.md) · `verified` — Why the bridge delegates dispatch instead of holding a second implementation of the engine's event semantics, and the one exception for team messages the queue discarded as old.
- [IDR-002 — getDataDirectory resolves through the same robot data lookup getDataFile uses](IDR-002-data-directory-resolves-through-robot-data.md) · `verified` — One question about where a robot's data lives should have one answer. Alignment, not confinement.
- [PDR-001 — Evidence comes in three tiers, separated by cost and by what each can prove](PDR-001-three-tier-evidence-strategy.md) · `verified` — Unit, conformance, and sweep: what each tier can establish, and what is rejected because Tank Royale has no seed.
- [IDR-003 — EVT-003's higher-priority claim is retired; interruptible re-entry evidence is scoped to what classic's own robot proves](IDR-003-evt-003-scoped-to-what-classic-actually-proves.md) · `inferred` — `EVT-003` retires.
- [PDR-002 — Conformance uses locally built Tank Royale artifacts rather than waiting for releases](PDR-002-locally-built-tank-royale-artifacts-for-conformance.md) · `verified` — When bridge conformance needs a Tank Royale repair that is not released, build the Tank Royale Bot API and runner locally from the same upstream revision and use that pair for the comparison.
- [IDR-004 — EVT-007's cross-engine death-order claim is retired; survivor delivery is measured directly](IDR-004-evt-007-scoped-to-observable-survivor-delivery.md) · `inferred` — Retire `EVT-007` and mint `EVT-014`: a surviving robot receives another robot's death event on each engine.
- [IDR-005 — EVT-001's priority-order claim is retired; the filter boundary is measured directly](IDR-005-evt-001-scoped-to-classic-filter-behavior.md) · `inferred` — `EVT-001` retires and `EVT-015` measures the observable filter behavior.
- [IDR-006 — Report legacy handler exceptions at the bridge callback boundary](IDR-006-report-legacy-handler-exceptions-at-the-bridge-boundary.md) · `inferred` — `BotPeer` invokes every legacy robot event callback inside a bridge-owned boundary.
- [ADR-002 — Preserve Tank Royale team grouping and expose classic team names](ADR-002-map-teams-onto-tank-royales-native-team-model.md) · `verified` — Keep server-owned team semantics while exposing classic name identity through the frozen team API.
- [IDR-008 — Preserve arbitrary classic Serializable team messages through a bridge envelope](IDR-008-preserve-serializable-team-messages.md) · `inferred` — Non-primitive legacy team messages use a bridge-owned Java-serialization envelope because Tank Royale's JSON serializer cannot reflect into every classic message type.
- [PDR-003 — Treat every rumble subject as a versioned parity case against classic Robocode](PDR-003-versioned-parity-registry.md) · `inferred` — The compatibility harness keeps an append-only, tracked parity registry for every robot jar and team.
- [PDR-004 — Measure melee subjects against a pinned fixed opponent pool](PDR-004-fixed-melee-opponent-pool.md) · `verified` — Official melee evidence uses a tracked twelve-jar pool and nine selected opponents per subject.
- [IDR-009 — Give unmapped bot IDs Classic-shaped anonymous names](IDR-009-classic-shaped-anonymous-bot-names.md) · `inferred` — Tank Royale's bot-name map omits opponents, while legacy Robocode event names use a package, class, and optional version form.
- [PDR-005 — Deliver an installable preview before comprehensive parity closure](PDR-005-preview-before-comprehensive-parity-closure.md) · `inferred` — Prioritize the distribution plan's package, first-battle documentation, and preview installation evidence before the next broad parity batch.
- [PDR-006 — Treat real-opponent-identity dependence as a robot limitation](PDR-006-opponent-identity-dependence-is-a-robot-limitation.md) · `inferred` — Preserve Tank Royale's opponent anonymity.
- [IDR-010 — Stage existing collections in a separate managed bot root](IDR-010-stage-collections-in-a-managed-bot-root.md) · `inferred` — The packaged Java command reads existing LiteRumble collections or Classic installations and stages unchanged jars into a separate managed bot root.
- [ADR-003 — Distribute the bridge as a runtime library and an executable jar on Maven Central](ADR-003-distribute-as-maven-central-jars.md) · `inferred` — The bridge is released as two Java artifacts under the Maven group `dev.robocode.tankroyale`, published to Maven Central with sources, Javadoc, signatures and a complete POM:
- [PDR-007 — The first public release is 1.0.0 and promises stable interfaces, not complete parity](PDR-007-first-public-release-is-1-0-0.md) · `inferred` — The first public release of the bridge is version 1.0.0.
- [PDR-008 — Close a register entry only when a test proves the fix in every supported release, and keep an unexplained one-engine robot error open](PDR-008-deviation-register-judgment-rules.md) · `verified` — The deviation register (`REG-001`) calls a difference between Classic and the bridge closed only when it is resolved for every robot the bridge supports.
- [PDR-009 — Admit a difference to the deviation register only after it reproduces, and give an intermittent one an analysis of its cause](PDR-009-register-admission-requires-reproduction.md) · `verified` — A difference between Classic and the bridge enters the deviation register (`REG-001`) only after it reproduces.
- [IDR-012 — The bridge sandboxes robot code by Classic 1.12.0's rules, with no exceptions](IDR-012-follow-classic-1-12-0-sandbox-without-exceptions.md) · `inferred` — The bridge rewrites and verifies every robot class by Classic 1.12.0's rules, with Classic's own rewriter and verifier, and refuses exactly what Classic 1.12.0 refuses.
- [PDR-010 — Code copied from Classic Robocode keeps its EPL 1.0 license and says so in its header](PDR-010-copied-classic-code-keeps-its-epl-license.md) · `inferred` — When the bridge needs behaviour Classic Robocode implements, it may copy Classic's code rather than reimplement it.
- [PDR-011 — The bridge requires Tank Royale 1.8.0](PDR-011-require-tank-royale-1-8-0.md) · `inferred` — The bridge supports Tank Royale 1.8.0 and every later 1.x release, and does not make up for the rules of older servers.
- [IDR-013 — The bridge counts a robot's threads by the class loader its run thread passes on, not by a thread group of its own](IDR-013-count-robot-threads-by-class-loader-mark.md) · `inferred` — The bridge applies Classic 1.12.0's thread limit by counting the live threads in the robot's run thread's group that carry the robot's class loader as their context class loader, leaving out the run…
<!-- clue:index:end -->
