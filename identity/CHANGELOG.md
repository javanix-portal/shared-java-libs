# Changelog of identity (`com.javanix.portal:identity`)

Versions are the git tags `identity-vX.Y.Z` (release product `lib-identity`); newest first. A published version is never changed.

## 0.1.2 (2026-12-05)

- Repository move (2026-12-05): the library now lives in `shared-java-libs` and is published to `https://javanix-portal.github.io/shared-java-libs/maven`. No change to the code or the public API. The POM points at the new repository.
- **Renamed:** the Maven artifact is `com.javanix.portal:identity` now (it was `com.javanix.portal:javanix-common-identity` up to 0.1.1); the folder and the Gradle project are `identity`. Apps change the module in `libs.versions.toml`. Release tags are `identity-vX.Y.Z` (were `javanix-common-identity-vX.Y.Z`). Packages and classes are unchanged.

## 0.1.1 (2026-12-04, from the infrastructure repository, as `javanix-common-identity`)

- A failure analyzer explains a missing or invalid `portal.auth.idp.*` (the properties, the chart values, the environment
  variables, and `@PortalIntegrationTest`/`PortalTestInfra` for tests) instead of the generic binding error.

## 0.1.0 (2026-12-04, from the infrastructure repository, as `javanix-common-identity`)

The first release: OIDC client login and session security of an app (`IdpProperties`, `PortalProperties`, the security filter chains, the sign-in and sign-out handlers, `UserPrincipal`, `ManagementPortGuard`, the security problems).
