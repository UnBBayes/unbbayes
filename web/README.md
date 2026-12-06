# web/

The web version of UnBBayes (design: [docs/design/web-platform.md](../docs/design/web-platform.md),
issue #525). Phase 1, the service, is tracked in #715.

- `server/`: the service, Spring Boot on Java 21. It depends on the core only through its
  Maven coordinates (decision D12), so it can move to its own repository later.
- `client/`: the editor (phase 2, #764), Vite + React + TypeScript, tested with Vitest. Every
  UI text is in English and Portuguese (`src/i18n.ts`). Built with `-Pclient`, it goes into the
  server's jar under `static/`, so one jar serves both (D11); other paths without a file extension
  get its `index.html`, except the service's own (`/api`, `/ws`, `/actuator`, `/v3`, `/swagger-ui`).
  - `src/protocol/`: the editing protocol's client. `NetworkStore` keeps the confirmed network
    (the server's `state` plus accepted ops), this client's pending ops shown at once and rolled
    back when rejected, and beliefs by version; it reconnects and resends edits and reads by `clientOpId`, reads stale tables again, and settles what is waiting when closed.
    `reducers.ts` mirrors the action layer and is tested against states recorded from the server.
  - `src/canvas/`: the network canvas on React Flow (#795). Nodes show belief bars; double-click
    adds a node, dragging between nodes adds an arc (cycles refused locally), Delete removes the
    selection as one `batch`, and a drop sends `move_node`. Open it with `/?network=<id>`.
  - `src/panel/`: the panel of the selected node (#797): rename it, edit its states, and edit its
    probability table in a TanStack Table grid (rows must sum to 1; Normalize turns weights into
    probabilities). Each Apply sends one op.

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

CI builds `web/` in the Web workflow (`.github/workflows/web.yml`), only when a push or PR changes
`web/`, the core's sources, the root `pom.xml` or the workflow itself. It does not build or test
`web/client` yet: adding Node to that workflow waits for Rommel's go (#764).

The licence of `web/` is not decided yet (see the design's open questions).
