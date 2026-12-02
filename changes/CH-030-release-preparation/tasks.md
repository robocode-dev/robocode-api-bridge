---
id: CH-030-tasks
type: change-tasks
status: open
links: [CH-030, M-152]
title: Prepare the 1.0.0 release
---

# Tasks

- [x] Add the release helpers to `buildSrc`: release notes from the changelog's top entry, a dated-entry check, and a GitHub draft-release creation that uploads given jar bytes and their SHA-256. Unit-test the changelog handling.
- [x] Add the root `create-release` task, the `create-release.yml` workflow (download from Maven Central, verify the SHA-256, create the draft release) and the `verify-publish.yml` workflow for both Maven Central artifacts.
- [x] Write `release.md` and the `release` skill, mirrored for Claude Code, following Tank Royale's procedure.
- [x] Add the bridge problem issue form and its configuration, and link it from the guide.
- [x] Turn the changelog's unreleased section into a dated 1.0.0 entry with known limitations.
- [ ] Repeat the Windows walkthrough with the 1.0.0 jar in the Tank Royale GUI and runner, and record it.
