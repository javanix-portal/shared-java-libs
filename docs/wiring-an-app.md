# Application integration

Dependency repository/coordinates and release-maintained version examples: [README](../README.md#use).
Each app pins identity/web/testkit independently in its own version catalog. Spring dependencies are supplied by the app's Boot BOM.

The app supplies Spring MVC, Security, OAuth2 client, Actuator, Validation and its session store (JDBC in portal apps).
Have each service's `UserRepository` implement `PortalAccountStore` directly with small default methods. The shared library
supplies `PortalAccountManager`, `CurrentUser`, `CurrentUserProvider` and `UserCreatedEvent`. The IdP issues its stable
internal UUID as OIDC `sub`; the manager uses that UUID as the service-local user id and owner key in domain tables. Keep
the minimal service-owned row needed for local ownership checks, account erasure and transaction-scoped user locks. Do not
copy upstream credentials or profile fields into service tables. The manager handles `AccountErasure`; app listeners create
app-specific defaults in the same sign-up transaction.
`AccountEndpoints` supplies the shared parts of `DELETE /me` (data, every session, current session) and the `GET /me/export`
attachment; the controller maps `CurrentUser` to its generated `Me` and assembles its own export. `portal.security.account-cache-ttl`
(default `0s`) trusts an active account across requests for that long, so a disabled account loses access within the TTL.

## Configuration and extension points


What differs per app is said in properties (`portal.security.*`) or by a `PortalSecurityCustomizer` bean, never by a copy
of the security configuration. Properties can be set from the environment (`PORTAL_SECURITY_PUBLIC_GET`, ...).

| Property | Meaning |
|---|---|
| `portal.apps-url` | public URL of the portal `apps.json`; its origin is added to `img-src` and `connect-src`, and its sibling hosts (`https://*.<parent domain>`, e.g. `apps.example.com` gives `https://*.example.com`; `*.localhost` locally; none for an IP or a bare two-label host) to `img-src`, so the switcher shows the apps' `/icon.svg` |
| `portal.security.public-get` | request patterns anyone may GET without a session |
| `portal.security.csp.<directive>` | sources added to a CSP directive, or a new directive |
| `portal.security.avatar-host` | the one third-party image host (the IdP's picture claim) |
| `portal.security.sign-up-locales` | the locales an account can start with, the first is the default |
| `portal.security.enabled` | `false` switches the whole security autoconfiguration off |
| `portal.limits.max-body-bytes` | the largest request body (413) |
| `portal.web.spa.enabled` | the SPA static resources and index fallback |

`PortalSecurityCustomizer` (a bean, ordered with `@Order`) has three defaults-empty methods: `publicGet(Collection<String>)`,
`contentSecurityPolicy(ContentSecurityPolicy)` (the full builder: `add`, `set`, `remove`) and `customize(HttpSecurity)`
(the last word, before the chain is built). App-specific problems stay in the app as their own `@RestControllerAdvice`
(rwx: `GoneException`, `DuplicateException`); the shared advice maps `InvalidRequestException`, `NotFoundException`,
`LimitReachedException`, `PayloadTooLargeException`, `RuleViolationException` (status and code), the Bean Validation
failures and, when JPA is on the classpath, a query timeout (503 `timeout`). To override a shared mapping give the app
advice `@Order(Ordered.HIGHEST_PRECEDENCE)` (the shared one is at `HIGHEST_PRECEDENCE + 10`).

The content security policy the libraries produce: `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline';
img-src 'self' data: <avatar host> <apps.json origin> <sibling hosts wildcard>; font-src 'self' data:; connect-src 'self' <apps.json origin>;
object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'`, then the additions. The order of
sources inside a directive can differ from an app's current string (pinmap: `blob:` came before the avatar host); an app
test that compares the whole string changes when the app is wired.


## Tests


`@PortalIntegrationTest` is a full-stack test on a real PostgreSQL, the OIDC stub and MockMvc, with one cached Spring
context for all test classes. It brings `PortalTestInfra` (the stub, the `portal.auth.idp.*` properties pointing at it and
the `Api` bean) and `TestPostgres`. What the app adds is its own test users: a type that implements
`Api.SessionCarrier` (`Cookie cookie()`, the SESSION cookie of a signed-in user, created through the app's own fixtures).

```java
@Target(TYPE) @Retention(RUNTIME)
@PortalIntegrationTest
@Import(TestInfra.class)          // the app's TestUsers (creates and signs in users) and the like
public @interface IntegrationTest { }

@IntegrationTest
class SettingsTests {
    @Autowired Api api;
    @Autowired TestUsers users;

    @Test void anonymousIsRejected() { api.get("/api/v1/settings").expectProblem(401, "unauthorized"); }
    @Test void aUserReadsHisSettings() { api.as(users.newUser()).get("/api/v1/settings").expect(200); }
}
```

- **A test with a real server** (`webEnvironment = RANDOM_PORT`) that does not use the annotation must import both
  `PortalTestInfra` and `TestPostgres` itself. Without them `portal.auth.idp.*` is missing and the context fails at startup
  with an explanation of what to set (the failure analyzer of `identity`).
- **PostgreSQL image.** `postgres:17-alpine`, the major of the platform. To test against another one set the system property
  `portal.testkit.postgres-image` (in Gradle: `systemProperty("portal.testkit.postgres-image", "postgres:18-alpine")` in the
  `test` task) or the environment variable `PORTAL_TESTKIT_POSTGRES_IMAGE`; the property wins, a blank value is ignored.
- `Api.as(user)` fails at once, with a message, when the user's `cookie()` is `null` (a user that was not created through the
  app's fixtures).
- Do not add per-class `@MockBean` or properties to a class that uses the shared context: it creates another context.
- **ArchUnit is the app's dependency.** The testkit declares it `compileOnly`, so an app that calls `PortalArchitectureRules`
  has `testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")` itself (every portal app already does for its
  `ArchitectureTests`); the same holds for the Spring test starters and `spring-boot-testcontainers`.

### The ArchUnit rules and frozen stores

`PortalArchitectureRules` rules have **fixed descriptions** (`portal: no native queries (...)` and so on), because ArchUnit's
`FreezingArchRule` keys its store on the description of the rule. A description rendered from the predicates changes with the
ArchUnit version and with how a class name is written (an early copy of the rules stored `org.mapstruct.Mapper` where a
later one rendered `@Mapper`), and the frozen violations are silently orphaned. Changing one of these strings is a breaking
change of the library. An app that already has a frozen store written by its own copy of the rules regenerates it once when
it switches: delete the files of the old keys under `archunit_store` (and the line in `stored.rules`) and let ArchUnit create
the new ones (`freeze.store.default.allowStoreCreation=true` in the test `archunit.properties`). An empty store needs nothing.



Register a new direct-library consumer with [internal-ci dependency updates](https://github.com/javanix-portal/internal-ci/blob/main/docs/dependencies.md).
The [platform contract](https://github.com/javanix-portal/infrastructure/blob/main/docs/contracts/application-platform-v1.md) defines chart/namespace ownership.
