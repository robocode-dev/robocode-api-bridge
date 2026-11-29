---
id: CH-027-open-questions
type: open-questions
status: resolved
links: [CH-027]
title: Release direction supplied by the maintainer
---

# Direction supplied by the maintainer

The maintainer directed the following in conversation on 2026-11-29:

- Replace the ZIP with a properly named jar, publish to Maven Central, and follow Tank Royale's build and publishing conventions.
- Restructure the build so that the runtime and the command line are built and published properly.
- Use `dev.robocode.tankroyale` with artifacts `robocode-api-bridge` and `robocode-api-bridge-runtime`, and module directories `runtime/` and `cli/`.
- Move the compatibility harness off the old wrapper entry point onto the released command.
- Include Maven Central publication itself, done properly rather than quickly.
- Make the first public version 1.0.0, even though some robots still have problems.
- Run tests on Java 17 with JUnit 6, while the bridge itself keeps Java 11 as its minimum.

No blocking question is open.
