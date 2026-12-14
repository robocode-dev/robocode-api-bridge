# Robocode API bridge runtime

The runtime reproduces the Classic Robocode API used by compiled Java robots and translates calls, state and events to Tank Royale. The `robocode-api-bridge-runtime` jar and a compatible Tank Royale Bot API run inside each generated bot's JVM. Its Maven Central coordinates are `dev.robocode.tankroyale:robocode-api-bridge-runtime`.

Use the [installation, first battle and troubleshooting guide](../guide/README.md) to run existing robots. The bridge's command installs this runtime into every bot root it generates. A JDK is required because generated bots start `Wrapper.java` as source; Classic Robocode itself is not required.

The reproduced `robocode.*` sources and the robot sandbox classes in `dev.robocode.tankroyale.bridge.sandbox` that are copied or adapted from Classic's engine, each saying so in its header, are derived from Classic Robocode and keep its Eclipse Public License 1.0 ([`LICENSE-EPL-1.0.txt`](LICENSE-EPL-1.0.txt)); the rest of the bridge is Apache-2.0. Both licenses are in every published jar.

## Development

The reproduced `robocode.*` surface is frozen: changing a signature breaks already compiled robots. Implementation lives in `dev.robocode.tankroyale.bridge`, with `BotPeer` routing robot operations through the Tank Royale Bot API. Read the [frozen-surface contract](../docs/architecture/ARCH-002-frozen-robocode-api-surface.md) before editing the reproduced API.

```powershell
.\gradlew.bat :runtime:test
.\gradlew.bat :runtime:jar
```

The runtime jar appears under `runtime/build/libs`. `ClassicApiCoverageTest` compares the runtime's robot-facing members with Classic's published `robocode.api` at the version in `gradle/libs.versions.toml`. Compatibility investigation may explicitly select a matched local Bot API/runner build with `-PtankRoyaleBotApiVersion`; publishing such a build is refused.
