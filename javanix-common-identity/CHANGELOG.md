# Changelog of javanix-common-identity

Versions are the git tags `identity-vX.Y.Z` (release product `lib-identity`); newest first. A published version is never changed.

## 0.1.2 (2026-12-05)

- Repository move (2026-12-05): the library now lives in `shared-java-libs` and is published to `https://javanix-portal.github.io/shared-java-libs/maven`. No change to the code or the public API. The POM points at the new repository.
- Release tags are `identity-vX.Y.Z` now (were `javanix-common-identity-vX.Y.Z`); the Maven coordinates are unchanged.

## 0.1.1 (2026-12-04, from the infrastructure repository)

- A failure analyzer explains a missing or invalid `portal.auth.idp.*` (the properties, the chart values, the environment
  variables, and `@PortalIntegrationTest`/`PortalTestInfra` for tests) instead of the generic binding error.

## 0.1.0 (2026-12-04, from the infrastructure repository)

The first release: OIDC client login and session security of an app (`IdpProperties`, `PortalProperties`, the security filter chains, the sign-in and sign-out handlers, `UserPrincipal`, `ManagementPortGuard`, the security problems).
