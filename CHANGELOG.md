# Changelog

## [1.0.0] - 2026-12-05 - First public release

This is the first release of the Robocode API bridge.

The bridge lets robots written for Classic Robocode fight in Robocode Tank Royale, without changing or recompiling them. You point it at your existing robot jars, such as a LiteRumble collection or a Classic Robocode installation. It turns each robot into a Tank Royale bot, and the robot then runs on Tank Royale through a reproduction of the Classic robot API.

Use it with Robocode Tank Royale 1.5.1 or newer. It also runs on Tank Royale 1.4.0 and 1.5.0, but there a team message can be lost when the sending robot is too slow for a turn. You need a full JDK 11 or newer.

To get started, download `robocode-api-bridge-1.0.0.jar`, run it with `java -jar` on your robot jars, and add the bot directory it prints to Tank Royale. The [guide](https://github.com/robocode-dev/robocode-api-bridge/blob/main/guide/README.md) explains each step, teams, upgrades and troubleshooting.

Good to know:

- Within version 1, the Classic robot API, the command's arguments and exit codes, the generated bot directories and the Maven Central coordinates stay compatible.
- Most robots behave as in Classic, but not every robot behaves or scores exactly the same yet. Robots that depend on an opponent's real name, raw file access outside their data directory, or internal JDK classes can behave differently.
- If a robot does not import or behaves differently than in Classic, report it with the [bridge problem form](https://github.com/robocode-dev/robocode-api-bridge/issues/new?template=bridge_problem.yml).
