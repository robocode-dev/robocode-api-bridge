# Changelog

## [Unreleased]

- A team robot that falls three or more turns behind, for example during a long garbage-collection pause, now receives the team messages sent to it meanwhile, as in Classic. Bridge 1.0.0 lost them, because the Tank Royale Bot API discards events more than two turns old.
- A message a team robot sends to itself is no longer delivered inside one of its message handlers that calls `execute()` or another blocking method. As in Classic, it now arrives after that handler returns.

## [1.0.0] - 2026-12-05 - First public release

This is the first release of the Robocode API bridge.

The bridge lets robots written for Classic Robocode fight in Robocode Tank Royale, without changing or recompiling them. You point it at your existing robot jars, such as a LiteRumble collection or a Classic Robocode installation. It turns each robot into a Tank Royale bot, and the robot then runs on Tank Royale through a reproduction of the Classic robot API.

Use it with Robocode Tank Royale 1.4.0 or newer and a full JDK 11 or newer.

To get started, download `robocode-api-bridge-1.0.0.jar`, run it with `java -jar` on your robot jars, and add the bot directory it prints to Tank Royale. The [guide](https://github.com/robocode-dev/robocode-api-bridge/blob/main/guide/README.md) explains each step, teams, upgrades and troubleshooting.

Good to know:

- Within version 1, the Classic robot API, the command's arguments and exit codes, the generated bot directories and the Maven Central coordinates stay compatible.
- Most robots behave as in Classic, but not every robot behaves or scores exactly the same yet. Robots that depend on an opponent's real name, raw file access outside their data directory, or internal JDK classes can behave differently.
- If a robot does not import or behaves differently than in Classic, report it with the [bridge problem form](https://github.com/robocode-dev/robocode-api-bridge/issues/new?template=bridge_problem.yml).
