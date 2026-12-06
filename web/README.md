# web/

The web version of UnBBayes (design: [docs/design/web-platform.md](../docs/design/web-platform.md),
issue #525). Phase 1, the service, is tracked in #715.

- `server/`: the service, Spring Boot on Java 21. It depends on the core only through its
  Maven coordinates (decision D12), so it can move to its own repository later.
  - `unbbayes.web.network.NetworkService` runs ops on networks: one single-thread executor per
    open network, each accepted edit appended to the op log (`OpLog`, in memory for now) as the
    next version, resends answered from the log, `busy` when a network's queue is full
    (`unbbayes.web.queue-capacity`, 64 by default). A network is reloaded by replaying its log.
  - `unbbayes.web.rest` is the REST API (#747), documented by OpenAPI at `/v3/api-docs` and a
    Swagger UI at `/swagger-ui.html`. Errors are `{code, message, hint}` with a matching status
    (404 unknown network, 400 bad arguments, 422 impossible evidence, 503 busy).

    | Call | What it does |
    |------|--------------|
    | `POST /api/networks` `{"name": "..."}` | create an empty network |
    | `POST /api/networks/import` (multipart `file`) | import a `.net`, `.dne` or `.xml` file |
    | `GET /api/networks/{id}[?version=v]` | read it (as `describe_network`), now or at version `v` |
    | `POST /api/networks/{id}/query[?version=v]` `{"targets": [...], "evidence": {...}}` | posteriors |
    | `GET /api/networks/{id}/export?format=net\|xml` | download it; `X-Network-Version` says which version |

## Build and run

```sh
mvn -q -DskipTests install          # the core, from the repository root
cd web/server
mvn -B test                         # the service's tests
mvn spring-boot:run                 # http://localhost:8080/actuator/health, /api/info, /swagger-ui.html
```

CI builds `web/` in the Web workflow (`.github/workflows/web.yml`), only when a push or PR changes
`web/`, the core's sources, the root `pom.xml` or the workflow itself.

The licence of `web/` is not decided yet (see the design's open questions).
