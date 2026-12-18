# Decision: independent shared Java libraries

Status: accepted. The initial extraction was made in December 2026; its implementation history is in Git and changelogs.

- identity, web and testkit share one producer build, with independent library versions/releases.
- Runtime libraries have compileOnly Spring dependencies; the application supplies its tested Boot baseline.
- Maven artifacts are served publicly through this repository's GitHub Pages, so local and Docker builds need no registry token.
- GitHub Packages was rejected for Maven read-token overhead; Maven Central was unnecessary for this portal.
- Security/web/test infrastructure is shared; account entities, schema and domain behaviour remain application-owned.
- Build scripts and version catalogs remain local to each application; shared build policy is documented in
  [infrastructure](https://github.com/javanix-portal/infrastructure/blob/main/docs/standards/build.md).

Current usage: [integration](wiring-an-app.md). Release/hosting: [publishing](publishing.md).
