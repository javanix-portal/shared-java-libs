# Changelog of web (`com.javanix.portal:web`)

Versions are the git tags `web-vX.Y.Z` (release product `lib-web`); newest first. A published version is never changed.

## [Unreleased]

## [0.1.7] (2026-12-11)

- No changes were recorded for this release.

## [0.1.6] (2026-12-11)

- No changes were recorded for this release.

## [0.1.5] (2026-12-11)

- No changes were recorded for this release.

## [0.1.4] (2026-12-11)

- No change to the code or the public API. Released to prove the Release button: the pull request that turns this section into the entry and updates the README example, and the tag made from the merged state.

## 0.1.3 (2026-12-10)

- No change to the code or the public API. Released to prove the release chain after the CI moved to `internal-ci`: the guard, the GitHub Release and the pull request that updates the version in the README example (`readme-version`).

## 0.1.2 (2026-12-05)

- Repository move (2026-12-05): the library now lives in `shared-java-libs` and is published to `https://javanix-portal.github.io/shared-java-libs/maven`. No change to the code or the public API. The POM points at the new repository.
- **Renamed:** the Maven artifact is `com.javanix.portal:web` now (it was `com.javanix.portal:javanix-common-web` up to 0.1.1); the folder and the Gradle project are `web`. Apps change the module in `libs.versions.toml`. Release tags are `web-vX.Y.Z` (were `javanix-common-web-vX.Y.Z`). Packages and classes are unchanged.

## 0.1.1 (2026-12-04, from the infrastructure repository, as `javanix-common-web`)

- No code change; tagged together with identity and testkit. (A stray duplicate of `PortalDefaultsEnvironmentPostProcessor.java` outside `src/main/java`, never compiled, was removed from the sources.)

## 0.1.0 (2026-12-04, from the infrastructure repository, as `javanix-common-web`)

The first release: `Problems` and the exceptions every API maps to a stable `code`, the problem advice, `RequestSizeLimitFilter` (413), the SPA static resources, the `Clock`, the platform defaults (probes and Prometheus, graceful shutdown, forwarded headers, a 30-day session).
