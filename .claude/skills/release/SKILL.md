---
description: Release the Robocode API bridge to Maven Central and create its GitHub release with the published jar. Use when the user runs /release to publish a new version.
argument-hint: ""
allowed-tools: Read, Bash
version: 1.0.0
authors: Flemming N. Larsen (https://github.com/flemming-n-larsen)
---

# Release

You are executing the Robocode API bridge release workflow. It follows Tank Royale's release skill, for the bridge's two Maven Central artifacts and one GitHub release asset. Follow these phases exactly, in order. **If ANY step fails (non-zero exit code), STOP immediately with an ERROR. Never continue to the next step, and never downgrade errors to warnings.**

Publishing cannot be undone: Maven Central never deletes a release. Run Phase 3 and later only when the maintainer has explicitly authorized publishing this version in the current conversation. Announce each step clearly before executing it.

## Phase 0: Prepare the version (only when `VERSION` is already released)

Read `VERSION` and the latest tag (`git describe --tags --abbrev=0`). If `v<VERSION>` is already that tag, ask the maintainer for the new number. Recommend a minor bump for new features and a patch bump for fixes only; a breaking change to the `robocode.*` API, the command's arguments, exit codes or bot-root layout, or the Maven coordinates needs a new major version. Then, as one change pushed only when the maintainer says push:

1. Write the new number to `VERSION` (one line).
2. Make the top entry of `CHANGELOG.md` `## [X.Y.Z] - YYYY-MM-DD - Short release title` (today's date, not `Unreleased`).
3. Replace the old number in the `e.g.` examples of `.github/ISSUE_TEMPLATE/bridge_problem.yml` if any name it.
4. Run the checks of Phase 1, regenerate the evidence export (`python .clue/evidence/aggregate.py .clue/evidence/producers.json` after the tests of the producers' modules) and run `clue validate`.

## Phase 1: Pre-flight checks

### 1.1: Verify branch

Run `git branch --show-current`. If it is not `main`, print `"❌ ERROR: Release must be run from the 'main' branch. Current branch: <branch>"` and **STOP**.

### 1.2: Verify clean working tree and no unpushed commits

Run `git status --porcelain`. If there is any output, print `"❌ ERROR: Working tree is not clean."` with the output and **STOP**. Then run `git fetch origin main --quiet`, `git rev-list HEAD..origin/main --count` and `git rev-list origin/main..HEAD --count`. If either count is above 0, print that local `main` is behind or has unpushed commits and **STOP**.

### 1.3: Remove build outputs of earlier versions

Delete every `runtime/build/libs/*` and `cli/build/libs/*` file whose name does not contain the new version, and the `build/maven-repo` directory. They are generated and ignored by git.

### 1.4: Verify that the workflows of HEAD are green

Run `gh run list -R robocode-dev/robocode-api-bridge --branch main --limit 8 --json workflowName,status,conclusion,headSha`. Every workflow of the HEAD commit (clue, unit tests, package) must have completed with success. A red clue run is most often a stale evidence export after a test changed. Do not publish while any workflow of HEAD is red or still running.

### 1.5: Read the version and verify the dated changelog entry

Read `VERSION` and print `📋 Release version: X.Y.Z`. Run `./gradlew releaseNotes`. It fails unless `CHANGELOG.md` starts with `## [X.Y.Z] - YYYY-MM-DD - Short release title` for this version with a valid date and notes. If it fails, print `"❌ ERROR: CHANGELOG.md must start with a dated release entry for X.Y.Z."` and **STOP**. If the date is not today, update it to the publication date and commit that change through Phase 0's route first.

### 1.6: Detect platform

Use `.\gradlew.bat` on Windows and `./gradlew` on Unix/macOS. Print the platform.

### 1.7: Plan the release as a clean machine does

Run `./gradlew build-release --dry-run`. Gradle plans the whole build before it runs a task, so this catches a build script that needs a build output while planning. If it fails, print `"❌ ERROR: The release cannot be planned on a clean machine."` and **STOP**.

### 1.8: Test, build and smoke-test the release jars

Run `./gradlew :runtime:test :cli:test build-release smokeTestRelease`. The smoke test runs `java -jar robocode-api-bridge-X.Y.Z.jar --version`. Then check that `--version` reports the HEAD revision without "(with uncommitted changes)". Compute the SHA-256 of `cli/build/libs/robocode-api-bridge-X.Y.Z.jar` and print it as `📋 Verified jar SHA-256: <sha256>`. If anything fails, print `"❌ ERROR: The release jars are not verified."` and **STOP**.

## Phase 2: Validate credentials

Check the user Gradle properties (`%USERPROFILE%\.gradle\gradle.properties` on Windows, `~/.gradle/gradle.properties` elsewhere) without reading their values into the conversation: run a command that prints only whether each property has a non-empty value, for example `grep -cE '^ossrhPassword=.+' <file>` or PowerShell `(Select-String -Path <file> -Pattern '^ossrhPassword=.+' -Quiet)`. Check all of these and report them together:

- `ossrhUsername` and `ossrhPassword`: present and not empty.
- `signingKey` and `signingPassword`: present and not empty. Publication to Maven Central requires signed artifacts.
- `gh auth status`: succeeds.

Print a credential summary with ✅ or ❌ per line. If any is missing, print `"❌ ERROR: Missing credentials. See release.md for details."` and **STOP**.

## Phase 3: Publish to Maven Central

Confirm once more that the maintainer authorized publishing version X.Y.Z. Then print `"📦 Step 1/3: Publishing the runtime and the command to Maven Central..."` and run:

```
./gradlew publishToSonatype closeAndReleaseSonatypeStagingRepository
```

If it fails, print `"❌ ERROR: Step 1/3 failed: Maven Central publish failed"` and **STOP**. Judge it by the command's own exit code, not by a pipe's.

Then compute the SHA-256 of `cli/build/libs/robocode-api-bridge-X.Y.Z.jar` and print it as `📋 Published jar SHA-256: <sha256>`. This is the jar the build just signed and uploaded. If it differs from the verified SHA-256 of 1.8, print `"❌ ERROR: The published jar is not the verified jar."` and **STOP** before creating any GitHub release. Later steps check every copy against this value.

## Phase 4: Verify Maven Central availability

Print `"🔍 Step 2/3: Waiting for both artifacts on Maven Central..."` and run:

```
gh workflow run verify-publish.yml --ref main -R robocode-dev/robocode-api-bridge -f version=X.Y.Z
```

Find the run this dispatch started: note the time before dispatching, then list `gh run list --workflow=verify-publish.yml -R robocode-dev/robocode-api-bridge --event workflow_dispatch --limit 5 --json databaseId,createdAt`, and take the newest run created after that time, retrying for up to a minute until it appears. Wait for it with `gh run watch <id> -R robocode-dev/robocode-api-bridge --exit-status`. Maven Central can take up to two hours. If it fails, print `"❌ ERROR: Step 2/3 failed: the artifacts did not appear on Maven Central"` and **STOP**; nothing needs to be undone, and the step can be repeated later.

## Phase 5: Create the GitHub release

Print `"🚀 Step 3/3: Creating the draft GitHub release with the published jar..."` and run:

```
gh workflow run create-release.yml --ref main -R robocode-dev/robocode-api-bridge -f version=X.Y.Z -f sha256=<sha256 from Phase 3>
```

Find the run the same way as in Phase 4, for `create-release.yml`, and follow it until it completes (`gh run watch <id> -R robocode-dev/robocode-api-bridge --exit-status`). The workflow downloads `robocode-api-bridge-X.Y.Z.jar` from Maven Central, refuses it unless its SHA-256 equals the published one, and attaches it with a `.sha256` file to the draft release `vX.Y.Z`, whose notes come from the changelog entry. The draft targets the source revision recorded in the jar, so the tag points at the commit that was published. If the run fails, read `gh run view <id> --log-failed`, fix the cause, and dispatch it again: it reuses an existing draft for the tag and refuses to change a release that is already published. The Maven Central release stays as it is.

## Phase 6: Release summary

Print:

```
========================================
🎉 Release X.Y.Z
========================================
Maven Central:
  ✅ dev.robocode.tankroyale:robocode-api-bridge:X.Y.Z
  ✅ dev.robocode.tankroyale:robocode-api-bridge-runtime:X.Y.Z
GitHub:
  ✅ Draft release vX.Y.Z with robocode-api-bridge-X.Y.Z.jar (SHA-256 <sha256>)

Next steps:
  1. Review the draft release on GitHub and publish it.
  2. Check that the guide's download links resolve.
  3. Record the publication evidence for the release milestone in the corpus.
========================================
```

## Error handling rules

1. Check the exit code of every command.
2. A non-zero exit code is an ERROR: print it with the step number and STOP.
3. Never continue after a failure, and never downgrade an error to a warning.
4. A partial release is expected when a later step fails: do not try to roll back a Maven Central release.
