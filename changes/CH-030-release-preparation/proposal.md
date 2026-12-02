---
id: CH-030
type: change
status: open
links: [P-002, M-152, M-153, ADR-003, PDR-007, CAP-009]
title: Prepare the 1.0.0 release with Tank Royale's release procedure and a bridge problem form
---

# Prepare the 1.0.0 release

This change carries out the release-preparation milestone (M-152) of the distribution plan. After it, the maintainer can release 1.0.0 with one documented procedure, users can report bridge problems through a structured form, and the 1.0.0 jar has been walked through in the Tank Royale GUI. Nothing is published. Publication is the next milestone and needs the maintainer's explicit authorization.

## What changes

- **Changelog.** `CHANGELOG.md` gets a dated 1.0.0 entry in Tank Royale's format (`## [1.0.0] - YYYY-MM-DD - Title`). The entry states what 1.0.0 promises and its known limitations. If publication happens on a later day, the date is updated as release bookkeeping.
- **Release procedure, following Tank Royale's.** The procedure has these parts:
  - `release.md` documents credentials and steps;
  - a `release` skill walks through pre-flight checks, publishing to Maven Central and creating the GitHub release;
  - `buildSrc` gets the release helpers;
  - two GitHub workflows create the release and verify that the artifacts are available on Maven Central.

  Unlike Tank Royale, the bridge does not rebuild its jar on CI for the GitHub release. The create-release workflow downloads `robocode-api-bridge-<version>.jar` from Maven Central and attaches exactly those bytes, with a SHA-256 file, to a draft GitHub release. That makes the GitHub asset and the Maven Central artifact byte-identical to the build the maintainer verified and published.
- **Bridge problem form.** The repository gets a GitHub issue form for bridge problems. It asks for the facts the guide already lists, and the guide links to it.
- **GUI walkthrough.** The installation walkthrough is repeated with the 1.0.0 jar from a path containing spaces, with solo and grouped-team battles in the Tank Royale 1.4.0 GUI and runner. It is recorded with observer, conditions and limitations.

## Challenge

The assumption most likely to fail is that a release procedure copied from Tank Royale fits a repository that publishes two Java artifacts and attaches one of them to a GitHub release. The credible alternative is a manual release checklist with no automation. The cheapest useful test is to run everything short of publishing. That means building and smoke-testing the release, generating the release notes from the changelog, and validating the workflows' syntax and their changelog check. Publishing and the workflows' live runs belong to the publication milestone.

The procedure could meet every check and still fail the maintainer if the published jar differed from the one verified, or if the GitHub asset differed from Maven Central's. Taking the GitHub asset from Maven Central, and checking its SHA-256 against the value the maintainer recorded when publishing, closes that gap.

The repository has no vision artifact. This change proceeds under the goal of making legacy robots easy to obtain, wrap and run on Tank Royale (G-003).
