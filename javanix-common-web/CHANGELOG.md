# Changelog of javanix-common-web

Versions are the git tags `web-vX.Y.Z` (release product `lib-web`); newest first. A published version is never changed.

## 0.1.2 (2026-12-05)

- Repository move (2026-12-05): the library now lives in `shared-java-libs` and is published to `https://javanix-portal.github.io/shared-java-libs/maven`. No change to the code or the public API. The POM points at the new repository.
- Release tags are `web-vX.Y.Z` now (were `javanix-common-web-vX.Y.Z`); the Maven coordinates are unchanged.

## 0.1.1 (2026-12-04, from the infrastructure repository)

- No code change; tagged together with identity and testkit. (A stray duplicate of `PortalDefaultsEnvironmentPostProcessor.java` outside `src/main/java`, never compiled, was removed from the sources.)

## 0.1.0 (2026-12-04, from the infrastructure repository)

The first release: `Problems` and the exceptions every API maps to a stable `code`, the problem advice, `RequestSizeLimitFilter` (413), the SPA static resources, the `Clock`, the platform defaults (probes and Prometheus, graceful shutdown, forwarded headers, a 30-day session).
