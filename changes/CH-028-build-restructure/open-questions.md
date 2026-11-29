---
id: CH-028-open-questions
type: open-questions
status: resolved
links: [CH-028]
title: Direction for the build restructure
---

# Direction supplied by the maintainer

The maintainer gave this direction in conversation on 2026-11-29:

- Restructure the repository so that the runtime and the wrapper are built properly.
- Follow Tank Royale's build and publishing conventions.
- Use the module directories `runtime/` and `cli/`.
- Move the harness off the old wrapper entry point onto something better.
- Run tests on Java 17 with JUnit 6, while the bridge itself keeps Java 11 as its minimum.
- Fix the two Classic API gaps found while planning, and add a mechanical check against Classic's published API reference, as part of this milestone.

No blocking question is open.
