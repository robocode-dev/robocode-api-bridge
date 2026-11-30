# Robocode API bridge command line

The command reads Classic robot jars and generates Tank Royale JSON metadata, boot scripts and Java-source entry points. Team jars produce a grouped entry plus the member directories it references. It is released as the executable `robocode-api-bridge-<version>.jar`, with the Maven Central coordinates `dev.robocode.tankroyale:robocode-api-bridge`.

For normal use, follow the [installation and first-battle guide](../guide/README.md). The command discovers existing robot collections, stages unchanged jars into a separate managed bot root and installs the runtime and Tank Royale Bot API it carries. It requires a JDK; Classic is not a runtime prerequisite.

```text
java -jar robocode-api-bridge-<version>.jar [<robot-directory-or-classic-home>] [--output <bot-directory>]
java -jar robocode-api-bridge-<version>.jar --version
```

## Staging mode for compatibility evidence

The compatibility harness and the two-engine conformance tests manage their own staging directory:

```text
java -jar robocode-api-bridge-<version>.jar --staging <directory> [--runtime-jar <jar>] [--bot-api-jar <jar>]
```

Staging mode wraps the jars of that directory in place and replaces its `lib` directory with the runtime and Bot API. `--runtime-jar` and `--bot-api-jar` install the given jars instead of the embedded ones, for example a Bot API built locally from the same Tank Royale revision as the runner. The directory is not a managed bot root: the command keeps no ownership state there.

## Build

```powershell
.\gradlew.bat :cli:test
.\gradlew.bat :cli:fatJar :cli:smokeTest
```

The executable jar appears under `cli/build/libs`. Its tests run the jar as a separate process on JDK 11, the bridge's minimum, while JUnit runs on Java 17. Select another JDK for the command under test with `-PcliTestJavaVersion=<version>`.
