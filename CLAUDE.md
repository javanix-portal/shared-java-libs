# Contributor instructions

Read [README](README.md) for commands, [integration](docs/wiring-an-app.md) before changing the API,
and [publishing](docs/publishing.md) before changing releases.

- Library versions are independent; module gradle.properties files remain local placeholders.
- Spring dependencies stay compileOnly. Verify API/behaviour changes in the producing module and document breaking changes in its CHANGELOG.
- Security variations use documented properties/SPIs; do not add application-specific branches or copies here.
- PortalArchitectureRules descriptions are persistent frozen-store keys; changing them is a breaking change.
- Preserve public Maven coordinates and immutable releases. Release metadata lives in .github/release.json.
- Shared [development standards](https://github.com/javanix-portal/infrastructure/blob/main/docs/standards/development.md) apply where relevant to library code.

Shared Claude roles: [product agents](https://github.com/javanix-portal/infrastructure/blob/main/docs/agents.md).
