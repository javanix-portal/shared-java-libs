# Changelog of testkit (`com.javanix.portal:testkit`)

Versions are the git tags `testkit-vX.Y.Z` (release product `lib-testkit`); newest first. A published version is never changed.

## [Unreleased]

## 0.1.2 (2026-12-05)

- Repository move (2026-12-05): the library now lives in `shared-java-libs` and is published to `https://javanix-portal.github.io/shared-java-libs/maven`. No change to the code or the public API. The POM points at the new repository.
- **Renamed:** the Maven artifact is `com.javanix.portal:testkit` now (it was `com.javanix.portal:javanix-common-testkit` up to 0.1.1); the folder and the Gradle project are `testkit`. Apps change the module in `libs.versions.toml`. Release tags are `testkit-vX.Y.Z` (were `javanix-common-testkit-vX.Y.Z`). Packages and classes are unchanged.

## 0.1.1 (2026-12-04, from the infrastructure repository, as `javanix-common-testkit`)

- `TestPostgres` uses PostgreSQL 17, the platform's major (it was 18), and can be overridden (`portal.testkit.postgres-image`).
- `Api.as(user)` explains a user without a session.
- The `PortalArchitectureRules` descriptions are fixed text (stable frozen-store keys): a frozen ArchUnit store written by an
  app's own copy of the rules has to be regenerated once.

## 0.1.0 (2026-12-04, from the infrastructure repository, as `javanix-common-testkit`)

The first release: `OidcStub`, `TestPostgres`, `PortalTestInfra` and `@PortalIntegrationTest`, the `Api` MockMvc DSL, `Parallel`, `PortalArchitectureRules`.
