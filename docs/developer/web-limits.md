# Safety limits of the web server

There is no sign-in. Run it on your own computer, or on a private network you trust; the jar and the
compose file listen on `127.0.0.1` only. The exception is the public copy (**Try it online** in the
[user guide](../user-guide/web-editor.md)), which runs with `allow-remote`, deleting turned off and
these limits. Anyone who can reach a server can read, change and delete every network, so the server also protects itself from
one client using it up: every limit below is a property, with the default shown, and `0` or less is
refused at start. Set them in `application.properties`, as `--unbbayes.web.limits.<name>=<value>`, or
as the environment variable (`UNBBAYES_WEB_LIMITS_NETWORKS=100`). The server logs the active limits
when it starts.

| Property (`unbbayes.web.limits.`) | Default | When it is exceeded |
|---|---|---|
| `networks` | 200 | create or import is refused: `507`, code `network_limit`, hint to delete some networks. A deleted network still counts until the purge removes it, `unbbayes.web.delete.retention` later (7 days by default, #1283) |
| `create-per-minute` | 10 | per client, for create and import (and, separately, for delete, #1261): `429` with `Retry-After`, code `rate_limited`; enforced in `NetworkService.create(client)`, so it holds however the URL is spelled |
| `edits-per-second` / `edit-burst` | 20 / 50 | per client, over the WebSocket: the answer is `busy` with code `rate_limited` and `retryAfterMs` |
| `connections-per-client` | 10 | the connection is closed (1008) with the reason |
| `ops-per-network` | 20 000 | the edit is refused: `507`, code `op_limit`, hint to export and import as a new network |
| `storage-bytes` | 1 073 741 824 | create and edits are refused: `507`, code `storage_limit` (the size is the text of every logged op) |
| `body-bytes` | 1 048 576 | a REST body or WebSocket message over it: `413`, code `too_large`. An upload keeps its own limit, 5 MB |
| `compile-cells` | 10 000 000 | compile is refused before it allocates anything, with the largest clique named (see below) |
| `open-networks` / `idle-minutes` | 50 / 30 | transparent: the least recently used network is unloaded, and so is one idle for that long; the next use reloads it from its log |

Errors keep the `{code, message, hint}` body.

**Deleting.** Only whoever holds a network's owner token can delete or restore it. Creating or
importing the network returns that token once, and the web client keeps it in the browser's
`localStorage` (#1283). If the token is lost, for example because the browser's site data was
cleared, the network can't be deleted any more. Only the operator can then delete it, with
`unbbayes.web.admin-token`. Until then, it keeps counting against `networks` and `storage-bytes`.
A restore that comes after the purge has listed a network keeps it: the purge checks that the
network is still deleted in the same step that removes it (#1286).

**Listing.** With no sign-in a network is as private as its id, and the list (`GET /api/networks`, the
start page's "Networks on this server", MCP's `resources/list`) shows ids. `unbbayes.web.list-networks`
chooses what it shows: `all` (the default, for your own computer or a private network), `gallery`
(curated gallery models only, and there are none yet: from Web 1.0.0-rc5; on rc3 and rc4 `gallery` listed
visitors' unedited example copies, so set `none` there, see the
[security note](../project/security-web-network-list.md)) or `none`; a value it doesn't know lists none. A public
instance sets `gallery`: every other network is still reachable by its id, so anyone with a link can
open it, but no one can find it. The start page then lists the networks this browser opened, from
its local storage (#1332).

**Who is a client.** The remote address of the connection. Behind a reverse proxy set
`unbbayes.web.trust-proxy=true` and the **last** address of `X-Forwarded-For` is used instead: the
proxy appends the address it saw, while everything to its left is text the client sent and could
forge to get a fresh rate-limit bucket per request. This assumes exactly one trusted proxy in front
(Cloud Run's front end, or one nginx). Never set it when clients can reach the server directly,
since they could then choose their own address.

**Compile cost.** Before compiling, the core estimates the junction tree: it marries the parents,
eliminates the node with the smallest clique first and adds up the cells of the cliques
(`unbbayes.actions.CompileCost`). The estimate is an upper bound, so a network just under the limit
may be refused, and one that is far under never is. After compiling, the exact total is checked
against the same limit. The error names the largest clique: reduce the parents of its nodes, or their
states.

**Exposure.** The server listens on `127.0.0.1` and refuses to start on another address unless
`unbbayes.web.allow-remote=true`. The Docker image sets that inside the container, and `compose.yaml`
publishes the port on `127.0.0.1` only. The image and `compose.yaml` also set
`UNBBAYES_WEB_EXPOSURE_ACK=container`, so the start-up warning "Listening on 0.0.0.0 with no sign-in" is an
info line there; any other start with `allow-remote` keeps the warning. Change the published address only
on a private network you trust, and set the acknowledgement to empty then.
