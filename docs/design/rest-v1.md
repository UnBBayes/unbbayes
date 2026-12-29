# REST API v1: a public, versioned contract

**Status:** Approved by Rommel (2026-12-12, on #1329, with §8 and the gallery-only public list; ADR) · **Issue:** #1315 · **Updated:** 2026-12-12 (revision 3: two-step rollout, §7 and
Rollout; revision 2 was the Web reviewer's technical pass)

Decision 12 of the growth plan, approved by Rommel: the web server's REST API becomes a public
contract with a version. It sits at the head of the longest chain in that plan:

> REST v1 → the Python client (`pip install unbbayes`) → wheels with a runtime → Colab notebooks →
> the JOSS paper.

## Problem

- Today the REST API lives at `/api/networks` (`NetworkController`) with no version. Edits travel
  only over the WebSocket (`/ws/networks/*`, `EditingHandler`), as `Op` records
  (`action`, `args`, `clientOpId`, `baseVersion`). MCP has its own surface at `/mcp`.
- A Python client, notebooks and a paper need an HTTP surface that:
  - can edit without a WebSocket;
  - says which version it is;
  - doesn't break under a client written last month.
- Nothing today states what may change.

## Goals and non-goals

**Goals:**
- A versioned path, with rules for what a minor change may do and how something is retired.
- One vocabulary: REST actions are the action-layer names that MCP exposes as tools (`add_node`,
  `set_cpt`, `query`, …).
- One error model, **taken from the shipped status map**, with a test that keeps the doc and the code in
  step.
- Read paths that a launch-day spike can't turn into a queue on the single network executor
  (`maxScale 1`, #1270).
- A shared parity corpus that Java, REST and Python tests all run (decision 19).

**Non-goals:**
- Logins, roles and sharing themselves: the web login ADR (`web-login.md`, PR #1350) defines them. This
  record only says how REST v1 carries them (§7).
- GraphQL, gRPC, or streaming edits over REST. The WebSocket stays the live-editing channel, versioned
  separately.
- Implementation, which comes after the Dec 14 budget reset (see Rollout).

## Design

```mermaid
flowchart LR
  Py[Python client] -->|HTTPS /api/v1| API[REST v1 controllers]
  NB[Notebooks / curl] --> API
  Web[Browser editor] -->|WebSocket ops| WS[EditingHandler]
  Agent[MCP client] -->|/mcp| MCP[McpController]
  API --> NS[NetworkService]
  WS --> NS
  MCP --> NS
  NS --> AL["Action layer: ActionRegistry.standardWithout(REFUSED)"]
  NS --> Store[(Op log + snapshots: Postgres or memory)]
  API -. GET, ETag .-> Cache[(HTTP cache / CDN)]
```

Every surface goes through `NetworkService` and the same filtered action registry. REST v1 adds no
logic of its own: it is routing, validation and the contract.

### 1. Versioned paths

- **Base:** `/api/v1/`. The major version is in the path and nowhere else.
- **`/api/info`** (unversioned) adds `"api": {"versions": ["v1"]}`. That is additive. It is also a stable operational
  endpoint (#1392): `version`, `commit` (short git sha, `unknown` without git) and `coreVersion`, with no sign-in,
  no database access and no per-client limit, so a deploy check can poll it.
- **The unversioned `/api/networks/...` stays as it is for the 1.x web client** until that client
  moves to v1. Then it is deprecated under §4. It is *not* promised to equal v1 where v1 differs
  (the list endpoint, §2).
- **OpenAPI:** springdoc generates the document, served at `/api/v1/openapi.json` and **checked in**
  at `web/server/api/openapi-v1.json`. Its output is made deterministic: paths, properties and enum
  values are sorted, with `springdoc.writer-with-order-by-keys=true` or a post-processing step, so the
  CI diff only shows real changes.

### 2. Resources and actions

| Method and path | What it does | Notes |
|---|---|---|
| `GET /api/v1/networks` | **lists the gallery's models only. Every other network is unlisted: anyone with its link (its id) can open it.** (Approved by Rommel, 2026-12-12.) | paged: `?limit`, `?cursor`. Each entry links to `/gallery/{id}@{version}`. Web 2.0 (logins) may add the caller's own networks: an additive change |
| `GET /api/v1/gallery/{id}@{version}` | one immutable gallery model (the model document) | the only way to fetch a gallery model; no `?gallery=` flag |
| `POST /api/v1/networks` | create; body `{"name"?, "from"?: "<gallery id>@<version>"}` | `201`, `Location`, `ownerToken` (#1283); counts towards `create-per-minute` (#1263) |
| `POST /api/v1/networks/import` | upload `.net`, `.dne`, XMLBIF; optional `example` part | as shipped in 1.0 (#1260/#1284): **`201`**, always a new network of its own: since #1879 an import never reuses another visitor's copy (the **`200`** "reopened" answer of #1260 is gone; the start page reopens the visitor's own copy from the browser); size caps from #1263 |
| `GET /api/v1/networks/{id}` | the network: nodes, states, arcs, tables, version | `ETag` (§5) |
| `PATCH /api/v1/networks/{id}` | rename | same as `rename_network` |
| `DELETE /api/v1/networks/{id}` | soft delete | `X-Owner-Token` (#1283) |
| `POST /api/v1/networks/{id}/restore` | undo a soft delete | `X-Owner-Token` |
| `GET /api/v1/networks/{id}/export?format=net\|xmlbif\|dne` | download | |
| `POST /api/v1/networks/{id}/query` | **the shipped query**: `targets`, per-request `evidence` (not kept), and **`?version=N`** to query an earlier version | kept as is: a "what if" that leaves the network's evidence unchanged |
| **`POST /api/v1/networks/{id}/actions/{action}`** | **run one action-layer action**; the body is its arguments | **new**; see below |
| `GET /api/v1/actions` | the catalogue: name, read-only flag, argument and result JSON Schemas | **generated from `ActionRegistry.standardWithout(NetworkService.REFUSED)`**, the registry the service runs |

**Actions mirror the MCP tool names.** `{action}` is any name in the filtered registry. Today that is:

> `add_edge`, `add_node`, `batch`, `check_network`, `clear_evidence`, `compile`, `d_separated`,
> `describe_network`, `evaluate`, `evidence_impact`, `expected_utilities`, `get_cpt`,
> `junction_tree`, `move_node`, `query`, `query_scenarios`, `remove_edge`, `remove_node`,
> `rename_node`, `set_cpt`, `set_cpt_from_counts`, `set_cpt_noisy_or`, `set_evidence`,
> `set_explanation`, `set_hierarchy`, `set_node_color`, `set_states`, `suggest_cpt`.

- **Refused:** `NetworkService.REFUSED` names `open_network`, `save_network`, `undo`, `redo` and
  `import_network`. These answer **400 `not_allowed`**, as over the WebSocket. Server-side undo over
  REST is out of v1. `new_network` and `create_network` map to `POST /networks`.
- **`/api/info`:** it lists all 35 registry actions today, including the refused ones. Rollout item
  1 makes it list the filtered registry, so nothing advertises an action the server refuses.
- **Arguments and results** are exactly the action layer's, the same JSON Schemas MCP publishes.
  For example, `query` takes `targets` and `evidence`, and `clear_evidence` takes `nodes`.
- **Read-only actions** also accept `?version=N`, the same time travel as `/query`. Edits always
  apply to the current version.
- **Earlier versions are for the owner and for people who may edit** (#3885), since something that was removed is still in
  them. Whoever may only view gets `403 forbidden_role` for a `?version=` below the current one, before any `304` or remembered
  result. The current version's number stays allowed, and a token needs only the scope `read`. With sign-in off nothing changes.
- **Batch has one spelling:** `POST /actions/batch` with the action layer's own body,
  `{"actions": [{"action", "args"}…]}`. There is no second `{"ops": …}` endpoint.
  - It is atomic: it validates every call first, rolls back on the first failure and restores
    evidence.
  - It refuses `new_network`, `undo` and `redo` inside, and a batch inside a batch (400
    `invalid_arguments`), so 200 is the most calls one request runs.
  - v1 caps it at **200 calls** (`batch_too_long`, 400), and `body-bytes` still applies: the request
    body is at most `unbbayes.web.limits.body-bytes` (1 MiB by default; larger is 413 `too_large`).
  - **Partial failure:** there is none. If any call fails, the earlier ones are taken back, the
    network keeps its version, nothing is logged, and the answer is the failing call's error
    (with `action: batch`). If all succeed, the batch is one version and one log record.
- **Evidence levels** (MCP 1.1.0 result fields such as `exact`, `basis` and `warnings`) come through
  the action layer, so REST, MCP and Python get them together.

**Idempotency (edits).**
- The op log replays by `(network, author, clientOpId)`, and an edit needs a non-blank `clientOpId`.
  REST sets both itself:
  - **`author`** is **`user:<uuid>`** for a signed-in caller (the stable user id; collaborators see
    the display name), and the constant **`rest`** for everyone else. It must not be derived from the client's address: the
    WebSocket broadcast shows `author` to every editor of the network, and a hash of an IPv4 address
    can be reversed by trying all of them. A per-address author would also break a retry that comes
    from another address, such as a phone switching networks.
  - **`clientOpId`** is the `Idempotency-Key` header. It must be a UUID (36 characters); anything
    else is **400 `invalid_arguments`**. Without the header, the server mints a random UUID: no replay,
    but the edit still applies.
- **The UUID is what keeps clients apart.** Random UUIDs don't collide in practice, so sharing the
  `rest` namespace is safe. A replay with the same key, from any address, returns the first result.
- A client that resends someone else's key, seen in the broadcast, only gets back a result that
  client could already see. Nothing is applied twice.
- **A key names one call.** A replay must carry the same action and arguments as the logged edit;
  anything else is **422 `idempotency_key_reused`**, so a reused key never silently drops an edit
  (#1465). A replay answers the logged result, whose `version` and `ETag` are those of the first edit,
  not the network's current version: re-read before chaining `If-Match` from it.
- **A rejected edit is not logged**, so after fixing its arguments the client sends a new key (the
  server remembers a rejection per key only in memory).
- **Without a key, a retry may apply twice.** After a lost answer or a 504 `timeout` the edit may
  still run, so a client that will retry sends a key.
- **Scope at login.** With `auth.mode=off` every REST caller is author `rest`, so keys share one
  namespace per network; that is safe because a network id is already its capability and UUIDs are
  unguessable. When login ships (Web 1.2.0, #1352), the author becomes the principal (`user:<uuid>`), and
  keys are then scoped to each caller.

**Optimistic concurrency (new, opt-in).**
- `If-Match: "<etag>"` on an edit refuses it with **412 `stale_version`** (a new code) when the
  network has moved on.
- `If-Match: *` means "the network exists and isn't deleted".
- A deleted network answers **410 `deleted_network`** before any `If-Match` check.
- Without `If-Match`, an edit applies to the current version, as WebSocket edits do today (where
  `baseVersion` is only range-checked).

### 3. Error model

- **One body everywhere:** the existing `ApiError` (`code`, `message`, `hint`), plus two optional
  fields. Both additions are additive.

  ```json
  {"code": "unknown_node", "message": "no node named Smoker", "hint": "describe_network lists the nodes.",
   "action": "set_evidence", "details": {}}
  ```
- **`code` is the contract.** Clients branch on `code`, never on `message`; `message` and `hint` may
  change. **A client treats a `code` it does not know as an unknown error with that status**: new codes
  are additive, so an older client keeps working when v1 adds one. The registry is `ActionException`'s codes plus `NetworkService`/`ErrorCodes`'s, published as
  an OpenAPI enum.
- **The status is always `ErrorCodes.status(code)`**, for every endpoint, including a failed action:
  a failed action answers with *its code's* status, never a 200 with `ok: false`. MCP keeps its own
  convention (`isError` in a tool result), because that's MCP's spec.
- **The table below is the shipped map** (`ErrorCodes.status` on main, 2026-12-11), which v1
  freezes. A test, `ErrorCodesDocTest`, parses this table and fails if it differs from
  `ErrorCodes.status` for any registered code, so the doc can't drift.

| Status | Codes |
|---|---|
| 400 | every code not listed below, among them `invalid_arguments`, `unknown_action`, `unknown_node`, `unknown_state`, `duplicate_name`, `arc_exists`, `unknown_arc`, `would_create_cycle`, `unsupported_node`, `invalid_table`, `invalid_evidence`, `unsupported_format`, `io_error`, `nothing_to_undo`, `unknown_data`, `invalid_op`, `not_allowed`; new in v1: `batch_too_long`, `non_canonical_args` (see §5) |
| 401 | **added by the login ADR (§7):** `unauthenticated` (with `WWW-Authenticate: Bearer`); `login_required` (a guest limit that signing in lifts; **no** `WWW-Authenticate`) |
| 403 | `deletes_disabled`, `not_owner`, `example_copy`; added by the login ADR: `forbidden_role` |
| 404 | `unknown_network`; added by the login ADR: `unknown_link` (a share link that is revoked, over, or never was) and `unknown_member` |
| 409 | `not_deleted`, `no_network` |
| 410 | `deleted_network` |
| 412 | **new in v1:** `stale_version` |
| 413 | `too_large` |
| 414 | **new in v1:** `uri_too_long` (§5) |
| 422 | `impossible_evidence`, `compile_failed`; **new in v1:** `idempotency_key_reused`; the refusals of the bounds action (#2589): `bounds_refused`, `bounds_finding_not_hard`, `bounds_finding_stale` |
| 429 | `rate_limited`, with a `Retry-After` header and `details.retryAfterSeconds` |
| 500 | `internal`, `load_failed` |
| 503 | `busy`, `closed`, `not_committed`, with `Retry-After` |
| 504 | `timeout` |
| 507 | `network_limit`, `storage_limit`, `op_limit` |

`path_not_allowed` can't happen over REST, because file actions are refused. If it ever does, it's
400. **`details`** is optional and specific to each code: for example `{"limit": 10,
"retryAfterSeconds": 41}` for `rate_limited`.

### 4. Compatibility and deprecation

**In a v1 minor release, the server may:**
- add endpoints, actions, optional request fields, response fields, error codes and enum values;
- loosen a validation;
- add headers;
- add the caller's own networks to `GET /networks` once logins exist.

**It may not:**
- remove or rename any of those;
- change a field's type or meaning;
- make an optional field required;
- change a status code for an existing condition (§3's table, enforced by `ErrorCodesDocTest`);
- change the numbers. Beliefs for a parity-corpus case must stay within the case's tolerance (§6).
  A bug fix that changes numbers updates the corpus in the same PR, under `gate:tl`, with the
  reason in the changelog.

**Clients must ignore fields they don't know.** The Python client is tested against a server that
adds a random extra field to every response.

**Deprecation:**
- A deprecated endpoint or field keeps working for **at least 6 months and at least two web minor
  releases**, whichever is longer.
- It answers with `Deprecation` and `Sunset` headers (RFC 8594) and a `Link` to the migration note.
- The changelog says so.

**The one announced exception: the end of the legacy grace period** (the login ADR, #1350 §3).
- When login goes live on the public instance (before v1 ships, §7), networks that already exist
  become `legacy` and keep answering as today for **90 days** (confirmed by Rommel, 2026-12-12).
- On the grace end date, reads and edits of unclaimed legacy networks change from 200 to
  `404 unknown_network` for everyone except their owner-token holder. That's a status change for an
  existing condition, which the rule above forbids.
- It's allowed once, because the date is announced in advance:
  - in the changelog and the `/privacy` notice when login goes live;
  - in a banner on each legacy network;
  - by `Deprecation` and `Sunset` headers on every response for a legacy network during the grace
    period, with a `Link` (`rel="deprecation"`) to what its maker can do (#1349). They start when the operator has set the end
    date. A refusal that comes before the network is looked at, such as `429 rate_limited`, has none, nor
    has the claim call, after which the date no longer holds for the network.
- No other exception is allowed without `/api/v2`.

**A breaking change means `/api/v2`**, served alongside v1 for the same 6 months.

**CI enforces it:** an OpenAPI diff (`oasdiff`) runs between the checked-in document on the base
branch and the generated one. A new error code (a value added to `ApiError.code`'s enum) is additive, as §3
says, so the check reports it as a warning, not a failure (#1465).
- A breaking change fails unless the major version is bumped.
- An additive change needs the checked-in file updated in the same PR.
- The check gates merges under the checks rule.

### 5. Read paths for launch day

The public instance runs one instance (`maxScale 1`, required for correctness). Reads must not queue
behind edits, and a fix to the engine must never leave stale numbers in a cache.

- **Model documents:**
  - `GET /gallery/{id}@{version}` is immutable: `Cache-Control: public, max-age=31536000, immutable`.
    The model itself never changes; a new version gets a new URL.
  - `GET /networks/{id}`: `private, no-cache`, plus an `ETag` of the network version and a short tag of
    the engine version, `"<version>.<8 hex>"`: the model at a version never changes, but its JSON may
    across a server upgrade, so a strong ETag must not outlive one. `If-Match` on an edit accepts it
    and reads only the version.
    `If-None-Match` answers 304, read from the op log's head without opening the network.
- **Results** (any read-only action, and `/query`) are never `immutable`, because the answer depends
  on the engine as well as on the model.
  - **`ETag` = a hash of (network or gallery version, the engine version from `/api/info`, the
    canonical arguments).** After an engine fix, every cached result fails revalidation and is
    recomputed.
  - **Gallery results:** `public, max-age=300, must-revalidate`.
  - **User networks:** `private, no-cache`.
- **GET for read-only actions:** `GET /networks/{id}/actions/{action}?args=<JSON>` (and
  `/gallery/{id}@{v}/actions/{action}?args=…`) give cacheable URLs.
  - The URL is capped at **8 KiB**: longer is **414 `uri_too_long`**, and the client uses the POST
    form.
  - The server **normalises `args` with `CanonicalJson` (RFC 8785) and answers 308** to the
    canonical URL when the client's text differs. curl users don't need to hand-write canonical JSON,
    and a CDN still sees one key per query.
  - `args` that can't be canonicalised (numbers beyond ±2^53, NaN, Infinity, lone surrogates) are
    **400 `non_canonical_args`**. The Python client ships a compatible RFC 8785 encoder, and the
    parity corpus exercises it.
  - Arguments end up in access logs. The docs say so, and evidence that matters for privacy goes in
    the POST form.
- **A server-side memo** (in-process, size-capped): `(gallery id@version, engine version, action,
  canonical args)` → result. It is warmed at start for each gallery model's default `query`.
- **Request rates** (per client key, like today's limits):
  - REST edits share the existing **`edits-per-second` / `edit-burst`** bucket with the WebSocket.
  - Reads get a new **`reads-per-second` / `read-burst`** bucket. A 304 revalidation and a memo hit
    don't count, so cached traffic is free; anything that reaches the executor does.
  - Both answer **429 `rate_limited`** with `Retry-After` and `details.retryAfterSeconds`.
  - Opening a network (`GET /networks/{id}`) and exporting it take from the same bucket (#3778), so the
    burst is 100: a class of 30 behind one address can do both at once.
  - Changing `args` to bust the cache only spends the caller's own read bucket.
- **Hook, not policy:** whether a CDN sits in front is the hosting decision. v1 guarantees the headers
  that make one safe.
- **As built (#1466):**
  - **The engine version in a result's ETag** is the core's version, which `/api/info` shows, together
    with the web server's own version, because the action layer ships in both. Either changing
    invalidates every result. A build without Maven metadata uses `dev`.
  - **The 8 KiB cap is the URL:** path plus query. `server.max-http-request-header-size` is 16 KB, so
    Tomcat's own bare 400 never comes before the 414.
  - Numbers beyond ±2^53 include every number whose magnitude reaches 2^53, such as `1e21`, since
    doubles that large are all integers and not all integers are doubles.
  - The memo holds at most `unbbayes.web.rest.memo-entries` results (1000) and `memo-bytes` of them
    (16 MiB, measured as JSON), keyed by the ETag. It never keeps a result over a sixteenth of that
    (1 MiB), so one large answer cannot take it over. Least recently used goes first. Warming it
    for gallery models waits for the gallery endpoint (#1467). So do the gallery's `Cache-Control` and
    `GET /gallery/{id}@{version}`.
  - The read bucket covers the GET and POST forms of read-only actions that reach the executor. `/query`
    and `GET /networks/{id}` keep 1.0's behaviour.

### 6. Shared parity corpus (decision 19)

A corpus that the Java, REST and Python tests all run, so the engine, the API and the client can't
drift apart.

- **Location:** `testdata/parity/`, one JSON file per case, in **`CanonicalJson` format version 1**:

  ```json
  {"id": "asia-x-yes", "network": "examples/bn/asia.net",
   "ops": [{"action": "set_evidence", "args": {"node": "X", "state": "yes"}}],
   "expect": {"action": "query", "args": {"targets": ["L", "T"]},
              "beliefs": {"L": {"yes": 0.4887}, "T": {"yes": 0.0924}}, "tolerance": 1e-4}}
  ```

- **Recording comes from the core, not REST.** A Java recorder,
  `ParityCorpusRecorder` (run by hand, not in CI), runs each case through
  `ActionRegistry.standard()` in process and writes the expected numbers. A REST-layer bug therefore
  can't be recorded as truth.
  - New or changed numbers are reviewed in the PR that adds them (`gate:tl`).
  - The ADR-001 Asia posteriors, which were checked against brute-force enumeration, are the anchor
    case.
- **Runners**, each verifying against the recorded numbers:
  - **Java:** `ParityCorpusTest` in the core, through `ActionRegistry`.
  - **REST:** a Spring test, through `/api/v1`.
  - **Python:** pytest, through the client against a server started in CI.

  A case that fails in one runner fails that runner's build.
- **Seed set:** the cases in `DesktopParityTest` (Asia, Cardio, the influence diagram), one case per
  evidence type (hard, soft, likelihood, Jeffrey), and the ADR-001 anchor.
- **Growth:** every bug fix that changes numbers adds a case. So does every gallery model, with its
  default query.

### 7. Authentication (with the web login ADR, PR #1350)

With `unbbayes.web.auth.mode=off` (the self-hosted default) nothing here applies, and v1 behaves as
described above. The endpoints and their shapes are unchanged by login. What changes is who may call
them.

**A one-time change on the public instance, not an additive one.**
- Turning login on makes some calls that answer 200 for anyone with an id answer 404 for callers
  without access. §4 forbids that for a released version.
- So **`auth.mode=on` goes live on the public instance before the first web release that ships
  `/api/v1`**. No v1 client then ever depended on the old behaviour. The login ADR's rollout orders it
  (its item 7 before this record's v1 release).
- Networks that exist at the switch become `legacy`. Their ids keep answering 200 for a grace period
  (90 days, §4), and the end date is announced.
- If v1 ships before login, turning login on later needs `/api/v2`, or a documented exception approved
  by Rommel.
- **Two-step rollout (option A for the Python client; amended 2026-12-12).** Web 1.1.0 ships `/api/v1`
  for **self-hosted and CI servers only**, where `auth.mode=off` stays the default and login never
  changes what v1 answers. The public instance keeps `/api/v1` **off** (the setting
  `unbbayes.web.api.v1.enabled=false` in `deploy/cloudrun/service.yaml`, checked by a test of the
  rendered file) until Web 1.2.0 turns `auth.mode=on` there. So no v1 client ever depends on the
  public instance's behaviour before login, the rule above holds, and no exception is needed. The
  Python client 0.1.0 only needs a local or CI server. On any server that serves v1 without login,
  v1 keeps the guards the 1.0 API has there: `list-networks` (#1332, #1342), `allow-delete` (#1261)
  and the per-client limits (#1263).

**Credentials and precedence**
- The browser uses the session cookie, with CSRF on state changes.
- Scripts use `Authorization: Bearer ubb_pat_<id>_<secret>`, a personal access token:
  - the `id` is a non-secret lookup key, and the secret is 256 bits, stored as SHA-256;
  - a token expires within 1 year;
  - tokens are created and revoked only with the session plus CSRF; a token can't create tokens.
- **If a bearer token is present, it alone authenticates.** Cookies are ignored, CSRF doesn't apply,
  and an invalid token gets 401 with no fallback to the cookie.

**Scopes**

| Scope | Allows |
|---|---|
| `read` | `GET` endpoints, read-only actions, `POST …/query`, export, `?scope=mine|shared` lists |
| `write` | everything in `read`; create, import, `POST …/actions/*`, batch, rename, delete/restore of networks the user owns |
| `mcp` | `/mcp` as the user; no REST |

**`author`**
- The server sets it, never the client: `user:<uuid>` for a signed-in caller, `rest` for an anonymous
  REST caller, and `guest:…` or `link:…` on the WebSocket.
- The prefixes `user:`, `guest:`, `link:`, `rest` and the name `admin` are **reserved**. With login on,
  the WebSocket's `?author=` parameter is ignored. With login off, a client-supplied author using a
  reserved prefix is rejected with `invalid_op`.

**`GET /api/v1/networks`**
- An anonymous caller or a guest gets the gallery list, as in §2, capped by
  `unbbayes.web.list-networks` (#1342).
- A signed-in caller can add `?scope=mine|shared`. Their default is `gallery,mine,shared`; `mine` and
  `shared` aren't affected by `list-networks`.
- `?deleted=true` adds the caller's own deleted networks, each with `deletedAt` and `restorableUntil`, after the others and
  up to `limit` more. They are left out by default, because opening one answers `410` (#3434).
- The cursor is opaque and stable over the union.
- **Caching:** the gallery-only response stays `public` with its own `ETag`. Any response with `mine`
  or `shared` is `Cache-Control: private` with `Vary: Cookie, Authorization`, and its `ETag` is never
  shared with the public list.

**Gallery: one meaning.** A gallery model is the immutable, versioned document of §2. Until those ship
(web-1.3.0), `list-networks=gallery` lists nothing (#1882 withdrew #1342's stand-in of unedited example copies). Login
doesn't add a third meaning.

**Errors and access**
- Reads and edits follow the login ADR's `Authorizer`.
- A caller who can't read a network gets **`404 unknown_network`**, so ids aren't confirmed.
- A signed-in caller without the role gets `403 forbidden_role`.
- `401 unauthenticated` carries `WWW-Authenticate: Bearer`. `401 login_required` doesn't: it's a limit,
  not a challenge.
- Rates stay `429 rate_limited` with `Retry-After`.

**The Python client** is covered in §8.

### 8. Anonymous, guest and signed-in callers (login-first)

Rommel's direction is login first, with guests on limited features. For the API, that has to keep the
Colab notebooks and "`pip install unbbayes` and try it" working with no account. The rule:
**anonymous callers may read and run the gallery; everything that stores or changes data needs a
signed-in caller.** This section and the login ADR (#1350 §4) state the same policy.

**The policy, in one table** (the Web reviewer's proposal; Rommel can adjust the rows)

| Caller | May do | Limits |
|---|---|---|
| **`auth.mode=off`** (self-hosted, jar, Docker) | **everything in v1, with no credentials, as today.** `Bearer` headers are ignored | #1263's limits only |
| **Anonymous, `auth.mode=on`** (requests that send neither a cookie nor a token: scripts, curl, notebooks) | `GET /networks` (the gallery list), `GET /gallery/{id}@{v}`, the read-only gallery actions (`GET /gallery/{id}@{v}/actions/{action}?args=…` and its `POST` form, `query` included, with the evidence carried in the request; design: these routes must store neither the evidence nor any result and must not create or change a network. They are not built yet, and the shipped `/api/v1/networks/{id}/actions/{action}` routes are not this), `/api/v1/actions` (`/api/info` is exempt from every limit, §1) | §5's **`reads-per-second` / `read-burst` bucket per client address**. A 304 or a memo hit is free, and varying `args` spends only the caller's own bucket. `429 rate_limited` with `Retry-After` |
| **Anonymous, `auth.mode=on`: not allowed** | creating or importing a network, MCP, and editing or deleting a guest or private network | **`401 login_required`** (no `WWW-Authenticate`), naming what a token unlocks. A guest or private network the caller can't read answers **`404 unknown_network`** instead, so ids aren't confirmed. **Legacy networks** follow the login ADR's `Authorizer` during the grace period: readable and editable by id, as today, until §4's announced end date |
| **Guest** (the web studio's server-set cookie; browser only) | what the studio needs for the guest's own networks | the login ADR's guest limits (#1350 §4) |
| **Token `read`**, or a signed-in session | the anonymous calls, plus the caller's own and shared networks, and `?scope=mine|shared` | a per-user read bucket |
| **Token `write`**, or a signed-in session | create, import, actions, batch, rename, delete/restore of owned networks | per-user limits from #1350 §4: 200 networks, 500 nodes, 10⁷-cell compile cap, today's creation and edit rates |

- **Anonymous REST can't create or edit.** A script has no cookie jar, so it can't hold a guest
  principal. Guests, with their cookie, exist only in the browser.
- **Per-address read limits are soft**, for the same reason as guest limits (NAT, rotation). Cache and
  memo hits cost nothing, so the bucket mostly protects the executor from cache-busting `args`.
- **REST v1 has no limits of its own.** It reads every value from the login ADR's
  `LimitsPolicy(Caller)`, the seam REST, the WebSocket and MCP share.
- A token's calls count against its user's limits, together with the user's browser sessions.

**Errors, consistent with the login ADR**
- **`401 unauthenticated`:** invalid, expired or revoked credentials. It carries
  `WWW-Authenticate: Bearer`.
- **`401 login_required`:** a guest has hit a limit that signing in lifts (count, size, import size,
  sharing), or an anonymous caller asked for something only a signed-in caller or token may do. No
  `WWW-Authenticate` header.
- **`403 forbidden_role`:** signed in, or using a token, but without the role on that network, or the
  token lacks the scope (`insufficient_scope` in the message).
- **`404 unknown_network`:** the caller can't read the network, so ids aren't confirmed.
- **`429 rate_limited`** with `Retry-After`: any rate, for every kind of caller.

**The Python client**
- **No account:** `unbbayes.gallery()` lists models, and `unbbayes.open("asia@3").query(...)` runs
  inference on them. This is the anonymous path, so the quick-start and Colab notebooks work without
  sign-in.
- **With an account:** the client looks for a token in this order, and stops at the first it finds:
  1. an explicit `unbbayes.Client(token=...)`;
  2. the `UNBBAYES_TOKEN` environment variable;
  3. **in Colab,** the notebook's Secrets panel (`google.colab.userdata.get("UNBBAYES_TOKEN")`), which
     isn't saved in the notebook file;
  4. the OS keyring, through the optional `keyring` package.
- **`unbbayes.login()`** opens the account page in a browser, where the user creates a token. It then
  asks for the token with `getpass` (never echoed). By default it keeps the token for the session
  only, and with `save=True` it stores it in the keyring. An OAuth device flow that skips the
  copy-paste can come later.
- **The client never writes a token into a notebook, a file in the working directory or a log.** The
  docs say never to paste a token into a cell that gets committed or shared. The `ubb_pat_` prefix
  lets GitHub's secret scanning catch the ones that slip through. (Whether GitHub scans for this prefix
  by default is unverified: a custom pattern or partner registration may be needed.)
- An expired or revoked token gets `401 unauthenticated`. The client says so and doesn't retry.

**Self-hosted, jar and Docker (`auth.mode=off`, the default)**
- REST stays **fully open, as today**:
  - every caller is anonymous with today's limits (#1263);
  - creating, editing and deleting work without credentials, under the owner-token rules (#1283);
  - tokens are neither needed nor accepted. A `Bearer` header is ignored, so a client configured for
    the public instance still works.
- The Python client works the same against either kind of server.

## Alternatives considered

- **Version in a header** (`Accept: application/vnd.unbbayes.v1+json`). Rejected: harder to use from
  curl and notebooks, and harder to cache by URL.
- **Python over MCP instead of REST.** Rejected for the client library: MCP is shaped around sessions
  and tools, HTTP caching and status codes don't apply to it, and failures come back inside a 200.
  It stays the agent surface.
- **REST edits as JSON Patch on the network.** Rejected: it would bypass the action layer's validation
  and invent a second vocabulary.
- **One resource per action** (`POST /nodes`, `PUT /nodes/{n}/cpt`, …). It reads more like REST, but
  it doubles the surface and drifts from the MCP names.
- **Listing every network, as today.** Rejected as v1's default: on the public instance it publishes
  everyone's work. Rommel approved the gallery-only list (2026-12-12).

## Risks

- **Freezing too early:** the action argument schemas changed often during the action-layer work.
  v1 freezes them from the first web release that ships v1, and the OpenAPI diff makes every later
  change deliberate.
- **Costly actions in public:** `evaluate`, `query_scenarios` and `junction_tree` on big networks keep
  the #1263 compile-cost caps, and the read bucket applies. The implementation issue has one test
  per costly action.
- **Stale numbers:** prevented by putting the engine version in result ETags (§5). Only model
  documents are immutable.
- **The unversioned list shows what `unbbayes.web.list-networks` says** (#1332), like v1's. The default, `all`,
  lists every network, which suits a server on your own computer. A hosted server sets `gallery`, which lists
  nothing until the curated gallery ships (#1882). With login on, it will be the caller's own and shared
  networks (#1349).

## Rollout (issues to file after the reset; sizes as in the growth plan)

**Where it ships (revision 3).** Items 1–5 ship in **Web 1.1.0** (#1463–#1467), served on self-hosted
and CI servers; the public instance keeps v1 off (§7). Web 1.2.0 adds login, personal tokens and
`auth.mode=on`, and turns v1 on for the public instance in the same release.

1. **`gate:tl`.** Size **M**. This covers:
   - `/api/v1` routing;
   - `/api/info` with versions and the filtered action list;
   - the deterministic, checked-in OpenAPI with an `oasdiff` CI check.
2. **`gate:tl`, with or before item 3.** Size **S**. The error model:
   - `ErrorCodesDocTest`;
   - the `action` and `details` fields;
   - `Retry-After`;
   - the new codes `stale_version`, `uri_too_long`, `batch_too_long`, `non_canonical_args`.
3. **`/actions/{action}`**, size **M**:
   - the batch cap;
   - the namespaced `Idempotency-Key`;
   - `If-Match` → 412;
   - `?version=` for read-only actions;
   - `GET /networks` follows the server's `list-networks` setting (#1342) in 1.1.0; the public
     instance lists the gallery only, as approved.
4. **The read path**, size **S–M**, riding the gallery work:
   - `ETag`s with the engine version;
   - 304s;
   - gallery `Cache-Control`;
   - GET `args` with 308 normalisation and 414;
   - the memo;
   - the `reads-per-second` bucket.
5. **The parity corpus**, size **S–M**: the recorder, plus the Java and REST runners. The Python
   runner comes with python-v0.1.0.

**Left for the implementation issues** (from the reviewer's second pass, not ADR decisions):
- whether `GET /networks/{id}` also takes `?version=N`, like `/query` and the read-only actions (item 3);
- Tomcat's default 8 KB request-header limit, against the 8 KiB URL cap and its 414 (item 4): align
  `server.max-http-request-header-size` with the cap, so the server's own 400 never pre-empts the 414;
- which engine version goes in the result `ETag`: the web server's, the core's or both, and where it is
  read from (item 4).

## Questions settled

- **`GET /api/v1/networks` lists only the gallery**, with every other network unlisted and reachable
  by link: approved by Rommel (2026-12-12, on #1329).
- **Gallery models are read-only**, and edits go to a copy: the [login ADR](web-login.md) agrees. A
  gallery model isn't a network, and "Open a copy" makes a new one, which is `POST /networks` with `from`.
