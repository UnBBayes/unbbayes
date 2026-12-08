# web/

The web version of UnBBayes (design: [docs/design/web-platform.md](../docs/design/web-platform.md),
issue #525). Phase 1, the service, is tracked in #715.

- `server/`: the service, Spring Boot on Java 21. It depends on the core only through its
  Maven coordinates (decision D12), so it can move to its own repository later.
- `client/`: the editor (phase 2, #764), Vite + React + TypeScript, tested with Vitest. Every
  UI text is in English and Portuguese (`src/i18n.ts`). Built with `-Pclient`, it goes into the
  server's jar under `static/`, so one jar serves both (D11); other paths without a file extension
  get its `index.html`, except the service's own (`/api`, `/ws`, `/actuator`, `/v3`, `/swagger-ui`).

## Build and run

```sh
mvn -q -DskipTests install          # the core, from the repository root
cd web/server
mvn -B test                         # the service's tests
mvn spring-boot:run                 # http://localhost:8080/actuator/health, /api/info
```

The editor, on its own or inside the jar:

```sh
cd web/client
npm ci && npm test                  # Node 20.19 or later
npm run dev                         # http://localhost:5173, proxies /api and /ws to localhost:8080
cd ../server
mvn -B -Pclient package             # builds the editor into the jar; downloads its own Node
java -jar target/unbbayes-web-server-0.1.0-SNAPSHOT.jar   # http://localhost:8080/
```

### Storage

By default the op log and snapshots live in memory, so no database is needed and a restart
forgets every network. With the `postgres` profile they go to PostgreSQL (design D7): an op is
acknowledged only after its insert commits, and a restart loses nothing. Flyway creates the
schema (`server/src/main/resources/db/migration`).

```sh
docker run -d --name unbbayes-db -p 5432:5432 -e POSTGRES_DB=unbbayes \
  -e POSTGRES_USER=unbbayes -e POSTGRES_PASSWORD=unbbayes postgres:17-alpine
SPRING_DATASOURCE_USERNAME=unbbayes SPRING_DATASOURCE_PASSWORD=unbbayes \
  mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

Set `SPRING_DATASOURCE_URL` for another database. A network loads from its latest snapshot and
the ops after it; `unbbayes.web.snapshot-every` (default 100) sets how often snapshots are taken.

The PostgreSQL tests use Testcontainers, so `mvn test` needs Docker.

CI builds `web/` in the Web workflow (`.github/workflows/web.yml`), only when a push or PR changes
`web/`, the core's sources, the root `pom.xml` or the workflow itself. The `client` job there runs `npm ci`, the tests and the build of
`web/client` (Rommel gave the go on 2026-12-08, #764).

The licence of `web/` is not decided yet (see the design's open questions).
