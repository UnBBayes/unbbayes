# Safety limits of the web server

Without sign-in (the default), run it on your own computer, or on a private network you trust; the jar and the
compose file listen on `127.0.0.1` only. The exception is the public copy (**Try it online** in the
[user guide](../user-guide/web-editor.md)), which runs with `allow-remote`, deleting turned off until it has sign-in and
these limits. Anyone who can reach a server can read, change and delete every network, so the server also protects itself from
one client using it up: every limit below is a property, with the default shown, and `0` or less is
refused at start. Set them in `application.properties`, as `--unbbayes.web.limits.<name>=<value>`, or
as the environment variable (`UNBBAYES_WEB_LIMITS_NETWORKS=100`). The server logs the active limits
when it starts.

| Property (`unbbayes.web.limits.`) | Default | When it is exceeded |
|---|---|---|
| `networks` | 200 | create or import is refused: `507`, code `network_limit`, hint to delete some networks. A deleted network still counts until the purge removes it, `unbbayes.web.delete.retention` later (7 days by default, #1283) |
| `create-per-minute` | 10 | per account, and per address for everybody there without one, for create and import (and, separately, per address for delete, #1261): `429` with `Retry-After`, code `rate_limited`; enforced in `NetworkService.create(client)`, so it holds however the URL is spelled |
| `address.create-burst` | 60 | how many networks people without an account behind one address can make or import in a row, so that a class gets in at once; then `create-per-minute` applies to them together (from Web 1.2.0) |
| `edits-per-second` / `edit-burst` | 20 / 50 | per person, over the WebSocket: the answer is `busy` with code `rate_limited` and `retryAfterMs`. The editor sends the edit again by itself. With sign-in on, a call to the REST API that edits, renames, queries or runs an action with `POST` takes from the same rate, and gets `429` with `Retry-After` (from Web 1.2.0). A batch counts as one |
| `reads-per-second` / `read-burst` | 20 / 100 | per account, and else per address, for the `GET` calls that reach a network: opening it, exporting it and the read actions, all from the same allowance. Past it: `429` with `Retry-After`, code `rate_limited`. An answer of `304` is free, and so is a remembered result of a read action. 100 in a row lets a class of 30 behind one address open and export at once (from Web 1.3.0; before, opening and exporting had no limit) |
| `address.edits-per-second` / `address.edit-burst` | 100 / 300 | the same answer, for all the people without an account behind one address together (from Web 1.2.0) |
| `connections-per-client` | 10 | open editors per person: the connection is closed (4429) with the reason |
| `connections-per-address` | 60 | open editors of all the people behind one address together, with or without an account: closed with 4430 (from Web 1.2.0) |
| `connections` | 180 | open editors on the whole server: closed with 4431 (from Web 1.2.0). If its host limits how many requests come in at once, keep this below that number, because each open editor is one of them; pages then still load when there is no room for another editor |
| `ops-per-network` | 20 000 | the edit is refused: `507`, code `op_limit`, hint to export and import as a new network |
| `storage-bytes` | 1 073 741 824 | create and edits are refused: `507`, code `storage_limit` (the size is the text of every logged op) |
| `body-bytes` | 1 048 576 | a REST body or WebSocket message over it: `413`, code `too_large`. An upload keeps its own limit, 5 MB |
| `compile-cells` | 10 000 000 | compile is refused before it allocates anything, with the largest clique named (see below) |
| `open-networks` / `idle-minutes` | 150 / 30 | transparent: the least recently used network is unloaded, and so is one idle for that long; the next use reloads it from its log |

Errors keep the `{code, message, hint}` body.

## Guests and accounts, with sign-in on

With `unbbayes.web.auth.mode=on` (#1348, [the design](../design/web-login.md)) a visitor can work without an account,
as a guest, within smaller limits. Each one is a property too, checked by the server and not only by the page. The limits above still hold for everybody. With sign-in off none of these apply.

| Property (`unbbayes.web.limits.`) | Default | When a guest exceeds it |
|---|---|---|
| `guest.networks` | 3 | create, import or restore: `401 login_required`, `guestLimit: networks`. Deleted networks don't count |
| `guest.nodes` | 50 | adding or importing more nodes: `login_required`, `guestLimit: nodes`. Nothing changes in the network |
| `guest.compile-cells` | 1 000 000 | compiling or querying: `login_required`, `guestLimit: compile` |
| `guest.import-bytes` | 262 144 | importing: `login_required`, `guestLimit: import` |
| `guest.create-per-minute` | 3 | `429 rate_limited` with `Retry-After`, as for everybody |
| `guest.edits-per-second` / `guest.edit-burst` | 5 / 20 | `busy` with `rate_limited` and `retryAfterMs`, as for everybody |
| `guest.kept-for` | `P7D` (7 days) | a guest's network is deleted this long after its last edit or restore (checked once an hour). It can be restored until the purge, `unbbayes.web.delete.retention` later |
| `user.networks` | 200 | an account that has this many: `507 network_limit` |
| `sign-ins-per-minute` / `address.sign-in-burst` | 10 / 60 | sign-ins started per address: 60 in a row, so that a class gets in at once, then 10 a minute. Past it: back to the page with "Too many sign-ins", or `429` with `Retry-After` for a script |

`guestLimit` is in `details` over REST, and in `error` over the WebSocket. An account otherwise has the server's own limits:
`unbbayes.web.max-nodes`, `compile-cells` and the upload size.

**Rates.** An account has the create and edit rates of the first table for itself, wherever it signs in, so a classroom
behind one address doesn't share them. A guest has the guest's rates, and also shares the rates of their address: 60
new networks in a row and then 10 a minute, and the higher edit rate for an address ([who is a person](#more-about-the-limits)).

**Who is a guest.** A visitor becomes one with the first network they create or import in the editor, not by looking
around. The server then sets the cookie `__Host-ubb_guest`, which the page's scripts can't read, and keeps only its
SHA-256, on the networks the guest makes. Nobody else can open those networks, not even with their address. The limits are soft: a private window or
cleared cookies make a new guest, and the limits per address are what holds then.

**Share links.** A network can have 20 links that work at a time; one more answers `400 not_allowed`. One address can open
100 links in a row and then 5 a second (`429 rate_limited`), so that a whole class can open the same link at once. Whoever
opens a link without signing in gets the cookie `__Host-ubb_grant`, which lasts as long as the link and at most 90 days;
opening the link again starts the 90 days again. One link can be open in 1000 browsers; the next one gets `400 not_allowed`,
and needs a new link. A guest's limits don't apply on a network somebody shared with them.

**Members.** A network can have 200 members, the accounts that opened a share link and joined; one more answers `400
not_allowed`, and the link still opens the network for them.

**API tokens.** An account can have 20 that work at a time (`409 too_many_tokens`), each for a year at most. What a script does with one
counts towards the account's own rates and its 200 networks, together with its browsers.

**Deleted accounts.** Deleting an account takes the name, the sign-in methods, tokens, links and memberships at once, and deletes its
networks, which are removed for good `unbbayes.web.delete.retention` later. A row with a random id and times is left. What happens to it is
`unbbayes.web.account.purge`: `off` (the default) keeps it, `list` writes to the log once an hour how many are due, and `delete` removes
it `unbbayes.web.account.delete.retention` (`P7D`) after the account was deleted, once its networks are gone. Try `list` first.
The server says at each start if it isn't `delete`.

**How long the guest cookie lasts.** `unbbayes.web.auth.guest-cookie-lifetime`, 90 days (`P90D`) from the last time the editor
was used. It must be longer than `guest.kept-for` and `unbbayes.web.delete.retention` together, so that no guest loses the key to a
network that still exists. The server refuses to start otherwise. With homework on, it must also be longer than a homework copy can
last (88 days with the default `delete.retention`).

**What needs an account:** more than the limits above, everything under `/api/v1` except what anonymous callers may
read, sharing a network, and, when they come, tokens. A script with no cookies gets `401 login_required` when it creates a
network, because it could not come back to it.

## Networks made before accounts

Networks that exist when a server turns sign-in on belong to no account (#1349). Anyone with the link can still open and
edit them for a grace period of 90 days, and nobody loses one during it.

**If you made one:** open it in the browser that made it, sign in and choose `Claim it` in the banner above the canvas. Over
the API, claim it with its owner token (`POST /api/v1/networks/{id}/claim`, the token in `X-Owner-Token`). It is then yours
alone, and its link stops working for others. If you only have the link, sign in and choose `Save a copy to my account`
before the end date. The copy has no evidence.

**When it ends.** Over REST, every answer about such a network says so, except to the claim call itself: `Sunset` has the moment its link stops working,
and `Deprecation` when the grace period began. After it:

| | |
|---|---|
| from the end date | the link answers `404 unknown_network`. Whoever sends the owner token can still read the network and claim it |
| 7 days later (`guest.kept-for`) | an unclaimed network is deleted, unless it was edited or restored in those days. Claiming it with the owner token still brings it back |
| 7 days after that (`unbbayes.web.delete.retention`) | it is removed for good |

**If you run the server:** set `unbbayes.web.auth.legacy-grace-end` when you turn sign-in on, to a date and time with its offset, for example
`2030-01-31T12:00:00Z`. Check the year: with a date in the past the links stop at once, and the server warns in
its log at each start, with the date from which unclaimed networks are deleted. Moving the date later opens the links
again, but not those of networks already deleted: [how to bring them back](web-hosting.md#turning-sign-in-on-check-the-end-date). Without a date the links work for ever, and the server's log says so at each start. With sign-in off the setting does nothing.

## More about the limits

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

**Who is a person (#3592).** For open editors and edits, a school's or a company's many people behind one address are
counted one by one, and the address has higher limits of its own:

| Who edits | Counted by |
|---|---|
| Somebody signed in | their account, on all their devices together. Their edits don't count for the address, their open editors do |
| A guest | the browser's guest cookie, with the guest's edit rate |
| Whoever opened a share link without signing in | the browser's own cookie, not the link: thirty people with one link are thirty people |
| Anybody else, and everybody with sign-in off | nothing of their own, so only the address and its limits |

An editor that finds no room says why, and connects by itself when there is some. The server asks every open editor
each 20 seconds whether it is still there (`unbbayes.web.ws-ping-ms`), and gives back the place of one that hasn't
answered for a minute, such as a laptop that was shut.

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

## What fits on the public copy

Measured on 29 December 2026 (#3892, #1339) with `tools/web/load_trial.py` on a developer's computer, never on the public
copy: the server of `main` (1.3.0 in development) and PostgreSQL 17 in Docker, the server with **1 GiB, 1 processor and
the limits of the public copy**, sign-in off. A processor of the public copy is slower than the one used here, so read the
times as the best case. Memory is the server's container, sampled about every two seconds.

```bash
python3 tools/web/load_trial.py --jar web/server/target/unbbayes-web-server-*.jar \
    --models asia,child,insurance,hailfinder,large
```

`large` is a made-up network near the most a guest may import: 40 nodes of 8 states, each with the two before it. The tables below leave out what
wasn't measured or adds nothing: Child was only measured for the size of a copy, and Hailfinder only as a model that a class
opens.

**A class that opens one model.** 40 people behind one address, all at the same moment, each getting a copy made from the
model's file and opening it. Nobody was refused.

| Model | Seconds until the probabilities show (the slowest) | Most memory |
|---|---|---|
| Asia, 8 nodes | 0.7 | 285 MiB |
| Insurance, 27 nodes | 1.8 | 347 MiB |
| Hailfinder, 56 nodes | 2.2 | 352 MiB |
| `large` | 6.9 | 467 MiB |

**Open editors**, each on a copy of its own: the server stopped at its limit of 180 and kept running, with 311 MiB
(Asia), 552 MiB (Insurance) and 514 MiB (`large`). On this server the limit of 180 is reached before the memory is.

**One copy**, after 20 moves of a node (40 copies of each model):

| Model | Counted by `storage-bytes` | Growth of the database's tables | 1,500 copies, counted |
|---|---|---|---|
| Asia | 13 KB | 17 KB | 19 MB |
| Child, 20 nodes | 23 KB | 20 KB | 34 MB |
| Insurance | 38 KB | 23 KB | 57 MB |
| `large` | 183 KB | 22 KB | 275 MB |

The database compresses long texts, so `large`, whose table is one number repeated, says little about it there: the
counted bytes are the ones the limit goes by. A move is a small edit. An edit of a table is logged with the whole table, so
a student who works on a large table adds far more than this.

### The share of homework

Decided from these numbers (the Uber TL, [#3892](https://github.com/UnBBayes/unbbayes/issues/3892)), for part 1 of
[homework](../design/web-homework.md). None of it is in the server yet.

| What | The server's limit, public copy | Homework may take | Left for everybody else |
|---|---|---|---|
| Networks | 3,000 | a half, 1,500 | 1,500 |
| Counted storage | 400 MB | a half, 200 MB | 200 MB |
| Open editors | 180 | two thirds, 120 | 60, a class in one address |

A half and two thirds, not numbers of their own, so that the shares also fit a server with other limits (200 networks
by default). 120 editors are two classes of 45 working at the same time, with 30 to spare. With copies like
the real models above, the 1,500 networks run out long before the 200 MB; with copies like `large`, the 200 MB run out
first, at about 1,100 copies. So both are needed.

**What a full share refuses.**

- **Networks or storage:** only the start of a new copy, with *There is no room for another copy right now.* It never
  refuses opening a copy that exists, an edit in it, or *Restore*: for those only the server's own limits count, as for
  every network. So nobody loses work because other classes are large.
- **Open editors:** only another homework editor, a student's or a teacher's, as the server's own limit on open editors
  does. Edits that the server doesn't have yet stay in the open tab.

So copies that exist can still grow past the 200 MB: these measurements have small edits only, and an edit of a large
table counts with the whole table.
