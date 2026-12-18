# Publishing Java libraries

Release through the [Release button](https://github.com/javanix-portal/internal-ci/blob/main/docs/release.md).
Component names, changelog files and versioned README examples are declared in .github/release.json.
Each library has its own tag: identity-vX.Y.Z, web-vX.Y.Z or testkit-vX.Y.Z.
Do not edit placeholder module versions or create release tags by hand.

publish.yml builds/tests the selected library, rejects an existing version, publishes to gh-pages/maven,
updates the index and pushes the Pages branch. Publications are serialized and immutable; fix a bad artifact with a new release.
The last job offers dependency-update PRs to registered external consumers.

Public Maven repository: https://javanix-portal.github.io/shared-java-libs/maven
No credentials are required to read it. GitHub Pages serves the root of gh-pages; configure that branch once after first publication.
Artifact layout is com/javanix/portal/<library>/<version> with jar, sources, POM, Gradle module metadata and checksums.
Workflow failures are diagnosed in Actions; do not overwrite or reuse a published version.

## Local publication and co-development

```bash
./gradlew publish -Pversion=0.0.0-local -PpagesDir=/tmp/portal-maven
```

For unpublished co-development, an app can temporarily include the sibling build with includeBuild("../shared-java-libs").
Do not commit that local reference: CI/Docker use the independently published artifacts.
Gradle substitutes project modules in the composite build, so this path does not verify the app's pinned artifact versions.

[Integration](wiring-an-app.md) and [repository README](../README.md) contain the usage API and versioned examples.
