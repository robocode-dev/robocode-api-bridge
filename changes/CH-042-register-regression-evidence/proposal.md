---
id: CH-042
type: change
status: open
links: [REG-001, PDR-008, CAP-001, CAP-003, CAP-004, CAP-006, CAP-009, G-001]
title: State and prove the behaviour behind the deviation register's fixed but untested entries, and close them
---

# Regression evidence for fixed register entries

## Why

The deviation register ([REG-001](../../docs/parity/deviation-register.md)) keeps an entry open when a commit fixed it but no test proves the fix ([PDR-008](../../docs/decisions/PDR-008-deviation-register-judgment-rules.md)). Two such entries, about team jars, were closed directly in `aa0d670` because PKG-004 already describes their behaviour. For most of the rest, no criterion describes what the fix restored: the times on bullet and collision events, the identity of a fired bullet, when a bullet's hit callback may run, `getOthers()` in a team, the wrapper's run-loop rewrite, the metadata the wrapper writes, and the data file of a robot built before Classic 1.8.2. A test filed under a criterion that does not say what it proves would close an entry on evidence that claims more than the contract. So this change adds the missing criteria, proves each with positive and negative tests, and closes the entries.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode (`G-001`); no plan milestone covers register follow-up work.

## What changes

New criteria, each with positive and negative evidence:

- **API-011** (Unit, [CAP-003](../../docs/capabilities/CAP-003-robocode-api-surface-fidelity/README.md)): bullet-missed, bullet-hit, hit-by-bullet and bullet-hit-bullet events carry the Classic time of the turn they happened in. API-008 keeps its narrower scope for scans and messages. Closes `projectile-event-time-missing`.
- **API-012** (Unit, CAP-003): the `Bullet` a robot gets back when it fires is the same object in every later event about that bullet, also when it fired with a blocking `fire()`. Closes `bridge-bullet-identity-and-blocking-fire`.
- **EVT-018** (Unit, [CAP-001](../../docs/capabilities/CAP-001-event-dispatch-parity/README.md)): a bullet's hit callback does not run before the call that fired the bullet has returned it. Closes `bridge-firebullet-callback-ordering`.
- **TEAM-004** (Unit, [CAP-006](../../docs/capabilities/CAP-006-team-robot-support/README.md)): `getOthers()` and the status's others count include living teammates, as Classic counts them, and fall as robots die. Closes `classic-others-count-includes-teammates`.
- **PKG-012** (Unit, [CAP-009](../../docs/capabilities/CAP-009-installable-preview/README.md)): the wrapper's run-loop rewrite makes an endless run loop end when the robot's round ends, including a terminal `do ... while (true)` loop compiled to a single backward jump, and the inserted check calls only what the robot's own type offers. Closes `terminal-do-while-run-loop-not-transformed` and `wrapper-run-loop-rewrite-calls-missing-get-energy`.
- **PKG-013** (Unit, CAP-009): the bot and team metadata the wrapper writes is valid JSON in UTF-8, escapes every character JSON or the Bot API cannot take literally, and trims the author and keeps it within the Bot API's length limit without splitting a character. Closes `wrapper-json-encoding`, `wrapper-author-whitespace-normalization` and `legacy-author-metadata-exceeds-bot-api-limit`.
- **FIO-006** (Unit, [CAP-004](../../docs/capabilities/CAP-004-robot-file-io-sandboxing/README.md)): `getDataFile()` leaves a missing file missing for a robot whose properties say it was built for a Classic version before 1.8.2, as that Classic did, and creates it otherwise. Closes `classic-getdatafile-preserves-pre-1.8.2-missing-file`.

No behaviour changes. Each test is checked to fail when its fix is reverted, so that it proves the fix rather than passing on any code.

Implementation found that the bullet and teammate-count fixes lived only in the Bot API bot the peer builds for itself, which unit tests replace with a recording fake, so a test could not reach them. They moved into `BotPeer` methods that the bot calls, and the bullet and status mappers take the bridge's own lookups as arguments, with the old overloads kept for every other caller. The bullet dispatch methods gained package access for tests, as other dispatch methods already have. The tests' JSON reader now rejects an unescaped control character and decodes `` and ``, as JSON requires; without that, a revert of the wrapper's escaping passed.

Two fixed entries stay open, with the reason in the register:

- `bridge-team-message-batch-exceeds-encoded-message-limit`, because the only test that sends a real batch runs both engines. If a unit test can split a batch at the encoded size limit through `BotPeer`, it is added under TEAM-002's behaviour in a later change.
- `tank-royale-team-survival-scoring`, because only a confirmed score run can show it.

## Challenge

The assumption most likely to fail is that each fix can be proven by a Unit test through the classes it changed, without an engine. The bullet identity and callback-order fixes live in `BotPeer`'s threading between the robot's thread and the Bot API's event dispatch. The cheapest test is to write the EVT-018 test first, because it depends most on that timing. If it can only be shown with a real battle, EVT-018 becomes an Integration criterion with a conformance case, and the proposal says so.

The credible alternative is to widen API-008 to every event's time instead of adding API-011. Widening it would change API-008's meaning, so it would have to be retired and replaced, and its existing tests retagged. A separate criterion for projectile events states the same promise with less churn.

An implementation could meet every criterion and still fail the maintainer if a test built its expected value with the code under test, which one of these entries' own lessons warns about. The guard is the revert check: each test is shown to fail with its fix taken out, and the handoff names what was reverted.

## Identity allocation

`CH-042`, `API-011`, `API-012`, `EVT-018`, `TEAM-004`, `PKG-012`, `PKG-013` and `FIO-006` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`.
