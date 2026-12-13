# Third-party components

The Robocode API bridge is distributed under the Apache License 2.0 in `META-INF/LICENSE`. The reproduced Classic Robocode API in the runtime (`robocode.*`) and the robot sandbox classes copied or adapted from Classic's engine (in `dev.robocode.tankroyale.bridge.sandbox`, each saying so in its header) are derived from Classic Robocode, copyright Mathew A. Nelson and Robocode contributors, and keep its Eclipse Public License 1.0 terms in `META-INF/LICENSE-EPL-1.0.txt`. The corresponding source is published as the `-sources.jar` of each artifact on Maven Central and in the bridge repository at https://github.com/robocode-dev/robocode-api-bridge. The bridge's `--version` output records the exact source revision.

The command includes Apache BCEL and its Commons Lang and Commons IO dependencies. Their original `META-INF/LICENSE` and `META-INF/NOTICE` files are kept under `META-INF/licenses/<library jar>/`.

The command carries the bridge runtime and the Tank Royale Bot API, unmodified, as jar resources that it installs into generated bot roots. Tank Royale Bot API 1.5.0 is Apache-2.0, copyright Flemming N. Larsen and Tank Royale contributors. It incorporates the following Apache-2.0 components. The inventory comes from the [published 1.5.0 build](https://github.com/robocode-dev/tank-royale/blob/v1.5.0/bot-api/java/build.gradle.kts) and its [version catalog](https://github.com/robocode-dev/tank-royale/blob/v1.5.0/gradle/libs.versions.toml), and must be refreshed when that artifact changes.

| Component | Version | Source |
|---|---|---|
| Gson | 2.14.0 | https://github.com/google/gson |
| Gson extras | 3.3.0 | https://github.com/DanySK/gson-extras |
| Error Prone annotations | 2.48.0 | https://github.com/google/error-prone |
| nv-i18n | 1.34.1 | https://github.com/foundationsedge/nv-i18n |

Gson and Gson extras include work copyright Google Inc. Error Prone annotations are copyright The Error Prone Authors. nv-i18n includes work copyright Takahiko Kawasaki and Foundations Edge contributors. Full upstream license texts accompany this file under `META-INF/licenses`.
