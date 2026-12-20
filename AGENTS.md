# Book Duplicate Resolver

## Layout

This is a Java 21 / Kotlin / Spring Boot Maven reactor:

`bootstrap → adapters/{rest,mongodb,scheduler} → application → domain`

- `domain`: framework-free models, matching service, and domain exceptions.
- `application/port/input`: fun-interface use cases, with command/query/result subdirectories.
- `application/port/output`: repository interfaces.
- `application/port/exception`: application exceptions.
- `application/service`: framework-free use-case implementations.
- `adapters/rest`: controller, dto, security, exception, swagger, configuration packages.
- `adapters/mongodb`: impl, model, repository packages.
- `adapters/scheduler`: the single scheduling configuration and background jobs.
- `bootstrap`: composition root, executable packaging, and cross-module integration tests.

Keep the package `io.github.bookresolver`. Empty reference-layout directories are intentionally retained with `.gitkeep`. Do not introduce implementations merely to fill those folders.

## Commands

`frontend/` contains the React/TypeScript UI. Use Node.js 24+: `npm --prefix frontend ci`, `npm --prefix frontend test`, and `npm --prefix frontend run build`. Build it before Maven's `-Pui` profile to package the UI into the JAR. `npm --prefix frontend run test:e2e` runs desktop/mobile browser tests. Live/shared mode is the default; personal-browser mode must be explicit. Never put signing secrets in frontend configuration.

Run from the repository root:

```bash
mvn -s .mvn/settings.xml -Dmaven.test.skip=false test
MONGODB_IMAGE=mongo:7.0 mvn -s .mvn/settings.xml -Dmaven.test.skip=false verify
mvn -s .mvn/settings.xml -Dmaven.test.skip=false package
java -jar bootstrap/target/app.jar
docker compose -f dockers/development/docker-compose.yml up -d --wait
```

Integration tests default to MongoDB 8; the environment override selects MongoDB 7 on kernels incompatible with MongoDB 8. Do not reuse a MongoDB 8 volume for MongoDB 7. JWT_SECRET must be provided to run the app.

## Conventions

Use constructor injection, explicit public/internal/private declarations, and extension functions in Mappers.kt at boundaries. Domain and application must have no framework imports. Keep Spring Data inside the MongoDB adapter, and scheduled tasks inside the scheduler adapter. Controllers depend on input ports.

Preserve API behavior when restructuring. Preserve soft deletion, revision checks, optimistic review locking, unique pair/revision indexes, the shared analysis guard, and suggestion staleness rules. Tests run by default; do not introduce test-skipping defaults. All dependencies must resolve from public Maven Central.

Do not commit tokens, secrets, database data, IDE metadata, build outputs, or unrelated source code. No code comments unless requested.
