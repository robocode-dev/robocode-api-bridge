# Run existing Robocode robots in Tank Royale

The bridge runs compiled Java robot jars written for Classic Robocode on Robocode Tank Royale. The robot calls the Classic API, and the bridge translates those calls to Tank Royale. Keep your existing LiteRumble collection or robot directory: the bridge reads it and creates a separate Tank Royale bot directory.

Classic Robocode does not need to be installed or running. A Classic installation is one place the bridge can find existing robots. You do not need Git, Gradle, Maven or the compatibility test harness to use the bridge.

## What you need

- A full Java Development Kit (JDK), version 11 or newer. Generated bots start `Wrapper.java` directly as Java source, which needs the compiler supplied by a JDK. A Java Runtime Environment (JRE) alone is insufficient. [Eclipse Temurin](https://adoptium.net/temurin/releases/) is one available JDK distribution.
- The bridge itself: one file, `robocode-api-bridge-<version>.jar`, from the [bridge releases page](https://github.com/robocode-dev/robocode-api-bridge/releases). Its Maven Central coordinates are `dev.robocode.tankroyale:robocode-api-bridge`. In this guide, `<version>` means the version in that filename.
- [Robocode Tank Royale](https://github.com/robocode-dev/tank-royale/releases), minimum 1.4.0. The [1.8.0 release](https://github.com/robocode-dev/tank-royale/releases/tag/v1.8.0) is recommended, because its battles are closest to Classic, and the bridge is tested most with it. Newer stable 1.x versions are expected compatible; a new major version needs a fresh compatibility assessment. Use the GUI for the first battle. Tank Royale 1.3.x and older are not supported, because they lack the bot-name map and batched team messages that 1.4.0 introduced and the bridge uses.
- Existing Java robot jars, such as your LiteRumble collection. The bridge does not download or redistribute other authors' robots. Robots that depend on internal JDK classes and .NET robots from the old Classic plugin are not supported.

This guide documents Windows. Installation, wrapping and solo and team battles have been exercised on Windows with Eclipse Temurin JDK 25, using the published Tank Royale 1.5.0 runner and GUI. Solo and team battles have also run with the published Tank Royale 1.4.0 runner. The command and the startup of generated bots are also tested on JDK 11, the minimum. The jar also runs on Linux and macOS, but those platforms need their own installation evidence before they are supported. Compatibility within 1.x is an expectation, not a claim that every future release has been tested.

Open PowerShell and check:

```powershell
java -version
java --list-modules
```

The version must be at least 11, and the module list must contain `jdk.compiler`. If the commands are missing or select an older Java, install a JDK and set `JAVA_HOME` to its installation directory, and add its `bin` directory to `PATH`. Generated bots use `JAVA_HOME` when it is set. Restart Tank Royale after changing these environment variables so its bot processes inherit the same Java selection.

## Download and identify the bridge

Put the jar in a directory you can write to, separate from your robot collection and generated bots, for example `C:\RobocodeBridge`. Compare its SHA-256 hash with the checksum published with the release, then ask the jar to identify itself:

```powershell
Set-Location 'C:\RobocodeBridge'
Get-FileHash -Algorithm SHA256 '.\robocode-api-bridge-<version>.jar'
java -jar '.\robocode-api-bridge-<version>.jar' --version
java -jar '.\robocode-api-bridge-<version>.jar' --help
```

`--version` prints the bridge version, the exact source revision, the Tank Royale Bot API it carries and the Tank Royale and Java versions it requires. The jar carries everything it installs: the bridge runtime and the Tank Royale Bot API. Its license notices are inside the jar under `META-INF`.

## Find and wrap your robots

If you know the collection path, supply it directly. A path containing spaces must be quoted:

```powershell
java -jar '.\robocode-api-bridge-<version>.jar' 'C:\My LiteRumble robots'
```

The command searches jars in that directory and its subdirectories, including `roborumble`, `meleerumble` and `teamrumble`. It skips library, data and previously generated bot directories. Byte-identical jars in more than one division are imported once.

You can instead supply a Classic installation:

```powershell
java -jar '.\robocode-api-bridge-<version>.jar' 'C:\robocode'
```

The command reads `BOTSREP` from the installation's rumble configuration files. For example, `BOTSREP=./robots/` means the `robots` directory under that installation. A custom absolute `BOTSREP` path is also supported. If there are no configured repositories, the installation's `robots` directory is used.

For discovery, run the command from an interactive terminal without a source argument:

```powershell
java -jar '.\robocode-api-bridge-<version>.jar'
```

It reuses a remembered source or looks at the current directory, `%SystemDrive%\robocode` on Windows and `~/robocode`. With several candidates it asks you to select one; with none it asks for the robot directory or Classic installation. A separate LiteRumble collection may not appear in Classic's configuration, so supply its path when necessary. The command does not search the entire disk. Scripts without an interactive terminal must supply a source when discovery is ambiguous.

By default, generated bots live under `RobocodeBridge\bots` in your user home directory. To choose another location:

```powershell
java -jar '.\robocode-api-bridge-<version>.jar' 'C:\My LiteRumble robots' --output 'D:\Tank Royale bots'
```

Sources and output must be separate, non-overlapping directories, and the output must not contain the bridge jar. Source jars remain unchanged. Each imported jar is copied into the output, and the command installs the runtime libraries automatically. Learned data belongs to each generated bot's `.data` directory. Data embedded in a robot jar is seeded when absent; existing external Classic learned-data files are not automatically migrated.

The final summary reports imported, reused and failed jars. A failure produces a nonzero exit code and names the failing jar. A conflicted or incomplete team is not a successful import. Keep the error when reporting a problem; another jar's success does not clear it.

## First battle in Tank Royale

1. Start the Tank Royale GUI using the [upstream installation instructions](https://robocode.dev/articles/installing-robocode.html).
2. Open **Config > Bot Root Directories** and add the exact bot root printed by the command. Add the generated output directory, not your original collection or the directory with the bridge jar. Generated bot directories are immediate children of this root. The GUI translates its menus, so a Danish GUI, for example, shows **Indstillinger > Bot-rodmapper** for this dialog and **Kamp > Start kamp** for a new battle.
3. Create a battle, select two imported solo robots, boot them and start the battle. Confirm that both join and act. Start with a small battle before trying a large collection.
4. For a team battle, select complete team entries. A team entry refers to its generated member directories, including independent copies when a member appears repeatedly. Selecting individual members as solo bots does not create a team. The GUI lists each team directory once per bot root. To run a team against itself, wrap its jar into a second output root as well, add both roots, and boot the team entry from each.

Leave the generated member directories, JSON configuration, scripts, copied jars and `lib` directory together. Renaming or moving only part of this tree can break classpaths and team references.

## Use the bridge from a program

A program, such as the Tank Royale GUI, can drive the bridge with `--json`. For `--version` and for an import, the command then writes exactly one JSON document to standard output and its progress to standard error, and it never prompts. The exit codes are the same as without `--json`. `--help` and `--staging` are for people and testing and are not part of this interface.

```powershell
java -jar '.\robocode-api-bridge-<version>.jar' --version --json
java -jar '.\robocode-api-bridge-<version>.jar' 'C:\My LiteRumble robots' --output 'D:\Tank Royale bots' --json
```

Every document has `"format": 1`. Within format 1, fields may be added but are never removed or given another meaning, so a program should ignore fields it does not know. `kind` says which document it is:

- `version`: `bridge` (`version`, `revision`, `uncommittedChanges`), `botApi` (`version`, `locallyBuilt`), `tankRoyale` (`minimum`, `compatibleMajor`) and `java` (`minimum`, `requiresCompiler`). A program can compare its Tank Royale version with `minimum` and `compatibleMajor` before it imports anything.
- `import`: `outcome` (`success` or `failed-jars`), the `botRoot` to add to Tank Royale, the `sources`, and `jars`, with each unique jar's `path`, `sha256`, `status` (`imported`, `reused` or `failed`), its `bots` directories and, when it failed, an `error`.
- `error`: an `error` with a stable `code` and a `message`. The codes are `invalid-arguments`, `source-required` (no source was given or remembered and the command would have had to ask), `missing-jdk`, `damaged-package`, `no-robot-jars`, `output-busy` and `failed` for anything else.

A Java older than 11 cannot start the command at all, so a program should check the Java version itself before running it.

## Upgrade and repeat an import

Download the newer jar and run it against the same bot output. The command remembers the source for that output. Reimport updates the managed runtime libraries and preserves existing learned data and unrelated files. Do not delete the output's `.bridge-state.properties`: it records ownership and the remembered source. Back up the entire output before moving or manually editing it.

If the source moved, supply its new location explicitly. To move the output, copy the entire bot root, select it with `--output` and update Tank Royale's configured root. Removing a jar from the source does not automatically delete an already imported bot. Use a fresh output root when you want a newly selected collection.

The command refuses an existing unmanaged bot directory or an unmanaged conflicting bridge library. Use a separate output root to keep an existing setup intact. Two different jars declaring the same robot identity are reported as a conflict; choose the intended source collection rather than merging those robots under one name.

## Troubleshooting and reports

| Symptom | What to check |
|---|---|
| "A full JDK 11 or newer is required", or `java` is not found | The Java that ran the command has no compiler. Check `JAVA_HOME`, `PATH`, `java -version` and `jdk.compiler` in `java --list-modules`. Use a full JDK 11 or newer and restart the terminal and Tank Royale after changing the environment. |
| `UnsupportedClassVersionError` when starting the jar | The Java is older than 11. Install a JDK 11 or newer. |
| "Embedded library is missing" or "is changed" | The jar is incomplete or damaged. Download it again and compare its checksum; no Maven download is needed during normal use. |
| No source found or a remembered source disappeared | Supply the current collection path or Classic installation explicitly. Check custom `BOTSREP` settings. |
| Access denied, overlapping directories or a redirected destination | Choose a writable, separate output outside the collection. Symbolic-link or redirected output destinations are refused. |
| No robot metadata, a class missing or a team member missing | Check that you have the original complete robot or team jar. Supply the reported jar and error with your issue; do not alter the jar to suppress the failure. |
| An imported bot is missing from Tank Royale | Add the exact output root printed by the command. Check that the import summary recorded success and refresh Tank Royale's bot selection. |
| A bot fails to launch or remains idle | Check the selected Java and Tank Royale versions, the bot console and booter/server logs. Use the documented minimum runtime or a newer compatible stable version. |
| Output is being updated by another process | Wait for the other bridge process to finish. An OS file lock prevents concurrent updates; a leftover lock filename alone is harmless. |

Capture the command's output in PowerShell:

```powershell
java -jar '.\robocode-api-bridge-<version>.jar' 'C:\My LiteRumble robots' 2>&1 | Tee-Object -FilePath '.\robocode-api-bridge.log'
```

To report a problem with the bridge, use the [bridge problem form](https://github.com/robocode-dev/robocode-api-bridge/issues/new?template=bridge_problem.yml). It asks for the output of `--version`, `java -version`, the Tank Royale version, your OS, the exact command and import summary, and the relevant bot console and booter/server messages. Identify the original robot jar and version; include its SHA-256 hash when possible. Redact secrets and private paths before sharing logs. You do not need to install Classic or run the development harness to report a failure.

## What a version promises

Versions follow semantic versioning. Within a major version, these stay compatible: the reproduced Classic `robocode.*` API that robots were compiled against, the command's arguments, exit codes and generated bot-root layout, and the published Maven coordinates and release file name. A version number does not promise that every legacy robot behaves exactly as it did in Classic. Known limitations are listed below and in the changelog, and fixes ship in later minor and patch versions.

## Compatibility limits

A completed battle does not establish identical Classic behavior or scores. Most robots behave as in Classic, but not every robot behaves or scores exactly the same yet, and compatibility is still being improved.

Tank Royale hides opponents' real identities. A robot that depends on an opponent's real name, class, package or version can behave differently, even when anonymous tracking names work correctly. Teammate identities and messaging are supported separately.

A team leader that moves with blocking calls such as `ahead()` still sends its queued team messages every turn, so droids that wait for orders receive them. With Tank Royale 1.5.0 and older, a team message can be lost when the sending robot is too slow for a turn and its next turn's orders reach the server first. Tank Royale 1.6.0 fixes this in its server. Classic has a similar weakness of its own: when a sender is late for a turn, Classic can lose one of its messages, and versions before 1.14.0 can also deliver one twice. A robot that falls three or more turns behind, for example during a long garbage-collection pause, keeps the team messages that reach it meanwhile and receives them when it runs again, as in Classic. Two MyFirstTeam entries fire and score in Windows battles with the Tank Royale 1.5.0 runner and GUI.

A robot that loads slowly can miss its first turn on Tank Royale, because Classic gives every robot extra time at the start of a round. Tank Royale 1.7.0 and later also give the first turn more time than the others, but less than Classic. After a round, Classic gives a robot that is still alive some more turns. Tank Royale does not, so a robot that waits for a turn there, for example with `turnRight()`, skips the rest of its `onRoundEnded`. A robot's `onRoundEnded` and `onBattleEnded` can run while its other code still runs, which never happens in Classic. A robot that empties its lists there, such as `gre.svman4.Morfeas`, can then fail in some battles. On Tank Royale 1.7.0 and older, the gun is ready to fire again one turn later than on Classic, a team has no leader with extra energy but gets points for hitting its own members, and robots brake, turn and ram by rules that differ from Classic's. Use Tank Royale 1.8.0 or later for battles that are closest to Classic. When no bullet has hit a robot for 450 turns, Tank Royale takes energy from every robot each turn: 1 on Tank Royale 1.8.0 and later, and 0.1 on older versions. Classic takes 0.1, and takes nothing as long as the robots spend energy, for example by firing. Two bullets that meet on exactly the same line, for example when two robots shoot at each other along a wall, destroy each other on Tank Royale and on Classic 1.14.0. On older Classic versions they pass through each other. If every participant in a battle scores zero, Tank Royale (observed through 1.5.0) gives every row rank zero; that comes from Tank Royale's ranking, not from the bridge. When the last robots destroy each other in the same turn, Tank Royale can tell both that they won the round. Tank Royale 1.4.0 can report one bullet's outcome more than once, and can let a robot scan an opponent before that turn's damage is applied; Tank Royale 1.5.0 fixes both.

The bridge implements the Classic file APIs reached through `getDataFile` and `getDataDirectory`, and it checks robot code the way Classic 1.12.0 does. A robot class that uses something Classic forbids, such as a network socket, playing sound or starting another program, is refused when it loads. File access outside the robot's own directories is refused when the robot tries it. Running more than five threads of its own at once also breaks Classic's rules, which Classic checks every turn. A robot that breaks these rules is disabled for the rest of the round, or for the whole battle if it could not load. Classic also drains such a robot's energy. Tank Royale does not allow that, so on the bridge the robot keeps its energy and stands still. A few robots that the LiteRumble client still runs use something Classic 1.12.0 forbids, and the bridge refuses them as Classic 1.12.0 does. A team whose members are packaged in other jars cannot be imported yet; the members must be in the team's own jar.

## Building the bridge (maintainers)

End users can use the released jar directly. Maintainers need Git, a JDK 17 to 21 to run Gradle, and installed JDK 11 and JDK 17, which the build uses as toolchains for the bridge's Java 11 code and its Java 17 tests. Gradle finds installed JDKs itself; it does not download them. From a checkout:

```powershell
.\gradlew.bat :runtime:test :cli:test
.\gradlew.bat build-release smokeTestRelease
```

The runtime jar appears in `runtime/build/libs` and the executable `robocode-api-bridge-<version>.jar` in `cli/build/libs`, each with sources and Javadoc jars. The version comes from the repository's `VERSION` file, and the jar records the source revision and whether the checkout had uncommitted changes. A build that selects a locally built Tank Royale Bot API with `-PtankRoyaleBotApiVersion` cannot be published. Update the third-party notice inventory in `cli/src/main/resources/META-INF/THIRD-PARTY.md` and `cli/compatibility.properties` when changing the Bot API version.

Publishing to Maven Central and creating the GitHub release are separate steps that require the maintainer's explicit authorization for that release. They upload the already verified jar rather than silently rebuilding different bytes.
