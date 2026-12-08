# web/

The web version of UnBBayes (design: [docs/design/web-platform.md](../docs/design/web-platform.md),
issue #525). Phase 1, the service, is tracked in #715.

- `server/`: the service, Spring Boot on Java 21. It depends on the core only through its
  Maven coordinates (decision D12), so it can move to its own repository later.

## Build and run

```sh
mvn -q -DskipTests install          # the core, from the repository root
cd web/server
mvn -B test                         # the service's tests
mvn spring-boot:run                 # http://localhost:8080/actuator/health, /api/info
```

CI builds `web/` in the Web workflow (`.github/workflows/web.yml`), only when a push or PR changes
`web/`, the core's sources, the root `pom.xml` or the workflow itself.

## Run everything with Docker

To try the whole web version on one computer (the service, the editor and PostgreSQL), with
only Docker installed:

```sh
cd web
docker compose up --build           # first build takes a few minutes; then http://localhost:8080/
docker compose down                 # stop; networks stay in the "db" volume (down -v deletes them)
```

`compose.yaml` builds the image from `Dockerfile` (core, service and editor in one jar) and runs it
with the `postgres` profile. There is no login yet, so it listens on localhost only. It is for
local use, not for hosting (#825).

The licence of `web/` is not decided yet (see the design's open questions).
