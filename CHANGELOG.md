# Changelog

## [Unreleased]

### Fixed

- `onRoundEnded` and `onBattleEnded` now wait, for up to a second, until the robot has finished what it was doing in its last turn. In Classic they never run at the same time. On the bridge they could, and a robot that empties its lists there, such as `gre.svman4.Morfeas`, then failed in some battles.
- `HitByBulletEvent.getBearing()` now gives the direction the bullet came from, measured from the robot's heading before the turn, as in Classic. It gave the direction to the place where the bullet was, so a robot that turns by this number to get out of the way turned wrongly.
- `HitWallEvent.getBearing()` now points at the wall the robot hit. At the top and bottom walls the number had no meaning, and near a corner it could point at the wrong wall.
- After `fireBullet()`, a robot is now told of that bullet's hit when it happens. Before, a robot that went on with calls such as `ahead()` and `turnRight()` was told only when it fired again or called `execute()`, often many turns later.
- A blocking `ahead()` or `back()` no longer takes one turn more than in Classic when the robot starts from standstill, and some large blocking turns, such as `turnGunRight(360)`, no longer take one turn less.
- `scan()` in a scan handler, and any blocking call after `setInterruptible(true)`, now takes its turn before a newer event can interrupt the handler, as in Classic. Before, an event that was already waiting could interrupt it at once.
- A robot whose handlers make blocking calls no longer gets events that are two turns old. Classic drops them.
- A bullet event now also carries the `Bullet` the robot got when it fired when a handler such as `onCustomEvent` takes several turns right after the shot. Before, it could carry another object, and the robot's own `Bullet` stayed active.
- The gun now has the heat of 3 in a round's first turn, as in Classic. It had already cooled once, so a robot could fire its first shot of every round one turn too early.
- A scan or a collision with another robot that the robot handles late now has the bearing and distance of the turn it happened in, as in Classic. They were worked out from where the robot had moved to since, which happened after every shot of a robot that calls `fire()` in a handler that comes before its scans.

### Known limitations

- Most robots behave as in Classic, but not every robot behaves or scores exactly the same yet.
- Tank Royale hides opponents' identities, so a robot that depends on an opponent's real name, class, package or version can behave differently.
- A robot that breaks Classic's security rules is disabled but keeps its energy, because Tank Royale does not let the bridge drain it as Classic does.
- A few robots that the LiteRumble client still runs use something Classic 1.12.0 forbids, so the bridge refuses them as Classic 1.12.0 does.
- When a sender is late for a turn, Classic can lose one of its messages, and versions before 1.14.0 can also deliver one twice. The bridge delivers each message once.
- When a robot is too slow for a turn on Tank Royale, its next orders can overtake the late ones. Two of its team messages can then arrive in the wrong order, and the robot follows the older orders for a turn.
- A robot that loads slowly can miss its first turn on Tank Royale, because Classic gives every robot extra time at the start of a round. Tank Royale also gives the first turn more time, but less than Classic.
- After a round, Classic gives a robot that is still alive some more turns. Tank Royale does not, so a robot that waits for a turn there, for example with `turnRight()`, skips the rest of its `onRoundEnded`.
- When no bullet has hit a robot for 450 turns, Tank Royale takes 1 energy from every robot each turn. Classic takes 0.1, and takes nothing as long as the robots spend energy, for example by firing.
- Two bullets that meet on exactly the same line, for example when two robots shoot at each other along a wall, destroy each other on Tank Royale and on Classic 1.14.0. On Classic 1.14.0 they can still pass when that line is slanted, because of rounding, and on older versions they always pass through each other.
- Tank Royale takes energy from every robot that hits a wall. Classic takes none from a robot that extends `Robot` or `JuniorRobot` and not `AdvancedRobot`.
- If every participant in a battle scores zero, Tank Royale gives every row rank zero.
- When the last robots destroy each other in the same turn, Tank Royale can tell both that they won the round.
- A team whose members are packaged in other jars cannot be imported yet.

## [1.2.0] - 2027-01-01 - Battles by Classic's rules on Tank Royale 1.8.0

**This version needs Tank Royale 1.8.0 or a later 1.x release.** Upgrade Tank Royale first, and then import your robots again with this version. If you stay on Tank Royale 1.4.0 to 1.7.0, keep using bridge 1.1.0. Do not use bridge 1.1.0 or older with Tank Royale 1.8.0, because it turns some robots' radar wrongly there.

### Changed

- The oldest supported Tank Royale version is now 1.8.0 instead of 1.4.0. Its server follows Classic in several rules that older servers do not: the gun is ready to fire again in the same turn as in Classic, robots brake, turn and ram as in Classic, and a team gets no points for hitting its own members.
- When the server is older than that, each robot now says so in its console at the start of the battle.
- The bridge now carries the Tank Royale 1.8.0 Bot API instead of 1.5.0.

### Added

- The first member of an imported team is now its leader, as in Classic. It starts with 200 energy, or 220 if it is a droid, and each teammate still in the battle loses 30 energy when it is destroyed.

### Fixed

- A newer event now interrupts a handler that has called `setInterruptible(true)`, and a newer scan interrupts an `onScannedRobot` that calls `scan()`, as in Classic. In earlier versions the robot finished handling the old event first.
- An event that comes while a handler makes a blocking call is now handled as soon as that handler ends, as in Classic, and not only at the robot's next turn.
- A team robot that falls three or more turns behind now receives the team messages that reach it meanwhile in the order they were sent, as in Classic. On a heavily loaded machine the newest could arrive before the older ones.
- Such a robot also receives those messages before a scan or another event of lower priority from a later turn. While it handles one of them, `getMessageEvents()` also lists the other late messages delivered along with it and no longer lists the message itself.
- When a teammate sends several messages in one turn, each now counts as a message of its own, as in Classic. While the robot handles the first, `getMessageEvents()` lists the others and `clearAllEvents()` removes them. If that handler makes blocking calls for two turns or more, the others are discarded, as in Classic, unless the robot has made the handler interruptible.
- A team message that arrives while one of the robot's message handlers is slow is no longer lost when a later handler makes a blocking call and the robot then falls two or more turns behind.
- A team robot can again send its teammates a bullet it fired. Bridge 1.1.0 lost such a message, and every message that contained such a bullet.
- `setMaxTurnRate` now takes degrees, as in Classic. The bridge treated the value as radians, so a robot that asked for at most 10 degrees per turn could turn its body only 0.17 degrees.
- A negative value in `setMaxTurnRate` or `setMaxVelocity` now counts by its size, as in Classic. The bridge made it zero, so a `RateControlRobot` could not drive backwards.
- A robot that passes `NaN` to `setMaxTurnRate` or `setMaxVelocity` now keeps its former maximum, as in Classic. In earlier versions it could stop with an exception.
- A shot stronger than 3 now costs the robot 3 energy, as in Classic. Tank Royale fired a bullet of power 3 but took the whole requested power, so a robot that asked for a very strong shot lost almost all its energy at once.
- `getEnergy()` and `getGunHeat()` now count a shot as soon as the robot has fired it, as in Classic, and a second shot in the same turn is refused. On the bridge both changed a turn later, and the second shot replaced the first.
- A shot weaker than 0.1 is now fired with power 0.1, and a robot with less energy than a shot costs fires with the energy it has left, down to 0.1, as in Classic. In earlier versions neither was fired.
- An opponent without energy now always reads as 0 in scans, collisions and bullet hits, as in Classic, rather than as a negative value when it is destroyed.
- `setAdjustRadarForGunTurn` now also makes the radar independent of the body, as in Classic, unless the robot has set `setAdjustRadarForRobotTurn` itself.
- An `AdvancedRobot` no longer gets help with aiming that Classic gives only to simpler robots, and those robots now keep that help whatever they set.
- `turnAheadLeft`, `turnAheadRight`, `turnBackLeft` and `turnBackRight` of a `JuniorRobot` now drive the same curve as in Classic. The bridge turned the robot the opposite way or not at all.
- A `JuniorRobot` that drives curves in an endless loop now stops when it dies or the round ends. Its thread kept running and slowed down the rounds that followed.
- A robot that makes blocking calls in an event handler now gets `onStatus` for those turns as in Classic, and `getTime()` and `getOthers()` no longer lag behind. The bridge dropped a status that had to wait for an older event, so a `JuniorRobot` could miss its shots.
- A robot that has called `stop()` or `setStop()` can now move and turn before it calls `resume()`, as in Classic. On the bridge it stood still until then, and some robots did so for whole battles.
- A new round now starts with the full turn rate and velocity and with the independence flags off, as in Classic. In earlier versions they stayed as the robot had set them in the round before.
- A custom event is now handled at the priority of its condition, as in Classic. On the bridge all custom events had priority 80, so a robot that does its work in a custom event of low priority, such as `cs.Nene`, never saw its enemy.
- `setEventPriority` and `getEventPriority` now also take the full name of an event class, such as `robocode.ScannedRobotEvent`, and report an unknown name in the robot's console, as in Classic. Both stopped the robot with an exception. A priority outside 0 to 99 is adjusted, and system events keep theirs.
- A custom condition that a robot adds twice now gives two events in a turn, as in Classic.
- `Event.setPriority` now sets the priority. The bridge ignored every value from 0 to 99. As in Classic, an event the robot has received keeps its priority.
- When every robot has run out of energy, each now gets `onDeath` and nobody gets `onWin`, as in Classic. On the bridge a robot was only told that the round had ended, so a robot that plays differently after it has died, such as `dsekercioglu.mega.WhiteFang`, never did.
- A robot that makes a blocking call in `onRoundEnded`, such as `turnRight`, now plays all rounds. The call cut it off from the server, so it took no part in the rounds that followed.
- A robot now gets `onDeath` after the other events of its last turn, as in Classic. On the bridge `onDeath` came first, so a robot that saves what it has learned there missed the bullet that destroyed it, and one that clears its data there, such as `jw.Booring`, could fail on that bullet.
- A robot that makes a blocking call in `onWin`, such as a victory dance, no longer gets the other events of the round's last turn after it, as in Classic.
- `isTeammate` now answers true for the robot's own name, as in Classic. A robot that keeps itself on its list of robots took itself for an enemy, so `cb.fire.Firestarter` aimed at itself and missed most of its shots.

### Known limitations

- Most robots behave as in Classic, but not every robot behaves or scores exactly the same yet.
- Tank Royale hides opponents' identities, so a robot that depends on an opponent's real name, class, package or version can behave differently.
- A robot that breaks Classic's security rules is disabled but keeps its energy, because Tank Royale does not let the bridge drain it as Classic does.
- A few robots that the LiteRumble client still runs use something Classic 1.12.0 forbids, so the bridge refuses them as Classic 1.12.0 does.
- When a sender is late for a turn, Classic can lose one of its messages, and versions before 1.14.0 can also deliver one twice. The bridge delivers each message once.
- When a robot is too slow for a turn on Tank Royale, its next orders can overtake the late ones. Two of its team messages can then arrive in the wrong order, and the robot follows the older orders for a turn.
- A robot that loads slowly can miss its first turn on Tank Royale, because Classic gives every robot extra time at the start of a round. Tank Royale also gives the first turn more time, but less than Classic.
- After a round, Classic gives a robot that is still alive some more turns. Tank Royale does not, so a robot that waits for a turn there, for example with `turnRight()`, skips the rest of its `onRoundEnded`.
- A robot's `onRoundEnded` and `onBattleEnded` can run while its other code still runs, which never happens in Classic. A robot that empties its lists there, such as `gre.svman4.Morfeas`, can then fail in some battles.
- When no bullet has hit a robot for 450 turns, Tank Royale takes 1 energy from every robot each turn. Classic takes 0.1, and takes nothing as long as the robots spend energy, for example by firing.
- Two bullets that meet on exactly the same line, for example when two robots shoot at each other along a wall, destroy each other on Tank Royale and on Classic 1.14.0. On older Classic versions they pass through each other.
- If every participant in a battle scores zero, Tank Royale gives every row rank zero.
- When the last robots destroy each other in the same turn, Tank Royale can tell both that they won the round.
- A team whose members are packaged in other jars cannot be imported yet.

## [1.1.0] - 2026-12-17 - Classic's robot sandbox and team message fixes

### Added

- The bridge now checks robot code the way Classic 1.12.0 does. A robot that uses something Classic forbids, such as a network socket, playing sound, another program or reflection on the bridge itself, is refused when it loads, and file access outside the robot's own directories is refused when the robot tries it. A robot that runs more than five threads of its own at once is stopped too. Such a robot is disabled with Classic's messages. Bridge 1.0.0 let robot code do all of this.

### Fixed

- A team robot that falls three or more turns behind, for example during a long garbage-collection pause, now receives the team messages sent to it meanwhile, as in Classic. Bridge 1.0.0 lost them, because the Tank Royale Bot API discards events more than two turns old.
- A robot hit by a bullet in the same turn it hits a wall or another robot now handles the bullet hit last, as in Classic. Bridge 1.0.0 had the default priorities of bullet hits and robot collisions swapped.
- A custom event now fires once in the turn its condition becomes true, as in Classic. Bridge 1.0.0 could fire it again in the next turn.
- A robot that is destroyed now reads an energy of 0, as in Classic, rather than a negative value.

### Known limitations

- Most robots behave as in Classic, but not every robot behaves or scores exactly the same yet.
- Tank Royale hides opponents' identities, so a robot that depends on an opponent's real name, class, package or version can behave differently.
- A robot that breaks Classic's security rules is disabled but keeps its energy, because Tank Royale does not let the bridge drain it as Classic does.
- A few robots that the LiteRumble client still runs use something Classic 1.12.0 forbids, so the bridge refuses them as Classic 1.12.0 does.
- With Tank Royale 1.5.0 and older, a team message can be lost when the sending robot is too slow for a turn. Tank Royale 1.6.0 fixes this.
- When a sender is late for a turn, Classic can lose one of its messages or deliver one twice. On Tank Royale 1.6.0 the bridge delivers each message once.
- A robot that loads slowly can miss its first turn on Tank Royale, because Classic gives every robot extra time at the start of a round and Tank Royale does not.
- If every participant in a battle scores zero, Tank Royale gives every row rank zero.
- When the last robots destroy each other in the same turn, Tank Royale can tell both that they won the round.
- Tank Royale 1.4.0 can report one bullet's outcome more than once, and can let a robot scan an opponent before that turn's damage is applied. Tank Royale 1.5.0 fixes both.
- A team whose members are packaged in other jars cannot be imported yet.

## [1.0.0] - 2026-12-05 - First public release

This is the first release of the Robocode API bridge.

The bridge lets robots written for Classic Robocode fight in Robocode Tank Royale, without changing or recompiling them. You point it at your existing robot jars, such as a LiteRumble collection or a Classic Robocode installation. It turns each robot into a Tank Royale bot, and the robot then runs on Tank Royale through a reproduction of the Classic robot API.

Use it with Robocode Tank Royale 1.4.0 or newer and a full JDK 11 or newer.

To get started, download `robocode-api-bridge-1.0.0.jar`, run it with `java -jar` on your robot jars, and add the bot directory it prints to Tank Royale. The [guide](https://github.com/robocode-dev/robocode-api-bridge/blob/main/guide/README.md) explains each step, teams, upgrades and troubleshooting.

Good to know:

- Within version 1, the Classic robot API, the command's arguments and exit codes, the generated bot directories and the Maven Central coordinates stay compatible.
- Most robots behave as in Classic, but not every robot behaves or scores exactly the same yet. Robots that depend on an opponent's real name, raw file access outside their data directory, or internal JDK classes can behave differently.
- If a robot does not import or behaves differently than in Classic, report it with the [bridge problem form](https://github.com/robocode-dev/robocode-api-bridge/issues/new?template=bridge_problem.yml).
