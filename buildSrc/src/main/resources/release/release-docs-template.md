
## Install

**Requirements:** a full JDK 11 or newer, and Robocode Tank Royale 1.8.0 or a newer 1.x release. Older versions are not supported; [bridge 1.1.0](https://github.com/robocode-dev/robocode-api-bridge/releases/tag/v1.1.0) works with Tank Royale 1.4.0 to 1.7.0.

1. Download `robocode-api-bridge-{VERSION}.jar` below, and check it against `robocode-api-bridge-{VERSION}.jar.sha256`.
2. Run it on your existing Classic robot jars or Robocode installation:

   ```shell
   java -jar robocode-api-bridge-{VERSION}.jar "C:\My LiteRumble robots"
   ```

3. In the Tank Royale GUI, add the bot root the command prints under **Config > Bot Root Directories**, and start a battle.

The [installation, first battle and troubleshooting guide](https://github.com/robocode-dev/robocode-api-bridge/blob/main/guide/README.md) explains every step, teams, upgrades and the known limitations.

## Maven Central

- `dev.robocode.tankroyale:robocode-api-bridge:{VERSION}`: the executable jar attached to this release.
- `dev.robocode.tankroyale:robocode-api-bridge-runtime:{VERSION}`: the runtime library that generated bots load.

## Report a problem

If a legacy robot does not import or behaves differently than in Classic Robocode, use the [bridge problem form](https://github.com/robocode-dev/robocode-api-bridge/issues/new?template=bridge_problem.yml).
