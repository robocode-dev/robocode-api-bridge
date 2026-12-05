# Changelog

## [1.0.0] - 2026-12-05 - First public release

The first public release of the Robocode API bridge. It runs compiled Java robots written for Classic Robocode on Robocode Tank Royale without changing them. Download `robocode-api-bridge-1.0.0.jar`, run it with `java -jar` on your existing robot jars or Robocode installation, and add the bot directory it prints to Tank Royale.

### What 1.0.0 promises

Within version 1, these stay compatible: the Classic `robocode.*` API that robots were compiled against, the command's arguments, exit codes and generated bot-directory layout, and the Maven Central coordinates `dev.robocode.tankroyale:robocode-api-bridge` and `dev.robocode.tankroyale:robocode-api-bridge-runtime` with the release file name `robocode-api-bridge-<version>.jar`. The version does not promise that every legacy robot behaves exactly as in Classic Robocode; fixes ship in later 1.x releases.

### Known limitations

- A completed battle does not mean identical Classic behavior or scores. Compatibility is still being improved.
- Tank Royale hides opponents' real identities. A robot whose strategy depends on an opponent's real class, package or version can behave differently, even though anonymous tracking names work.
- The bridge implements the Classic file APIs reached through `getDataFile` and `getDataDirectory`, but not the rest of Classic's sandbox for raw file access, threads, reflection or sockets. Run robots you trust.
- Robots that depend on internal JDK classes, and .NET robots from the old Classic plugin, are not supported.
- If every participant in a battle scores zero, Tank Royale (observed through 1.5.0) ranks every row zero. That comes from Tank Royale's ranking, not from the bridge.
- Tank Royale 1.4.0 or a newer 1.x release is required, and 1.5.0 is the tested default; Tank Royale 1.3.x and older are not supported.
- With Tank Royale 1.5.0 and older, a team message can be lost when the sending robot is too slow for a turn and its next turn's orders reach the server first. Classic never loses a team message. The cause is in the Tank Royale server and is corrected for its next release.
- A full JDK 11 or newer is required, because generated bots start as Java source. Installation and battles are documented and tested on Windows; Linux and macOS need their own installation evidence before they are supported.

### Changes

- The bridge is now one executable jar, `robocode-api-bridge-<version>.jar`, run with `java -jar`. It replaces the ZIP package and its `wrap-robots` launch scripts. Download the jar and run it against your existing bot output to upgrade: learned data is kept. The runtime it installs has its own Maven Central coordinates, `dev.robocode.tankroyale:robocode-api-bridge-runtime`.
- Programs, such as the Tank Royale GUI, can drive the command with `--json`: it writes one versioned JSON document with the version and compatibility, each jar's import result, or a coded error, and never prompts. The guide describes the documents.
- The command accepts a bot directory written with a Windows short name, such as `C:\Users\RUNNER~1`, instead of refusing it as a redirected destination; symbolic links and junctions are still refused.
- The command checks that it runs on a full JDK and explains how to fix it when the Java has no compiler, instead of failing later when a generated bot starts.
- Robots that call `getStringX()` or `getStringY()` on RobocodeGL shapes, or print a `Bullet`, now behave as in Classic instead of failing or printing a different text.
- The reproduced Classic API sources carry Classic's copyright and Eclipse Public License notices again, and every jar includes both the Apache-2.0 and EPL-1.0 license texts.
- Clarify the bridge's current compatibility limits and distinguish anonymous opponent tracking from strategies that require real opponent identities.
- Preserve Classic's missing-data-file behavior for robots compiled before Robocode 1.8.2, so older bots do not read an empty file where Classic reports the file missing.
- Use the active bridge peer's energy when transforming terminal run loops in interface-based robots, so classes without `getEnergy()` can finish cleanly at round boundaries.
- Return `null` from `getTeammates()` when a legacy solo robot has no teammate IDs, matching Classic and preventing bots from indexing an empty array.
- Keep `getOthers()` aligned with the delivered turn and drop scans after their target dies, matching Classic event delivery and preventing legacy bots from indexing an empty opponent list.
- Map Tank Royale's one-based turns to Classic's zero-based robot time, so startup logic and status snapshots observe the same turn as Classic.
- Map Tank Royale event timestamps onto Classic's zero-based round time, so event callbacks and robot status report the same time for a turn.
- Defer a bullet-hit callback until `fireBullet()` callers can register the returned bullet, matching Classic's callback ordering and preventing legacy robots from failing on same-turn hits.
- Route legacy `Robot.stop(boolean)` overwrite calls to the matching Tank Royale API, preserving saved movement when the robot calls `stop(true)`.
- Truncate legacy robot and team author metadata to the Bot API's 50-character limit so long author names do not prevent wrapped bots from starting.
- Trim legacy robot and team author metadata in generated bot JSON so it matches the Bot API's canonical author identity and does not block bot startup.
- Copy a robot's bundled data file when `getDataFile()` resolves it, and create an empty file when no bundled resource exists, matching Classic's file initialization behavior.
- Transform infinite loops in direct `JuniorRobot` subclasses using their `energy` field, so wrapped robots stop at round boundaries without calling a missing `getEnergy()` method.
- Transform terminal `do-while(true)` robot run loops so the bridge can stop them cleanly at round boundaries, matching the existing stop behavior for other infinite-loop bytecode shapes.
- Include living teammates in `getOthers()` and robot status, and keep that count from increasing when the robot dies.
- Preserve the bullet object and hash code returned by firing when delivering later bullet events, so legacy robots can retrieve statistics stored under that bullet.
- Register blocking fire commands before advancing the turn, and return null when the gun cannot fire instead of returning an untracked bullet.
- Keep known classic bot names consistent across scans, team messages, bullets, collisions, and robot-death events so legacy robots can match events to their recorded teammates.
- Give unmapped Tank Royale bots stable Classic-shaped anonymous names in legacy events while preserving names the Bot API provides, so robots that parse package, class, or version fields can keep running when opponent names are hidden.
- Preserve projectile callback timestamps so legacy robots can match bullet outcomes to the turn when they occurred.
- Batch multiple team messages sent in one turn while preserving their order and directed recipients, and retain the existing transport for a single message.
- Split batches that exceed Tank Royale's per-message byte limit while preserving message order and recipients, so a large same-turn queue does not terminate the robot turn.
- Keep oversized legacy team-message queues within Tank Royale's per-turn logical-payload limit and carry remaining messages into later turns instead of failing the robot turn.
- Build on the published Tank Royale Bot API 1.5.0 from Maven Central. The bridge requires Tank Royale 1.4.0 or a newer 1.x release; Tank Royale 1.3.x and older are not supported.
- Deliver each round's initial status callback before the legacy robot's `run()` method, matching Classic Robocode and preventing robots from reading uninitialized callback state.
- Deliver the start status exactly once before `run()` and show no pending status event before a robot's first `execute()` in a round, as in Classic, even when the robot started slowly and Tank Royale had already moved on to the next turn. A robot that falls behind receives one status per `execute()`, for its newest turn, as in Classic.
- Preserve Classic's five-open-stream limit across rounds when legacy robots leave streams open, so the bridge reports the same stream-limit failures.
- Preserve classic scan target names and stable string identity so legacy robots continue to recognize repeated scans of the same bot.
- Match classic data-quota accounting when a robot replaces an existing file, so repeated rewrites do not consume quota cumulatively.
- Fixed legacy bot startup and round-transition lifecycle races by attaching peers after game setup and containing stale callback tick errors during shutdown.
- Preserved classic handler-exception reporting by surfacing legacy callback failures at the bridge boundary while retaining Tank Royale's event queue.
- Restored classic team names, including battle-wide duplicate suffixes, through the Tank Royale name map for team identity, teammate lookup, directed messaging, and message-event senders when paired with the matching Tank Royale Bot API and runner.
- Echo direct team messages addressed to the sending robot back to its message callback, matching Classic Robocode.
- Resolve a team member's class from its matching archive entry when duplicated robot properties metadata would otherwise stop team staging.
