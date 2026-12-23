# Changelog of identity (`com.javanix.portal:identity`)

Versions are the git tags `identity-vX.Y.Z` (release product `lib-identity`); newest first. A published version is never changed.

## [Unreleased]

## [0.3.0] (2026-12-23)

- **Common account lifecycle.** Each app's JPA repository implements `PortalAccountStore` for its local users row. The library supplies `PortalAccountManager`, `CurrentUser`, `CurrentUserProvider` and `UserCreatedEvent`; apps retain their schema and sign-up listeners. Profile and credential data remain IdP-owned. `UserPrincipal` now carries the display name and avatar of the login; `CurrentUser.displayName` falls back to `user` for sessions created by an earlier version. New `AccountEndpoints` bean: the shared parts of `DELETE /me` (delete the data and every session, end the current one) and `GET /me/export` (the dated attachment envelope); the app keeps its generated API and the export content. New `portal.security.account-cache-ttl` (default `0s`, one store lookup per request): trust an active account for that long across requests; a disabled or deleted account is rejected after at most the TTL. A login whose `sub` is not a UUID now fails as `invalid_id_token` instead of a 500.

## [0.2.3] (2026-12-12)

- **New `POST /account/delete`: the signed-in user deletes the IdP account, server to server.** Same origin, an authenticated API path: the app's CSRF rule applies (403 `csrf` without the `X-XSRF-TOKEN` header) and anonymous gets 401; the security rules are not loosened. The library takes `UserPrincipal.idToken()` from the session and calls `POST <internal-url, else issuer>/account/erase` with HTTP Basic (client id and secret of the `idp` registration, form-encoded per RFC 6749 section 2.3.1) and the form body `id_token_hint=<token>`, with Spring's `RestClient` and timeouts `portal.auth.idp.connect-timeout` (default 5s) and `portal.auth.idp.read-timeout` (default 10s). IdP answer 200 `{"redirect": <url or null>}` becomes the app's 200 `application/json` with the same shape and `Cache-Control: no-store`; IdP 4xx/5xx, timeout or unreachable becomes 502 `{"error":"idp_unreachable"}` with session and data untouched (retry is safe); a session without an ID token gets 409 `{"error":"id_token_missing"}`. The token, the secret and the IdP's body are never logged. The app's session is not ended here: the IdP's back-channel account-deleted notice ends the sessions and runs `AccountErasure`, the single place that erases app data. New public classes `AccountDeleteFilter` and `IdpAccountClient` (a bean that backs off when the app defines its own, for tests). Apps need no change except calling the endpoint.
- **Removed: `GET /account/delete`, the plain 302 to the IdP's confirm page that 0.2.2 shipped.** The IdP page is gone. `AccountDeleteRedirectFilter` and its public GET rule are deleted; a GET on that path now follows the normal rules like any unknown path (no redirect). The library's whole account-deletion surface is the single `POST /account/delete`. A session without an ID token gets 409 `id_token_missing`: the user signs out and in again, then retries. Apps that linked to the GET page call the POST instead.

## [0.2.2] (2026-12-12)

- **Account erasure on the IdP's account-deleted event (optional SPI `AccountErasure`).** `com.javanix.portal.identity.AccountErasure` has one method, `void erase(String sub)`: erase all of the user's data in the app; idempotent (an unknown `sub` is a no-op success); throw to signal failure. The back-channel logout endpoint now also reads the event `urn:javanix-portal:event:account-deleted` that the IdP adds to the logout token when the user deleted the account. The token is validated exactly as before (signature, issuer, audience, the logout event, `sub`, `jti`, no `nonce`); the sessions of the `sub` end as before; then, if an `AccountErasure` bean exists, `erase(sub)` runs and the answer is 200 only after it returned. If it throws, the answer is 500 `{"error":"erasure_failed"}` and the IdP delivers the token again (every 5 minutes, up to 30 days), so retries are not swallowed and `erase` must be safe to repeat. The log carries the exception class only, never the `sub` or a message. A token with only the account-deleted event (no logout event) is rejected like any other invalid token.
- Without an `AccountErasure` bean nothing changes for an app: 200, sessions ended, data kept; a line at INFO at startup says that account-deleted events are acknowledged without erasure.
- **`GET /account/delete` hands the user over to the IdP's account deletion page.** Public, no session, no CSRF (a GET): answers 302 with `Location` `<portal.auth.idp.issuer>/account/delete`. The target is built only from the configured issuer (a trailing slash is dropped), never from the request, so it cannot be used as an open redirect. An app erases the user's data with `DELETE /api/v1/me` (which ends its session) and then sends the browser here. Other methods are not handled by it (401/403 as for any unknown path). Constant `PortalPaths.ACCOUNT_DELETE`; filter `AccountDeleteRedirectFilter`. Apps need no change except linking to it.
- `BackchannelLogoutFilter` has a second public constructor taking the `AccountErasure` (null allowed); the three-argument one stays. Apps only add a bean.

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
