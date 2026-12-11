# Publishing the shared Java libraries

The libraries ([README](../README.md): `identity`, `web`,
`testkit`). A tag `<name>-vX.Y.Z` (name: `identity`, `web` or `testkit`) publishes one of them to a **static Maven repository on the
GitHub Pages of this repository**: the branch `gh-pages`, the folder `maven/`. Why this way: [the decision](decision.md). The tag is made by the Release button (below), never by hand.

```
https://javanix-portal.github.io/shared-java-libs/maven
```

Anyone can read it without credentials. The only credential involved is the workflow's own `GITHUB_TOKEN`.

## Where it is published, and the move of 2026-12-05

Until 2026-12-05 the libraries lived in the infrastructure repository and were published to
`https://davydov-vyacheslav.github.io/javanix-infrastructure/maven` (identity, web and testkit at 0.1.0 and 0.1.1; that site stays
as it is, so old builds keep resolving). The repository moved here with its history, and the tags `<name>-v0.1.0`
and `-v0.1.1` (identity, web, testkit) were recreated on the matching commits so that the numbering goes on; no workflow exists at those commits, so
pushing them publishes nothing. **The artifacts were renamed too**: `com.javanix.portal:javanix-common-<name>` became `com.javanix.portal:<name>` (first version under the new name: `web` 0.1.2, `testkit` 0.1.2, `identity` 0.1.3, because `identity` 0.1.2 was released just before the rename and exists as `javanix-common-identity`; the old names stop at 0.1.1, identity at 0.1.2). **Nothing is published at the new URL until the next release**, and the apps still point at the
old URL. To switch the apps: release the libraries here (below), check the new URL, then change the repository URL and the pins
in each app (`backend/build.gradle.kts`, `backend/gradle/libs.versions.toml`: the module `com.javanix.portal:identity` etc.).

## First release from this repository (once)

The branch `gh-pages` does not exist until the first publish, and GitHub Pages can only be switched on for a branch that
exists. So:

1. Make sure `main` is pushed with `.github/workflows/` and the CI run of `ci.yml` is green (Actions tab).
2. Release the libraries (independent, any order) with the Release button (see "Every later release"). Each release ends in
   an annotated tag; the workflow `publish` builds and tests that library, creates the orphan branch
   `gh-pages` if needed, publishes into `maven/`, writes `index.html` and pushes. Releasing a library whose code did not change
   still gives the apps a version at the new URL.
3. Settings, Pages: **Source: Deploy from a branch**, branch `gh-pages`, folder `/ (root)`. The first deployment takes a
   minute or two.
4. Check it:
   ```
   curl -fsS https://javanix-portal.github.io/shared-java-libs/maven/com/javanix/portal/identity/maven-metadata.xml
   curl -fsSI https://javanix-portal.github.io/shared-java-libs/maven/com/javanix/portal/identity/0.1.2/identity-0.1.2.pom
   ```
   and open the root URL (the index page lists every artifact and its versions).

**Repository visibility.** The apps' Docker and CI builds read the Maven repository without credentials, so the Pages site must be
public. A private repository can publish a public Pages site only on a paid plan (a personal Pro account; for an organization
GitHub Team or Enterprise Cloud), and the site is public even though the source is private. The workflow uses only the repository's
own `GITHUB_TOKEN`, so it works the same either way. Licence: the code is AGPL-3.0-or-later (`LICENSE`, the POM says so); an AGPL
library linked into an app makes the app AGPL too, and publishing the jars publicly while the source is private does not fit that
licence. Decide the two together (see the note in the README).

If the workflow fails: the Actions log says which step; the tag can be removed (`git push origin :refs/tags/<tag>` and
`git tag -d <tag>`) and made again after the fix, because nothing was published before the last step.

## Release 0.1.1 (the fixes found by the skills pilot; done 2026-12-04 from the infrastructure repository)

What changed and why: the CHANGELOG.md of each library. Which libraries to tag: **identity and testkit**.
`web` is unchanged (the stray file that was removed from its sources was never compiled, the jar is identical), so it
stays at 0.1.0.

(Done with the old script `scripts/release.sh lib-<name> patch`, which no longer releases libraries.)

Check the two new versions in `maven-metadata.xml` on the site, then bump the pins of the wired apps: `identity` and
`testkit` to 0.1.1 in their `libs.versions.toml` (the web library stays at 0.1.0). Two visible effects in an app after
the bump: its Testcontainers tests run on PostgreSQL 17 (the platform's major; an app that wants another image sets
`portal.testkit.postgres-image`), and a frozen ArchUnit store written by an app's own copy of the rules must be regenerated once
(see [README.md](../README.md), "The ArchUnit rules and frozen stores"; an empty store needs nothing).

## Every later release

**The Release button.** Write the notes of each change under `## [Unreleased]` of the library's `CHANGELOG.md`. To release: Actions >
`release` > Run workflow, choose the library and `patch`/`minor`/`major` (or an exact version). The workflow opens the pull request
`release/<library>-<version>` that turns Unreleased into the entry of the version and sets the version in the README example
(`.github/release.json` lists the files). Merge it: the workflow then makes the tag `<library>-vX.Y.Z` on the merged commit, and the tag
starts `publish.yml`. Nobody edits a version or pushes a tag by hand. Details and the setup (the organization's release GitHub App):
[internal-ci/docs/release.md](https://github.com/javanix-portal/internal-ci/blob/main/docs/release.md). **A published version is immutable**: the
workflow refuses a version that already exists in the repository. A mistake is fixed by the next patch version; a bad
version is removed by hand from the `gh-pages` branch (delete its folder and the line in `maven-metadata.xml`) and must
never be reused. Releases queue (one publisher at a time) and the push retries when another release pushed first.

## Use a library in an app

```kotlin
repositories {
    mavenCentral()
    maven { url = uri("https://javanix-portal.github.io/shared-java-libs/maven") }
}
dependencies {
    implementation("com.javanix.portal:identity:0.1.0")
}
```

Pin the exact version (in `gradle/libs.versions.toml`). The app's Docker and CI builds resolve from the URL, no token and no
build secret. What each library gives and the properties it reads: [README.md](../README.md).

**Co-development** without publishing: in the app's `settings.gradle.kts` (never committed)
```kotlin
includeBuild("../shared-java-libs")
```
Gradle substitutes `com.javanix.portal:*` by the projects of that build whatever version the app asks for (tried:
an app resolved all three from the included build with an empty Maven repository).

## How the artifacts are verified

- Gradle checks the SHA-1 and SHA-256 files next to every artifact (the workflow's `publish` writes MD5, SHA-1, SHA-256 and
  SHA-512). To pin them in an app, use Gradle's dependency verification
  (`./gradlew --write-verification-metadata sha256 build`, commit `gradle/verification-metadata.xml`).
- The POM carries no dependencies (every Spring dependency is `compileOnly`); the Gradle module metadata (`.module`) is published
  next to it. The jars have no signature: the repository is trusted as the repository of the owner (HTTPS on `github.io`, written
  only by the workflow with the repository's own token).
- Compatibility baseline: Spring Boot 4.2.0 and Java 25. All three apps are on it (`service-rwx` was raised from Spring Boot 4.1.2 and Modulith 2.1.2 in the change `boot-4-2` before it was wired: the libraries compile against 4.2.0 classes, an app on 4.1.x would have to be tested, not assumed).

## What the workflow does, step by step

`publish.yml` (tags `identity-v*`, `web-v*`, `testkit-v*`): parse the tag (`scripts/resolve-tag.sh`), require the tagged commit
on `main`, JDK 25 and Gradle, `./gradlew :<library>:build -Pversion=<version>` (tests included), get `gh-pages`, refuse an existing
version, `./gradlew :<library>:publish -PpagesDir=pages/maven -Pversion=<version>`, `scripts/pages-index.sh pages`, commit,
push (three tries). Pull requests that run `ci.yml` (build, tests and a dry-run publish with the index).
Actions are pinned by SHA (the same ones as in the app repositories).
