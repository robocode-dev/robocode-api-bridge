---
type: agent-hub
title: Agent routing hub
---

# Agent routing hub

This repo runs **Cliewen**.

**Before your first tool call — whatever the request is, a question, a review, or a change — run `clue latest --quiet`.**

That is the whole instruction; the rest is why. It prints one line if a newer `clue` release exists and nothing at all when you are current, offline, or unable to tell, so it costs a line only when there is something to say; the answer is cached for a day, so asking again is free. If it says you are behind, route to [`clue-upgrade`](.agents/skills/clue-upgrade/skill.md) — the human decides whether to upgrade now or later, and nothing upgrades without that answer. If `clue` reports `latest` as an unknown command, that *is* the answer: your binary predates the check, so it is behind. The ordinary workflow commands — `clue init`, `scaffold`, `context`, `migrate`, `id`, `refs`, and `report` — also volunteer the same one-line notice on their own, so a session that runs any of them learns this without being asked; the check above is what covers a session that runs none. This is the only reason to run it unprompted; it reaches the network, so it never belongs in a validation verdict or a required check.

Before editing, inspect the smallest relevant context and tell the user `Recommended route: direct` or `Recommended route: tracked`, why, and what discovery would change that recommendation.

- **Direct** leaves the accepted contract unchanged: observational analysis with a named consumer, a defect correction restoring an unchanged criterion, regression evidence for an unchanged criterion, in-contract configuration, refactoring, maintenance, and editorial work. It uses no CH identity, workspace, plan declaration, digest, or mandatory agentic review. Run the checks relevant to the changed surfaces.
- **Tracked** changes the accepted contract: acceptance-criterion, capability, decision, policy, plan-promise, methodology, or uncovered-behavior meaning changes. Uncertainty makes tracked the honest recommendation. Use [`clue-delta`](.agents/skills/clue-delta/skill.md)'s full loop with `/changes/CH-xxx-slug/`.

Paths and diff size may warn but never decide meaning. Reassess on semantic discovery and against the complete diff before integration. If direct work grows into tracked work, pause and recommend tracked. If the user explicitly declines, proceed as direct, keep the repository truthful, and add `Cliewen-Route: direct`, `Cliewen-Recommendation: tracked`, and `Cliewen-Override: user chose simple; <concise risk>` to the final authored commit.

A route does not authorize a push. Push directly to an integration branch only with explicit user authorization and repository permission; otherwise follow the repository's requested workflow. Humans may integrate by any mechanism their repository permits, and repo-local conventions may be stricter. Release is not a Cliewen route: each adopter defines or omits its own release process.

For a tracked change, read [`docs/README.md`](docs/README.md) only when the request does not name or resolve to an artifact; use it to identify the closest artifact, then run `clue context <id>`. When an identity is already known, run `clue context` directly and read the bounded slice it prints. The `/docs` corpus remains the system-of-record and working memory.

## Repository conventions

**Markdown prose is never hard-wrapped.** One line per paragraph and per list item; wrapping is the reader's IDE concern. Line breaks are structural only (headings, lists, tables, code fences).

**Guide writing is clear for software practitioners.** When changing prose in `/guide`, use the `humanizer` AI skill if it is installed. If it is not installed, ask the user to install it in the coding agent's local user directory before changing guide prose. The guide is for developers, people who work with coding agents, team leads, and architects. Use plain language, and explain a technical term when it first appears or link to a short glossary definition.

**The core is behind a red line.** Cliewen's core is the verifiable thread (goal → plan → change → capability → criterion → acceptance evidence, including classified executable references and genuine Human proof in the change proposal), the tracked-route human acceptance boundary, and `clue validate` as deterministic judge. A change that alters what any of these means changes the accepted contract, so the agent recommends full and records an explicit decision; the user retains the authority to choose simple with the required override trailers. Everything else is periphery you may freely extend — including your own artifact types under `docs/` — and periphery never constrains the core.

## Skills

| Skill | When |
|---|---|
| [`clue-analysis`](.agents/skills/clue-analysis/skill.md) | Risks/unknowns first: spikes that end in findings docs |
| [`clue-plan`](.agents/skills/clue-plan/skill.md) | Creating or revising a plan |
| [`clue-upgrade`](.agents/skills/clue-upgrade/skill.md) | Checking for and, with human approval, carrying out a coordinated repository upgrade — direct work, because the release's contract changes were accepted upstream before it was published |
| [`clue-delta`](.agents/skills/clue-delta/skill.md) | The change loop: branch → implement → digest → merge |
| [`clue-verify`](.agents/skills/clue-verify/skill.md) | Pre-merge verification and automatic agentic review before any Cliewen PR |
| [`clue-extract`](.agents/skills/clue-extract/skill.md) | Brownfield adoption: transform an existing corpus into `/docs` |
| [`release`](.agents/skills/release/SKILL.md) | Publishing a version to Maven Central and creating its GitHub release, only on the maintainer's explicit authorization; [`release.md`](release.md) has the credentials and manual steps |

## Repo-local conventions

Start with [`docs/architecture/README.md`](docs/architecture/README.md). It has the whole system on one page and says where every capability sits in it. Then read [`ARCH-002`](docs/architecture/ARCH-002-frozen-robocode-api-surface.md) before changing anything under `runtime/src/main/java/robocode/`.

**What this repository is.** A bridge that runs compiled legacy Robocode robots on Tank Royale. Classic Robocode is the specification: where the two engines disagree, classic is right by definition, because the robots were written against it and can never be recompiled.

**Build and test.**

```bash
./gradlew :runtime:test :cli:test                             # tier 1: unit and package, no engine
./gradlew :conformance-test:test                              # tier 2: both engines, minutes
./gradlew :conformance-test:test -Pconformance.repeats=5      # tier 2 with each case run five times: deterministic or intermittent
./gradlew :conformance-test:test --tests '*ObserverConformanceTest' -Pconformance.repeats=3   # the differential observer on two sample robots
./gradlew :runtime:jar :cli:fatJar                            # what the harness needs
./gradlew build-release smokeTestRelease                      # the release jars, smoke-tested
cd compat-test && python compat_test.py --regression          # tier 3: the watch list
cd compat-test && python compat_test.py --trace               # per-turn behavioural diff
```

Tier 2 **skips** rather than fails when the environment is absent, so a clean checkout still builds. It needs a classic Robocode installation, the classic source repository's compiled test robots, and the Tank Royale runner jar; point it with `-Probocode.home=` and `-Probocode.source=`.

**Modules.** `runtime/` is the library generated bots load: the frozen Classic `robocode.*` API and the adapter behind it, published as `dev.robocode.tankroyale:robocode-api-bridge-runtime`. `cli/` is the command, published as the executable `robocode-api-bridge-<version>.jar`, which carries the runtime and the Tank Royale Bot API it installs. The version is in `VERSION`. The build follows Tank Royale's conventions (`ADR-003`): bridge code targets Java 11, tests run on Java 17 with JUnit 6, and a JDK 17-21 runs Gradle; JDK 11 and 17 must be installed for the toolchains.

**Classic's robot API is the reference.** `ClassicApiCoverageTest` compares the runtime with Classic's published `robocode.api` at the version in `gradle/libs.versions.toml`. When `./gradlew dependencyUpdates` reports a newer Classic release, raise that version and run `:runtime:test`: a failure names each robot-facing member the runtime lacks.

**A new Tank Royale 1.x release is checked against the bridge.** The bridge promises to work with Tank Royale 1.8.0 and every later 1.x release, relying on Tank Royale's own rule that bots written against released Bot APIs keep working. When Tank Royale publishes a new 1.x release, run tier 2 with that release's runner and the bridge's embedded Bot API (`COMPAT_RUNNER_JAR`, `COMPAT_BOT_API_JAR`) and record the result in an analysis. A failure the published pair of the bridge's Bot API version does not show is a break of that promise: report it to the maintainer and, where the cause is in Tank Royale, fix it there.

**Tank Royale conformance artifacts are local builds.** When a conformance check needs an unreleased upstream repair, build the Bot API and runner from the same Tank Royale revision, then rebuild this bridge with `-PtankRoyaleBotApiVersion=<that-local-version>` before running tier 2. Do not wait for, request, or create a Tank Royale release merely to run bridge evidence; `PDR-002` records the policy and `C-002` still requires a compatible pair.

**The classic side needs its own JDK.** Classic installs a `SecurityManager`, which JDK 24 removed outright, so `-Djava.security.manager=allow` is a fatal VM error there and classic cannot start at all. On JDK 11, which does not know the option, the robots stand still and score 0. The harness auto-detects a JDK 12 to 23; override with `COMPAT_RC_JAVA`.

**Evidence conventions.** A test carries its criterion, proof type, and direction in its own name — `testAPI001_UnitPositive_...`. Give each field of a wide positional constructor a distinct value in tests: two defects found so far were positional or dispatch faults that placeholder data would have passed. `PDR-001` explains why evidence is layered in three tiers and what each can prove.

**The rumble collection is read-only** (`C-007`). Jars are staged and run, never rewritten; their bytecode and bundled sources may be read for debugging. A modified jar produces results indistinguishable from real ones, which is worse than a missing one.

**Closing a solved issue names its release.** When closing an issue as solved, or answering that it is solved, name and link the release that first shipped the fix or feature, so the reader knows which version to upgrade to. If no published release contains it yet, say that it is unreleased.

<!-- A convention that binds every change also registers as a constraint artifact in docs/constraints/ (enforcement: agent until a machine holds it, partial once one holds part of it, human when none ever can) — prose here is the readable carrier, the register is the inventory. Repo-local conventions extend the methodology, never override it — when a rule here would contradict a skill, that conflict is an open question for a human, not a silent choice. -->
