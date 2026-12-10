# Changelog of identity (`com.javanix.portal:identity`)

Versions are the git tags `identity-vX.Y.Z` (release product `lib-identity`); newest first. A published version is never changed.

## [Unreleased]

## Unreleased (next: 0.2.1)

- **CSP `img-src` admits the sibling apps' hosts.** Each app now serves its own icon at `/icon.svg` and `apps.json` points there, so the app switcher shows icons from other hosts. Besides the origin of `portal.apps-url`, `img-src` gets `scheme://*.<parent domain>[:port]` of that host: `https://apps.example.com` adds `https://*.example.com`, `http://apps.localhost:9000` adds `http://*.localhost:9000`. Nothing is added for an IP address, for a host whose parent is a single label other than `localhost` (`apps.com`), or without `portal.apps-url`. An app that does not use the switcher is unaffected. Apps need no change; anything wider can still be set with `portal.security.csp.img-src`.

## 0.2.0 (2026-12-08)

- **Back-channel logout (OIDC Back-Channel Logout 1.0), receiving side.** `POST /api/v1/auth/oidc/backchannel-logout` (`PortalPaths.OIDC_BACKCHANNEL_LOGOUT`, in front of the CSRF check, form parameter `logout_token`) ends every session of the IdP subject: the IdP calls it when the user signs out of any app, so no other app stays signed in as the old user. The token must be signed by the IdP's keys, from the configured issuer, name this client in `aud`, carry the `http://schemas.openid.net/event/backchannel-logout` event, `sub` and `jti`, no `nonce`, and `typ` `logout+jwt`. Answers 200 (also when the subject has no session) or 400 `{"error":"invalid_request"}`.
- The sign-in now stores the IdP subject as the session's principal-name index (`FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME`), which is how the endpoint finds the sessions. **Sessions created before this version carry no such index and are not ended by a back-channel logout** (they end with their 30 days or at the next sign-in).
- Needs a session store that implements `FindByIndexNameSessionRepository` (Spring Session JDBC does); without one the endpoint is off and a warning is logged at startup.
- App chart: the IdP posts from its own namespace, so the app's NetworkPolicy must admit it (`networkPolicy.appClientsNamespaceLabels`, the IdP namespace `idp`).

## 0.1.3 (2026-12-05)

- **Renamed:** the Maven artifact is `com.javanix.portal:identity` (it was `com.javanix.portal:javanix-common-identity` up to 0.1.2); the folder and the Gradle project are `identity`. Apps change the module in `libs.versions.toml`. Release tags are `identity-vX.Y.Z` (were `javanix-common-identity-vX.Y.Z`). Packages and classes are unchanged. No change to the code or the public API.
- 0.1.3 is the first version under the new name; use it instead of `javanix-common-identity` 0.1.2.

## 0.1.2 (2026-12-05, published as `javanix-common-identity`)

- Repository move: the library now lives in `shared-java-libs` and is published to `https://javanix-portal.github.io/shared-java-libs/maven`. No change to the code or the public API. The POM points at the new repository. Released before the rename, so the artifact is still `javanix-common-identity`; superseded by 0.1.3.

## 0.1.1 (2026-12-04, from the infrastructure repository, as `javanix-common-identity`)

- A failure analyzer explains a missing or invalid `portal.auth.idp.*` (the properties, the chart values, the environment
  variables, and `@PortalIntegrationTest`/`PortalTestInfra` for tests) instead of the generic binding error.

## 0.1.0 (2026-12-04, from the infrastructure repository, as `javanix-common-identity`)

The first release: OIDC client login and session security of an app (`IdpProperties`, `PortalProperties`, the security filter chains, the sign-in and sign-out handlers, `UserPrincipal`, `ManagementPortGuard`, the security problems).
