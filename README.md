# Shared Java libraries

Shared runtime and test facilities for the portal. Maven group: com.javanix.portal. Spring dependencies are compileOnly;
applications supply their own Spring Boot dependency set. This repository does not publish build conventions or a shared app catalog.

| Library | Responsibility |
|---|---|
| identity | OIDC client login, session/CSRF/security headers, logout and account-deletion integration |
| web | Stable API problems, limits, SPA resources and runtime defaults |
| testkit | OIDC stub, PostgreSQL test infrastructure, API helpers and shared ArchUnit rules |

## Use

```kotlin
// build.gradle.kts
repositories {
    mavenCentral()
    maven { url = uri("https://javanix-portal.github.io/shared-java-libs/maven") }
}

dependencies {
    implementation("com.javanix.portal:identity:0.2.3")
    implementation("com.javanix.portal:web:0.1.7")
    testImplementation("com.javanix.portal:testkit:0.1.2")
}
```

[Application integration](docs/wiring-an-app.md) owns the properties, SPIs, testkit and override rules.
[Publishing](docs/publishing.md) owns artifact hosting and co-development; [decision](docs/decision.md) records the rationale.

## Build

```bash
./gradlew build
./gradlew :web:test
./gradlew publish -PpagesDir=/tmp/portal-maven -Pversion=0.0.0-local
```

Each library has an independent release tag. Release notes:
[identity](identity/CHANGELOG.md), [web](web/CHANGELOG.md), [testkit](testkit/CHANGELOG.md).
Versions in module gradle.properties are local placeholders; production versions come from release tags.
Release process and dependency updates: [internal-ci](https://github.com/javanix-portal/internal-ci/blob/main/docs/release.md).
[Portal standards](https://github.com/javanix-portal/infrastructure/blob/main/docs/README.md).

License: GNU AGPL v3 or later; see [LICENSE](LICENSE).
