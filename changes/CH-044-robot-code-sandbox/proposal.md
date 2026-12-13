---
id: CH-044
type: change
status: open
links: [G-001, REG-001, CAP-004, C-005, IDR-007, AN-735, AN-736]
title: Sandbox robot code as Classic 1.12.0 does, by rewriting and verifying robot classes as they load
---

# A sandbox for robot code

## Why

A robot running under the bridge can write files anywhere, open sockets, start processes and use reflection on anything, because the bridge confines only the Classic file APIs. Classic 1.12.0, the bridge's reference version, stops all of that without a `SecurityManager`: it rewrites each robot class as it loads, turning file, reflection and similar calls into checked ones, and then verifies the class against an allowlist, refusing one that uses anything else ([AN-735](../../docs/analysis/AN-735-classic-sandbox-without-securitymanager.md)). The deviation register lists the gap as open (`raw-java-file-access-not-sandboxed`), and `FIO-004` stays `@draft` because of it ([IDR-007](../../docs/decisions/IDR-007-fio-004-stays-draft-no-securitymanager.md)).

[AN-736](../../docs/analysis/AN-736-classic-sandbox-port-exposure.md) measured what a port costs: Classic 1.12.0's verifier refuses almost no robot in the rumble collection, and the robots it does refuse are named. The rumble's own Classic, 1.11.1, runs those robots, and the maintainer chose on 2026-12-13 to follow 1.12.0 anyway: the bridge refuses exactly what Classic 1.12.0 refuses.

The maintainer also chose to copy Classic's sandbox code into the bridge with its EPL 1.0 headers rather than reimplement it, and to split the port in two: this change brings the class rewriting and verification, which have to arrive together, and a later change brings Classic's per-turn thread count.

The change is plan-less. It serves the goal of behavioural fidelity to Classic Robocode (`G-001`); no plan milestone covers it, since P-001 dropped `M-122` when the gap looked unclosable.

## What changes

- **A robot class loader.** The generated wrapper loads the robot through a class loader in the runtime instead of from the system class path. Each robot class is rewritten and then verified as it loads, in Classic's order. The robot's jar leaves the system class path, so no robot class can load around the check. The wrapper's existing `run()` loop rewrite stays where it is, at wrap time: the rewritten main class sits in the bot directory, the loader's first root, so the loader rewrites and verifies it like every other robot class. The loader prepares the robot's own class files, those in its jar and in the bot directory, before the battle, so a class loaded during a turn costs only its definition; a refused class is still refused only when the robot loads it.
- **Classic's rewriter and verifier**, `RobotClassRewriter` and `RobotClassVerifier`, copied from Classic 1.12.0 with their EPL 1.0 headers into the runtime, changed only where they reach Classic's engine.
- **Classic's checked classes** in `robocode.util` (`RobotCompat`, `RobotFileAccess`, `RobotFileInputStream`, `RobotFileOutputStream`, `RobotFileReader`, `RobotFileWriter`, `RobotMath`, `RobotObjectInputStream`, `RobotReflection`, `RobotZipFile`), which the rewritten calls target. They are part of Classic 1.12.0's API jar, so adding them follows `ARCH-002`. Their checks run against the bridge's robot data directory and the robot's own class directory, through a bridge-side check service in place of Classic's thread manager.
- **A security violation disables the robot as Classic does, as far as Tank Royale allows.** Classic prints a `SYSTEM:` message, drains the robot's energy to zero and so disables it for the round. A robot class Classic refuses to load leaves the robot in the battle, disabled, every round. The bridge prints the same messages and stops the robot from acting for the rest of the round, but it cannot set a Tank Royale bot's energy, so the energy stays where it was. The register records that as an open difference.
- **New capability `CAP-010` (robot code sandbox)** with these criteria:
  - **SBX-001** (Unit): a robot class that uses a class or member Classic 1.12.0's verifier denies is refused when it loads, with Classic's message, and one that uses only what Classic allows loads.
  - **SBX-002** (Unit): the calls Classic 1.12.0 rewrites are rewritten before verification, so a robot that holds such a call in code it never runs still loads, and a robot whose code calls it is checked when the call runs.
  - **SBX-003** (Unit): a checked call is allowed where Classic allows it, writes inside the robot's data directory and reads inside its data or class directory, and a denied one throws Classic's `SecurityException` and disables the robot with Classic's message.
  - **SBX-004** (Integration): Classic's own attack robots from its test suite are stopped on the bridge as they are on Classic, and a robot that does nothing forbidden runs as before.
- **`FIO-004` loses `@draft`**: its evidence is SBX-004's file attack cases, `FileAttack` and `FileOutputStreamAttack` stopped on both engines.
- **Decisions.** `IDR-012` records that the bridge enforces exactly Classic 1.12.0's rules with no exceptions, so robots Classic 1.12.0 refuses do not run on the bridge even where LiteRumble's Classic still runs them. `PDR-010` records that code copied from Classic keeps its EPL 1.0 license and header, and how the bridge states that. `IDR-007` is spent once `FIO-004` is proven, so the digest deletes it with `IDR-012` naming it in `supersedes:`.
- **Register.** `raw-java-file-access-not-sandboxed` closes, and a new open entry, `robot-threads-not-limited`, keeps Classic's thread limit open for the next change. A deliberate entry under `IDR-012` names the robots that Classic 1.12.0 refuses and LiteRumble's Classic runs. An open entry records that a disabled robot keeps its energy.
- **Documentation.** CAP-004, C-005, the architecture overview, the guide's compatibility limits and the CHANGELOG say what the bridge now stops. The bridge's licensing note names the EPL files.

## Challenge

The assumption most likely to fail is that loading robots through a child class loader leaves honest robots working. Today every robot runs from the system class path, so a robot that looks up its own resources, relies on its class loader, or shares static state with code loaded elsewhere may behave differently. The cheapest test is to load a sample of rumble robots, including heavy ones such as `aaa.r.ScalarR` and team robots, through the new loader in a tier-1 test before porting the checked classes. If honest robots break in ways Classic does not, the loader design is revised before the rest is built, and the proposal says so.

The credible alternative is to rewrite and verify every class of a robot when the wrapper builds the bot, writing the results into the bot directory as the `run()` loop rewrite does today. It needs no class loader, but it verifies classes Classic would never load, so it would refuse robots such as `morbid.MorbidPriest` for code they may never reach, which Classic 1.12.0 does not.

An implementation could meet every criterion and still fail the maintainer if rewriting at load time made heavy robots miss their first turns: `AN-727` showed that turn 1 is already tight for them. The guard is a load-time measurement on heavy robots before and after, and the tier-3 regression watch list, run before the handoff.

## Identity allocation

`CH-044`, `CAP-010`, `SBX-001` to `SBX-004`, `IDR-012` and `PDR-010` were allocated with `clue id next`, which uses the repository's `clue/id-allocator` branch on `origin`. `IDR-011`, reserved by CH-043 and never used, stays unused.
