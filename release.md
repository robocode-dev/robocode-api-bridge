# Release

## Release skill

The recommended way to release is the `/release` skill, in Claude Code and other agents that read `.agents/skills`. It runs the pre-flight checks, publishes both artifacts to Maven Central, waits until they are available, and creates the draft GitHub release with the published jar. If any step fails, it stops with an error.

```
/release
```

Publishing cannot be undone: Maven Central never deletes a release. The skill publishes only when the maintainer has authorized that release.

For manual publishing or troubleshooting, see the sections below.

---

## Credentials setup

All Gradle properties go in your **user-level** `gradle.properties`, never in the repository:

- Windows: `%USERPROFILE%\.gradle\gradle.properties`
- macOS/Linux: `~/.gradle/gradle.properties`

| Property | Description | Where to get it |
|----------|-------------|-----------------|
| `ossrhUsername` | Central Portal user token name | [central.sonatype.com](https://central.sonatype.com/) |
| `ossrhPassword` | Central Portal user token password | Same account |
| `signingKey` | GPG private key (armored, newlines replaced with `\n`) | `gpg --armor --export-secret-keys KEY_ID` |
| `signingPassword` | GPG key passphrase | Chosen during key generation |

These are the same properties Tank Royale's release uses, so one maintainer setup serves both projects. Publish your public key to a key server so Maven Central can verify signatures:

```shell
gpg --keyserver keyserver.ubuntu.com --send-keys KEY_ID
```

The GitHub steps use the GitHub CLI: authenticate with `gh auth login`. The `create-release.yml` workflow uses the repository's own `GITHUB_TOKEN`.

---

## Manual publishing

### 1. Verify and publish to Maven Central

```shell
./gradlew :runtime:test :cli:test build-release smokeTestRelease
./gradlew publishToSonatype closeAndReleaseSonatypeStagingRepository
```

Record the SHA-256 of `cli/build/libs/robocode-api-bridge-<version>.jar` after publishing. A build that uses a locally overridden Tank Royale Bot API (`-PtankRoyaleBotApiVersion`) is refused.

### 2. Verify publication

```shell
gh workflow run verify-publish.yml --ref main -R robocode-dev/robocode-api-bridge -f version=<version>
```

The workflow waits until both `robocode-api-bridge` and `robocode-api-bridge-runtime` are on Maven Central, which can take up to two hours.

### 3. Create the GitHub release

```shell
gh workflow run create-release.yml --ref main -R robocode-dev/robocode-api-bridge -f version=<version> -f sha256=<sha256>
```

The workflow checks that `VERSION` and the dated top entry of `CHANGELOG.md` match the version. It then downloads the jar from Maven Central and refuses it unless its SHA-256 equals the recorded one. Finally it creates the draft release `v<version>`, targeting the source revision recorded in the jar, with notes from the changelog, and attaches `robocode-api-bridge-<version>.jar` and its `.sha256`. Because the asset is the Maven Central jar itself, both distributions are the same bytes. Run `./gradlew releaseNotes` to preview the notes.

The release stays a draft until you review it on GitHub and click **Publish release**.

---

## Troubleshooting

- `releaseNotes` or the workflow says the changelog must start with a dated entry: replace `Unreleased` with `## [<version>] - YYYY-MM-DD - Short release title`.
- `create-release.yml` reports a different SHA-256: the jar on Maven Central is not the one recorded. Do not attach another build; find out which jar was published first.
- A failed `create-release.yml` run can be dispatched again. It reuses the draft release for the tag if one was created, and it refuses to change a release that is already published. The Maven Central release is unaffected.
