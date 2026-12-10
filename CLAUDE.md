# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository

`shared-java-libs`: the shared Java libraries of the portal apps (`service-skills`, `service-pinmap`, `service-rwx`): `identity`, `-web` and `-testkit`, one Gradle build, one module per purpose, group `com.javanix.portal`. Moved out of the `infrastructure` repository (`shared/`, history kept) on 2026-12-05; the repository root is the old `shared/` folder.

- Versioning: every library has its own version, which is its git tag `<name>-vX.Y.Z` (name: identity, web, testkit; the Maven artifact is `com.javanix.portal:<name>`, renamed from `javanix-common-<name>` on 2026-12-05; the folders and Gradle projects are named the same) and nothing else (`gradle.properties` holds a placeholder, CI passes `-Pversion`). The tags `<name>-v0.1.0` and `-v0.1.1` of the three libraries were recreated here on the matching commits (they were released from the infrastructure repository). Release with the Release button (Actions > `release`; `.github/release.json`, guide `../internal-ci/docs/release.md`): notes go under `## [Unreleased]` of the library's CHANGELOG.md, the button opens a pull request, merging it makes the tag. Never edit a version or push a tag by hand.
- Publishing: the tag triggers `.github/workflows/publish.yml`: build and test, then a static Maven repository on this repository's GitHub Pages (`https://javanix-portal.github.io/shared-java-libs/maven`, branch `gh-pages`, a version is immutable). `ci.yml` builds, tests and dry-run publishes on every push and pull request.
- The libraries are independent of each other; every Spring dependency is `compileOnly` (the published POM has no dependencies). Baseline: Spring Boot 4.2.0, Java 25.
- Nothing is published at the new URL yet; the apps still read the old one (`davydov-vyacheslav.github.io/javanix-infrastructure/maven`). See `docs/publishing.md`, "Where it is published".
- `README.md`: the libraries, the extension points, release notes. `docs/`: `decision.md`, `publishing.md`, `wiring-an-app.md`.

## Commands

```bash
./gradlew build                                   # compile and test every library (testkit/identity tests may start Docker)
./gradlew :web:test                # one library
./gradlew publish -PpagesDir=/tmp/site/maven -Pversion=0.0.0-local   # dry-run publish into a directory
scripts/pages-index.sh /tmp/site                  # the index page of that layout
```
