# web/

The web version of UnBBayes (design: [docs/design/web-platform.md](../docs/design/web-platform.md),
issue #525). Phase 1, the service, is tracked in #715.

- `server/`: the service, Spring Boot on Java 21. It depends on the core only through its
  Maven coordinates (decision D12), so it can move to its own repository later.
- `client/`: the editor (phase 2, #764), Vite + React + TypeScript, tested with Vitest. Every
  UI text is in English and Portuguese (`src/i18n.ts`). Built with `-Pclient`, it goes into the
  server's jar under `static/`, so one jar serves both (D11); other paths without a file extension
  get its `index.html`, except the service's own (`/api`, `/ws`, `/actuator`, `/v3`, `/swagger-ui`).
  - `src/theme/`: the design tokens (`tokens.css`, the desktop's `CanvasPalette` as CSS variables,
    checked by `tokens.test.ts`), light and dark themes (`theme.ts`: the user's choice or the
    system's), and Inter (design `docs/design/web-editor-ux.md`, #897).
  - `src/shell/`: the app shell (#898): top bar with the export menu (Radix), the tool rail
    (select, chance node with N, zoom, fit), the status bar, and `Icon`, which reads the desktop's
    SVG icons from `src/main/resources/icons/svg` at build time.
  - `src/protocol/`: the editing protocol's client. `NetworkStore` keeps the confirmed network
    (the server's `state` plus accepted ops), this client's pending ops shown at once and rolled
    back when rejected, and beliefs by version; it reconnects and resends edits and reads by `clientOpId`, reads stale tables again, and settles what is waiting when closed.
    `reducers.ts` mirrors the action layer and is tested against states recorded from the server.
    `undo.ts` (#902) gives each tab its own undo and redo: an edit is taken back by sending an
    inverse op worked out from the network before it, and undo is refused when someone else has
    changed a node the edit touched since.
  - `src/canvas/`: the network canvas on React Flow (#795). Nodes are the desktop's cards (#899:
    type dot, azul→verde bars, green ring and check for evidence) or, in the Compact view, pills; double-click
    adds a node, dragging between nodes adds an arc (cycles refused locally), Delete removes the
    selection as one `batch`, and a drop sends `move_node`. Open it with `/?network=<id>`.
  - `src/home/`: the home page (#904): new network, open or drop a file, the repository's examples
    (`examples/bn`, bundled as small chunks), and the networks on the server as links.
  - `src/evidence/`: the left panel (#900): every node with its states and beliefs (click observes,
    Alt-click rules out, also on the cards), P(evidence), Clear all, and a Nodes outline with a filter.
    `SoftEvidenceDialog` (#906) enters soft (likelihood) evidence, one weight per state, from the
    inspector, the panel or a card's soft evidence badge.
  - `src/analysis/`: the analysis panel (#907), opened from the rail: evidence impact
    (`evidence_impact`), independence (`d_separated`) and the network check (`check_network`), run
    as reads; node names find the node and the nodes a result is about are ringed on the canvas.
  - `src/palette/`: the command palette (#905, ⌘K / Ctrl+K or Ctrl+F) finds nodes by name or
    description and lists their commands, and the keyboard shortcuts dialog (`?`, or Help).
  - `src/print/`: printing (#958): the network (⌘P / Ctrl+P, or Export > Print network) on white,
    fitted to the page, and a node's table in the desktop's orientation (the command palette).
  - `src/canvas/clipboard.ts` copies, cuts and pastes nodes with the arcs between them and their
    tables (#909) through the system clipboard; `exportImage.ts` saves the canvas as SVG or PNG
    with html-to-image (MIT).
  - `src/panel/`: the panel of the selected node (#797): rename it, edit its states, and edit its
    probability table in a TanStack Table grid (rows must sum to 1; Normalize turns weights into
    probabilities). Each Apply sends one op.
  - `unbbayes.web.network.NetworkService` runs ops on networks: one single-thread executor per
    open network, each accepted edit appended to the op log (`OpLog`, in memory for now) as the
    next version, resends answered from the log, `busy` when a network's queue is full
    (`unbbayes.web.queue-capacity`, 64 by default). A network is reloaded by replaying its log.
    A network may have up to `unbbayes.web.max-nodes` nodes (1000 by default, #960; the action
    layer's own default of 200 is for the assistant). 1000 nodes open in a browser in about 2 s.
  - `unbbayes.web.rest` is the REST API (#747), documented by OpenAPI at `/v3/api-docs` and a
    Swagger UI at `/swagger-ui.html`. Errors are `{code, message, hint}` with a matching status
    (404 unknown network, 400 bad arguments, 422 impossible evidence, 503 busy).

    **REST API v1** (ADR #1315, `docs/design/rest-v1.md`, #1463): the same calls under `/api/v1/networks`,
    the public, versioned contract that scripts and the Python client use; the editor keeps the
    unversioned `/api/networks` below. A v1 call's `Location` is a v1 URL. v1 keeps the guards below
    (`list-networks`, `allow-delete`, the per-client limits). Its OpenAPI document is served at
    `/api/v1/openapi.json` and checked in at `web/server/api/openapi-v1.json`; after an intended API change,
    regenerate it with `mvn test -Dtest=OpenApiV1DocumentTest -Dunbbayes.openapi.update=true` and commit
    it. The Web workflow's `openapi` job runs `oasdiff` on a PR and fails a breaking change. `/api/info`
    lists the versions served (`api.versions`) and only the actions this server runs.
    `GET /api/info` is also the stable, unversioned operational endpoint (#1392): `version`, `commit` (the
    short git sha the build came from, `unknown` for a build without git) and `coreVersion`. It needs no
    sign-in, reads no database, and no per-client limit applies to it, so a monitor can poll it. The jar
    takes the commit from `-Dunbbayes.commit=$(git rev-parse --short HEAD)`; the image from
    `--build-arg COMMIT=$(git rev-parse --short HEAD)` (compose: `COMMIT=$(git rev-parse --short HEAD) docker compose up --build`).
    v1 errors (ADR #1315 §3, #1464) add two optional fields to `{code, message, hint}`: `action`, the
    action that failed, and `details`, specific to the code. A 429 or 503 sends `Retry-After` and the
    same number in `details.retryAfterSeconds`. The status is always `ErrorCodes.status(code)`;
    `ErrorCodesDocTest` checks the ADR's table against it, and the OpenAPI document lists every code.
    New codes are additive: a client treats a `code` it does not know as an unknown error of that status.
    **Sign-in** (#1351, #1347, `docs/design/web-login.md`): `unbbayes.web.auth.mode` is `off` by default, which is how every
    release so far behaves. `on` signs people in with Google, GitHub or any OpenID Connect provider, keeps accounts and
    sessions in the database (postgres profile), and adds CSRF protection for signing in and for state changes that a
    `__Host-ubb_*` cookie authenticates (the editor echoes the `__Host-XSRF-TOKEN` cookie in `X-XSRF-TOKEN`; a request with
    `Authorization: Bearer` ignores cookies and needs no token). Step by step:
    [Sign-in on your own server](../docs/developer/web-hosting.md#sign-in-on-your-own-server). It fails to start unless it has:
    - `unbbayes.web.auth.base-url`, the server's public address, for example `https://web.example.org`;
    - a provider: `unbbayes.web.auth.google.client-id` and `client-secret`, the same under `github`, or
      `unbbayes.web.auth.oidc.<id>.issuer-uri`, `client-id`, `client-secret` and optionally `name`. Register
      `<base-url>/auth/callback/<google, github or id>` as the redirect address there. Pass secrets as environment
      variables from a secret store, never in a file of the repository: `UNBBAYES_WEB_AUTH_GOOGLE_CLIENT_SECRET`, or
      `UNBBAYES_WEB_AUTH_OIDC_<ID>_CLIENTSECRET` (no hyphen, no underscore) for the others;
    - a database, and `allowed-origins` unless it listens on this computer only.
    `POST /auth/login/<provider>` starts a sign-in, `POST /auth/logout` ends it, and `GET /api/account` says who is signed
    in. `POST /account/link/<provider>` adds a provider to the account; `PATCH /api/account`,
    `DELETE /api/account/identities/<provider>` and `POST /api/account/sign-out-everywhere` change it. `DELETE /api/account` deletes it, after a recent sign-in, and
    `GET /api/account/deletion` says before what that would delete (#3824). These are the
    editor's own calls, not part of the public API. The editor shows its sign-in button, account menu and `/account` page
    only when `/api/info` says `signIn: true`. Behind a proxy that ends TLS, set `unbbayes.web.trust-proxy=true`; do not set `server.forward-headers-strategy`.

    **Who may open a network** (#1349, `unbbayes.web.access.Authorizer`), with sign-in `on`:

    | | made before accounts (`legacy`) | made by a guest (`guest`) | made by a signed-in person (`private`) |
    |---|---|---|---|
    | open, query, export, edit | anyone with its id | the browser that made it, in the editor only | its owner; its members, and whoever opened one of its share links (editing: editors, and a link for editors) |
    | rename, delete, restore | whoever sends its `X-Owner-Token` | the same browser, with no token | its owner, with no token |
    | share | nobody: claim it first | nobody | its owner |

    Anyone else gets `404 unknown_network`, exactly as for an id that does not exist; a WebSocket is closed with 4401
    (not signed in, with the reason `account deleted` if that is why) or 4403 (signed in). Signing out closes the editors that sign-in opened, with 4401; a session that
    expires closes them within the hour. With no room for one more editor it is closed with 4429 (this person's limit), 4430
    (the address's) or 4431 (the whole server's), sign-in on or off (`docs/developer/web-limits.md`). A visitor who creates or
    imports a network in the editor becomes a guest, with smaller limits and a cookie that opens it again (#1348,
    `docs/developer/web-limits.md`); under `/api/v1`, and for a script without cookies, both answer `401 login_required`.
    `GET /api/networks` lists the caller's own networks only. A network made over MCP belongs to nobody: only
    the operator's token edits it, and its `ownerToken` lets its holder read it. Over the WebSocket, `new_network` and
    `create_network` are refused (`not_allowed`): they would replace the whole network.
    `POST /api/v1/networks/{id}/claim` with `X-Owner-Token` makes an older network, or one made over MCP, the signed-in
    caller's own: its link then stops working for everyone else, and editors they have open are closed.

    **Share links** (#1349, `unbbayes.web.access.ShareLinks`). The owner makes one with `POST /api/v1/networks/{id}/share-links`
    and `{"role": "viewer"}` or `"editor"`, with an optional `expiresAt`. The answer has its `token`, once: the server
    keeps only a hash. The link is `/n/{id}#s={token}`; a browser never sends what follows `#`, so the token is in no log.
    The page posts it to `POST /api/v1/share-links/redeem`, and the network then opens in that browser with no account.
    `GET` on the same address lists the links and `DELETE .../share-links/{link}` revokes one, which closes the editors it
    had opened at once (4403). A link that reaches its `expiresAt` closes them within a minute. In the editor all this is in
    the **Share** dialog.

    **Members** (#1349, `unbbayes.web.access.NetworkMembers`). Someone who opened a link while signed in can join with `POST
    /api/v1/networks/{id}/members`. The network is then theirs to open, with the link's role, also when the link is revoked.
    The owner lists the members with `GET` on that address, and changes a role (`PATCH .../members/{member}`) or removes one
    (`DELETE`). An open editor follows at once: with a new role it connects again (1013), and without access it closes
    (4403). **Neither revokes a link they still have:** with it
    they can join again, with the link's role, so revoke that first.
    `GET /api/v1/networks` lists the networks one owns and has joined, the latter with a `role` and the owner's `by` and `byProviders`; `?scope=mine` or `shared`
    asks for one of the two. With `?deleted=true` one's own deleted networks that can still be restored come after them, each
    with `deletedAt` and `restorableUntil`; a guest gets theirs too, on `/api/networks` (#3434).

    **Class mode** (#3888). `PUT /api/v1/networks/{id}/editing` with `{"onlyOwner": true}` switches editing off for everybody
    but the owner, whatever their link or role says; `false` gives everybody back what they had. Only the owner may, in the
    browser. Open editors are told and stay connected. It lasts until it is switched back, and the owner's list has
    `onlyOwnerEdits: true` for such a network.

    **API tokens** (#1352, `unbbayes.web.auth.ApiTokens`). A signed-in person makes them at `/account/tokens`, and a script
    sends one as `Authorization: Bearer ubb_pat_...` to `/api/v1`, and nowhere else. It acts as that person: `read` opens,
    queries and exports their networks; `write` also creates, changes and deletes them. Sharing and claiming need the
    browser. A token lasts a year at most and is shown once; the server keeps only a hash. One that does not work
    gets `401 unauthenticated`, whatever cookies come with it.

    Set `unbbayes.web.auth.legacy-grace-end` when you turn sign-in on: until then `legacy` networks open by their link, and
    REST answers about them carry `Deprecation` and `Sunset`. Afterwards only the owner token's holder can read and claim one,
    and unclaimed ones are deleted (#1349, `docs/developer/web-limits.md`, "Networks made before accounts").

    Set `unbbayes.web.auth.privacy-notice` to the whole address of your own privacy notice. The sign-in dialog and the account menu then
    link it, and the site has its footer and a bar about cookies (#3558). Without it they show neither, and the dialog links the
    user guide's section on privacy. The bar says that UnBBayes uses only necessary cookies, with examples. If your hosting or proxy adds others, say so in your notice. The value `/privacy` is only for the project's
    public copy: it shows the notice in the program, which names who runs web.unbbayes.org (#3830).
    `unbbayes.web.auth.terms-of-use` does the same for your own terms of use, if you have any (#3863); `/terms` is the public copy's page.

    Turning sign-in `off` again opens none of these networks (#2968): with nobody signed in, a private one is `404
    unknown_network` for everyone but the operator's token, and no list shows it, until sign-in is on again. Never go back
    to a server version from before #2968 instead: it would open them all.

    **Actions** (#1465): `POST /api/v1/networks/{id}/actions/{action}` runs any action of the action
    layer (the MCP tools' names and arguments; `GET /api/v1/actions` lists them). Read-only actions take
    `?version=N`; with sign-in on, an earlier version is only for people who may edit the network, else `403 forbidden_role` (#3885). Edits are logged as author `rest`, with the `Idempotency-Key` header (a UUID) as their
    clientOpId, so a retry returns the first result; `If-Match: "N"` refuses an edit with 412
    `stale_version` once the network has moved past version N, and the answer's `ETag` is the new
    version in the same `"<version>.<engine tag>"` form a read sends (`If-Match` takes either form). `batch` runs at most 200 calls (`batch_too_long`), never a batch inside a batch, and the
    request body is at most `unbbayes.web.limits.body-bytes` (1 MiB). A batch is all or nothing: if a
    call fails, nothing changes and the answer is that call's error. A key names one call: reusing it
    for another action or other arguments is 422 `idempotency_key_reused`. **Send a key if you will
    retry**: without one, a retry after a lost answer or a 504 may apply the edit twice. A replay answers
    the first edit's version, so re-read before chaining `If-Match`. Until login (Web 1.2.0) every REST
    caller is author `rest`; with login, keys are scoped to the signed-in user.
    **Reads** (#1466): `GET /api/v1/networks/{id}` sends `ETag: "<version>.<engine tag>"` (8 hex digits
    of the engine version's hash, so an upgrade never answers 304 with stale JSON; `If-Match` accepts it and
    reads the version), and `If-None-Match` answers 304 from the op log without opening the network. A read-only action also has a cacheable GET form,
    `GET /api/v1/networks/{id}/actions/{action}?args=<JSON>[&version=N]`:
    - its arguments are RFC 8785 canonical JSON (anything else answers 308 to the canonical URL; numbers
      beyond ±2^53 are 400 `non_canonical_args`);
    - URLs over 8 KiB are 414 `uri_too_long` (use POST);
    - the `ETag` hashes the network, its version, the engine version, the action and the arguments, and
      `If-None-Match` answers 304;
    - a server-side memo answers repeated queries: at most `unbbayes.web.rest.memo-entries` (1000) results
      and `memo-bytes` (16 MiB), and none over 1 MiB;
    - reads that reach the network spend `unbbayes.web.limits.reads-per-second` / `read-burst` (20 / 100)
      per account, or per address without one, and a 304 or a memo hit is free;
    - arguments end up in access logs, so send private evidence with POST.
    `unbbayes.web.api.v1.enabled=false` turns v1 off (every `/api/v1` path answers 404); the public
    instance has v1 on only together with sign-in (#3696).

    | Call | What it does |
    |------|--------------|
    | `GET /api/networks[?limit=n]` | list networks, latest change first: id, name, version, created, lastChange (#904) |
    | `GET /api/networks?limit=N` | the networks, latest change first. `unbbayes.web.list-networks` chooses what it shows: `all` (default), `gallery` (curated gallery models only, none yet, from 1.0.0-rc5; on rc3 and rc4 it listed visitors' unedited example copies, #1882) or `none`; a hosted server sets `gallery` (#1332) |
    | `POST /api/networks` `{"name": "..."}` | create an empty network |
    | `PATCH /api/networks/{id}` `{"name": "..."}` | rename it (`rename_network`, an edit: versioned, undoable, seen by open editors); 1 to 100 characters (#1262) |
    | `POST /api/networks/import` (multipart `file`, optional `example`) | import a `.net`, `.net.gz`, `.dne` or `.xml` file; with `example` (a start-page example's id) the new network is marked as that example's copy; it is always a new network, answered 201 (#1260, #1879) |
    | `GET /api/networks/{id}[?version=v]` | read it (as `describe_network`), now or at version `v`; an earlier one only for people who may edit it (#3885) |
    | `POST /api/networks/{id}/query[?version=v]` `{"targets": [...], "evidence": {...}}` | posteriors |
    | `GET /api/networks/{id}/export?format=net\|net.gz\|xml\|dne` | download it; `X-Network-Version` says which version |
    | `DELETE /api/networks/{id}` (header `X-Owner-Token`) | delete it: `204`; `403 not_owner` without the token that creating or importing it returned (`ownerToken`, shown once), `403 example_copy` for an example's unedited copy, `410` if deleted already, `404` if unknown. Open editors are closed with code 4410. The delete is soft: see restore (#1261, #1283). `unbbayes.web.allow-delete=false` turns deleting off (`403 deletes_disabled`), and `with-sign-in` turns it on only together with sign-in, for a public server (#3434); deletes are rate-limited per client like creations (`429`) |
    | `POST /api/networks/{id}/restore` (header `X-Owner-Token`) | bring a deleted network back as it was, within `unbbayes.web.delete.retention` (default 7 days; then the purge removes it for good): `200`, `403 not_owner`, `409 not_deleted`, `404` once purged. A deleted network's other URLs answer `410 deleted_network` (#1283) |
  - `ws://host/ws/networks/{id}?since=v&author=a` is the editing protocol (with sign-in `on` the server sets the author and ignores `author`)
    (`unbbayes.web.editing.EditingHandler`): send `{type: "op", clientOpId, baseVersion, action,
    args}`, get `accepted` / `rejected` / `busy`. A client joining with `since` 0 first gets the network's
    whole `state`, and so does one that may only view and missed something (#3885); other clients' accepted ops arrive as `op`, and
    beliefs as `beliefs` with the version they were computed for. Browsers may connect from the
    server's own origin unless `unbbayes.web.allowed-origins` lists others.

## Build and run

```sh
mvn -q -DskipTests install          # the core, from the repository root
mvn -q -DskipTests install -f mcp/pom.xml   # the MCP module, which the service depends on (#851)
cd web/server
mvn -B test                         # the service's tests
mvn spring-boot:run                 # http://localhost:8080/actuator/health, /api/info, /swagger-ui.html
```

The editor, on its own or inside the jar:

```sh
cd web/client
npm ci && npm test                  # Node 20.19 or later
npm run dev                         # http://localhost:5173, proxies /api and /ws to localhost:8080
cd ../server
mvn -B -Pclient package             # builds the editor into the jar; downloads its own Node
java -jar target/unbbayes-web-server-1.3.0-SNAPSHOT.jar   # http://localhost:8080/
```

Browser tests (#959) drive the editor in Chromium against that jar, which they start themselves
on port 18080 (`UB_E2E_PORT`, `UB_E2E_JAR` to change). They check the beliefs the browser receives
against `e2e/fixtures/desktop.json`, the desktop core's numbers, which web/server's
`E2eFixtureTest` checks against the core on every build:

```sh
cd web/server && mvn -B -q -DskipTests -Pclient package && cd ../client
npx playwright install chromium     # once
npm run e2e
```

`npm run e2e-auth` runs the sign-in flows against a small provider on this computer (`e2e-auth/provider.mjs`; Google and
GitHub are never contacted). It needs an empty PostgreSQL: `playwright.auth.config.ts` says how to start one. Set
`UB_AUTH_SHOTS` to a folder to get a screenshot of each step.
A second copy of the service runs on the same database with sign-in off, to make networks from before accounts.

### MCP for agents (#851)

The service also speaks the Model Context Protocol at `POST /mcp` (JSON-RPC over HTTP, no streaming),
so an agent edits and queries the same networks the editor shows: its edits go to the op log under
the author `mcp-agent` and reach every open editor. It is **off until a token is set**:

```sh
UNBBAYES_WEB_MCP_TOKEN=choose-a-long-random-string mvn spring-boot:run
# then send "Authorization: Bearer choose-a-long-random-string" with every request
```

Without the token the endpoint answers 404; with a wrong one, 401. The tools are the action
layer's, except `open_network`, `save_network`, `undo` and `redo` (files on the server are not the
agent's; import and export go through the REST API). There is no "current network" over HTTP: every
tool but `new_network` and `create_network` takes the `network` id. Those two follow REST's
rules: they count towards the caller's creation rate (`unbbayes.web.limits.create-per-minute`; past
it the tool fails with `rate_limited`), and their result has the new network's `ownerToken`, which
REST's delete and restore ask for in `X-Owner-Token` (#1283). The service listens on this
computer only (the jar binds `127.0.0.1`; `compose.yaml` publishes `127.0.0.1:8080`), and the token is the
only protection until there are logins (design D10). In Docker, publish the port on `127.0.0.1` as
`compose.yaml` does: the image listens on `0.0.0.0` inside its container, so a bare
`docker run -p 8080:8080` would reach `/mcp` over plain HTTP from wherever the port is published.

### Visit counting (off by default)

The hosted public copy, <https://web.unbbayes.org>, counts how many people open the editor, with
[GoatCounter](https://www.goatcounter.com) (#1398). GoatCounter uses no cookies, and the counts are aggregate (the hosting's own `GAESA` session-affinity cookie, kept for 30 days, is separate). Each page load sends
one request to the counter with a fixed path (`/`), the title `UnBBayes` and an empty referrer, with no
HTTP `Referer`. **A network's id, name and content are never sent**: the id is the only key to a network, so
the editor never reads the address or the page title for the count (GoatCounter's own script isn't used,
since its defaults send parts of the address). The counter sees the visitor's IP address and browser as
any server would, and GoatCounter keeps no cookies and no profile.

It is off unless a server sets `unbbayes.web.analytics.goatcounter` (environment variable
`UNBBAYES_WEB_ANALYTICS_GOATCOUNTER`) to a GoatCounter count address such as
`https://unbbayes-web.goatcounter.com/count`. The jar, Docker and compose leave it empty, so a copy on your
own computer sends nothing. To turn it off on a deployment, clear the variable and redeploy. `/api/info` shows
`analytics` only while it is on.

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

The PostgreSQL tests use Testcontainers, so `mvn test` needs Docker. In CI, the job fetches the image for them from a mirror
first, and its last step fails if anything else came from Docker Hub. For a new image or tag in the tests, add it to the step
*Fetch PostgreSQL for the tests* in `web.yml` and `web-release.yml`.

CI builds `web/` in the Web workflow (`.github/workflows/web.yml`), only when a push or PR changes
`web/`, the core's sources, the root `pom.xml` or the workflow itself. The `client` job there runs `npm ci`, the tests and the build of
`web/client` (Rommel gave the go on 2026-12-08, #764).

## Run everything with Docker

To try the whole web version on one computer (the service, the editor and PostgreSQL), with
only Docker installed:

```sh
cd web
docker compose up --build           # first build takes a few minutes; then http://localhost:8080/
docker compose down                 # stop; networks stay in the "db" volume (down -v deletes them)
```

`compose.yaml` builds the image from `Dockerfile`, with the repository root as the build context
because the build compiles the core and the `mcp` module first (`docker build -f web/Dockerfile .`
does the same without compose). The image holds the service with the editor inside one jar. Compose
runs it with the `postgres` profile next to a `postgres:17-alpine` container (password
`POSTGRES_PASSWORD`, `unbbayes` unless you set it) and publishes the port on `127.0.0.1:8080` only.
Inside the container the jar listens on every interface (`SERVER_ADDRESS=0.0.0.0`,
`UNBBAYES_WEB_ALLOW_REMOTE=true`), so never publish the port on another address while there are no
logins. This setup is for local use, not for hosting (#825). The public copy at
<https://web.unbbayes.org> is a separate deployment on Cloud Run, with its own settings (#1266).

`web/` is licensed under LGPL-3.0, like the rest of the repository: see [LICENSE.txt](../LICENSE.txt).
