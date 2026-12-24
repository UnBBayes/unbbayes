# Web editor changes

What changed for people using the web editor (`web/`), one row per issue of
https://github.com/UnBBayes/unbbayes. The columns follow RELEASE.txt. The PR that closes an issue
adds its row under "Unreleased". A release puts its version and date on that heading (see
[docs/developer/web-release.md](../docs/developer/web-release.md)). Changes that only touch tests,
CI or docs are not listed.

## Unreleased

- A change that is too large to send no longer keeps the editor from saving the ones after it. The page says that it wasn't made and goes on, in English and Portuguese. Before you delete or cut so much that it can't be undone, the page asks first (#3670).
- An edit that arrives just as a busy server unloads its network waits a moment and goes to the reopened network. Before, it was refused, and the person had to make it again (#3737).
- On a phone, or in a narrow window, the editor no longer scrolls sideways. The top bar keeps the network's name and `Share`, and its new `⋯` menu has every other command with its word, in English and Portuguese (#3645).
- Influence diagrams: an option under which the evidence is impossible says **impossible** instead of an expected utility of 0, and is never marked as the best one (#3490).
- Influence diagrams: once a decision is made, the options not chosen show a dash instead of an expected utility of 0, and say which option was chosen (#3521).
- Influence diagrams: a utility that has no connection to the decision is counted. Before, it was left out, and every option could show 0 (#3491).
- Influence diagrams with several decisions: a utility is no longer left out, and a decision after another open one shows the best expected utility you can still reach with each option. These numbers can change. Options that are equally good are now all in bold (#3531).
- Influence diagrams: a decision whose expected utilities can be wrong, because evidence depends on another open decision, shows **?** instead, and the status bar says what to do. While evidence depends on an open decision, no option of it is in bold or has a bar, because its numbers answer a what-if. In a narrow window, the sentence stands above the status bar (#3528).
- Influence diagrams: P(evidence) and the probabilities of the chance nodes are right while a decision is open and evidence depends on it. Before, an observed state could show 50% (#3488).
- Saved networks (#1338): the op log and snapshots on PostgreSQL already shipped in 1.0; this adds seeded property tests for replay (a restart from a snapshot equals a full replay, for 25 random histories and four snapshot intervals) and documents the storage format (`docs/developer/web-storage.md`).
- Operators: the server now has Spring Security and a sign-in switch, `unbbayes.web.auth.mode`, `off` by default, which behaves exactly as before (no cookie, no CSRF check, no new headers). `on` keeps sessions in the database tables of Flyway migration V3 and protects cookie-authenticated state changes with a CSRF token (`__Host-XSRF-TOKEN` cookie, `X-XSRF-TOKEN` header, sent by the editor); it refuses to start without a sign-in provider, the postgres profile or `allowed-origins` (#1351).
- Operators: with `unbbayes.web.auth.mode=on` the server signs people in with Google, GitHub or any OpenID Connect provider set in its configuration. It keeps an account id, a display name and the provider's id for the person: no password, no e-mail address and no provider token (Flyway migration V4). `on` now also needs `unbbayes.web.auth.base-url` and each provider's `client-secret`. Leave it `off` on a public server for now (#1347).
- A WebSocket client may no longer pick the author names the server uses itself (`admin`, `rest`, `mcp-agent`, `anonymous`, `user:...`, `guest:...`, `link:...`): the connection is closed with 4400 (#1351, #1349).
- Operators: with `unbbayes.web.auth.mode=on` a network belongs to the account that made it, and nobody else can open, edit, rename or delete it: they get the same `404 unknown_network` as for an id that does not exist (WebSocket close codes 4401 and 4403). Creating and importing need a signed-in caller (`401 login_required`), and `GET /api/networks` lists the caller's own networks. Networks from before accounts are `legacy`: they still open and edit by their link, and only the holder of their owner token renames, deletes or restores them. Edits are logged under the account, never under a name the client sends (Flyway migration V5). With `off` nothing changes. Claiming and sharing come next, so leave it `off` on a public server (#1349).
- Operators: turning sign-in off again keeps those networks closed. They answer `404 unknown_network`, no list shows them, and their owners have them back when sign-in is on again. Networks made without accounts work as before (#2968).
- With sign-in on, the server lets a person link a second provider to their account, unlink one (never the last), change their display name and sign out everywhere (#1347). Linking and unlinking need a sign-in from the last 10 minutes.
- With sign-in on, the editor has a `Sign in` button, an account menu and an account page (`/account`), in English and Portuguese. With it off, nothing changes on the page (#1347).
- Operators: with sign-in on, a visitor can work without an account, as a guest: up to 3 networks of 50 nodes, files up to 256 KB, and each network deleted 7 days after its last edit. Past a limit the server answers `401 login_required` and says which limit it was (`guestLimit`). An account keeps up to 200 networks. Every value is a setting, and the server checks them all, see `docs/developer/web-limits.md` (Flyway migration V6, #1348).
- With sign-in on, a guest sees how long their networks are kept, on the start page and above the canvas. Past one of a guest's limits the editor says which one and offers to sign in; the refused change is taken back and the network stays as it was. Creating networks too fast shows how many seconds to wait. In English and Portuguese (#1348).
- After signing in, the editor offers to keep the networks made in this browser before: those made as a guest, and those from before accounts. The chosen ones move to the account and no longer expire. Those from before accounts start unticked, because keeping one closes its link for everyone else, and the dialog says so. It also says that afterwards only the account opens them, for people on a shared computer. In English and Portuguese (#1348, #3448).
- Operators: `unbbayes.web.auth.legacy-grace-end` is when networks from before accounts stop opening by their link. Set it when you turn sign-in on. Until then REST answers about them say so in `Deprecation` and `Sunset` headers. Afterwards only the holder of the owner token can read and claim one; 7 days later unclaimed ones are deleted, and 7 days after that removed for good. A server that starts after that date logs a warning, with the day unclaimed networks are deleted from (#1349).
- When a sign-in ends while a network is open, or the access to it is gone, the editor says so, turns read-only and stops reconnecting. Edits not sent yet are kept in the browser for that account for 30 days, and made after signing in again; an edit to something that somebody else changed since is not made, so it never replaces their work (#3376). The editor says how many edits are kept. Edits that could not be made are listed with the reason, and so are those without an answer when the access ended. In English and Portuguese (#3075).
- The Evidence panel no longer cuts off the percentages of a network that is read-only (#3075).
- Fewer networks are rebuilt from their whole edit history when they are loaded. A network with two or more parents on a node, with several findings, or with a node at the very edge of the canvas was hardly ever stored as a snapshot. Such networks now get their snapshots as they are edited; nothing was lost (#2953).
- With sign-in on, the browser that made a network before accounts can still rename it in the editor, and undo that. Other people with the link can edit it, and are not offered a rename the server would refuse (#2972).
- With sign-in on, the editor recognises its own edit when it comes back after a lost connection; it could show that edit twice for a moment (#2973).
- With sign-in on, `POST /api/v1/networks/{id}/claim` with the owner token in `X-Owner-Token` moves a network made before accounts to the signed-in caller's account. Its link then stops working for everyone else, and editors they have open are closed (#1349).
- With sign-in on, signing out closes the editors opened under that sign-in, and signing out everywhere closes them in every browser (WebSocket close code 4401). Editors of a session that expires are closed within the hour (#1349).
- With sign-in on, the owner of a network can make links that open it for anyone who has them, without an account: to view, or to edit as well, with an optional end. Revoking a link closes the editors it opened at once. For now over the API only: `/api/v1/networks/{id}/share-links` and `/api/v1/share-links/redeem` (Flyway migration V7, #1349).
- With sign-in on, a signed-in person can make personal access tokens for the REST API, on the new page `API tokens` (`/account/tokens`) in English and Portuguese. A script sends one as `Authorization: Bearer ubb_pat_...` to `/api/v1` and works on that person's networks: `read` to open, query and export them, `write` to create, change and delete them too. A token lasts 30 days, 90 days or a year, is shown once and can be revoked at any time; the server keeps only its hash (Flyway migration V8, #1352).
- With sign-in on, the account page says, before `Sign out everywhere`, that API tokens still work after it, with a link to them, in English and Portuguese (#3335).
- With sign-in on, changing the display name no longer fails now and then for somebody who is signed in on several browsers. The name was saved, but the page said that it didn't work and other browsers could keep the old one (#3646).
- With sign-in on, someone who opened a share link can join the network with their account and keeps it when the link is revoked. The owner lists the members, changes their role and removes them, which open editors follow at once. `GET /api/v1/networks` also lists the networks one joined, with the role there, and `?scope=mine` or `?scope=shared` asks for one of the two. For now over the API only: `/api/v1/networks/{id}/members` (Flyway migration V9, #1349).
- With sign-in on, `GET /api/networks?deleted=true` also lists the caller's own deleted networks that can still be restored, with the date until which that works (#3434).
- With sign-in on, the editor gets the name and the sign-in providers of a shared network's owner only for someone who is signed in. Whoever opens a share link without an account no longer gets the owner's name (#3434).
- Operators: `unbbayes.web.allow-delete=with-sign-in` keeps deleting off while sign-in is off, and turns it on together with it. The hosted copy uses it (#3434).
- With sign-in on, a banner on a network made before accounts says until when its link works. The browser that made it can claim it there, which asks first because the link then stops working for everyone else; anyone else can save a copy to their account. In the last 14 days the banner warns, and after the end date the browser that made the network can still claim it. In English and Portuguese (#1349).
- With sign-in on, a share link (`/n/<id>#s=...`) opens its network in the editor, with or without an account. A strip says who shared it, for people who are signed in, and whether you can view or edit it. `Join` adds it to your account; before that click the strip says that the owner will see your name and how you sign in. A link that no longer works has a page that says so. In English and Portuguese (#1349).
- With sign-in on, the names of private networks no longer stay on the start page after signing out: networks that you keep, claim or join leave the browser's list, and one that you opened by a link while signed in leaves it when the sign-in ends (#1349).
- With sign-in on, someone who may only view a network sees `View only` beside its name. The tools stay in place and say why they do nothing, and so does a click on a state. `Open a copy` makes a network of their own to try evidence in. When the owner changes their role, the editor says so at once, and lists edits that were not yet saved. In English and Portuguese (#1349).
- With sign-in on, the start page has tabs: `My networks`, `Shared with me` and `Gallery`. `My networks` searches all your networks by name, shares, deletes and restores them, and offers to claim those made before accounts. `Shared with me` shows whose each network is and what you may do there. Networks that a link opened are listed as `Opened in this browser`, and that list can be cleared. The account's menu leads to both. `GET /api/v1/networks` gives the owner of a network you joined, as `by` and `byProviders`. In English and Portuguese (#1349).
- With sign-in on, the editor has a `Share` button. The owner makes links to view or to edit, with or without an end date, and copies a new link while it is shown, which is only once. The dialog lists the links that work and the people who joined: revoke a link, change a role or remove somebody, each at once. A guest signs in first and comes back to it. Anybody else reads there who can share the network. In English and Portuguese (#1349).
- Open a gallery model or a file on the web: `From the gallery or a URL…`, on the start page and in the File menu, lists the gallery's 11 models with their licence and source, and takes any `https` address of a `.net`, `.net.gz`, `.dne` or `.xml` file. A model's licence and credit show before it opens, and its file is checked against the expected SHA-256. Seven models open from UnBBayes's own copy. Four come from their source, which today refuses other sites: you download the file there and the editor checks the one you pick. Files are downloaded by your browser, never by the server. `/open?gallery=<id>` links to a model. In English and Portuguese (#1800).
- Many people behind one internet connection, such as a school's, can use the editor at the same time: open editors and edits are counted for each person, and the address has higher limits of its own. An editor that finds no room says why, in English and Portuguese, and connects by itself when there is some; it used to show an empty page (#3592).
- A class behind one internet connection can start at the same time: 60 new networks by guests and 60 sign-ins in a row, then 10 a minute each, as before (`address.create-burst` and `address.sign-in-burst`, #3592).
- An editor whose computer went away without a goodbye, such as a laptop that was shut, gives back its place after about a minute (#3592).
- Operators: `unbbayes.web.limits.connections-per-client` and `edits-per-second` now count people, not addresses. New limits for an address: `connections-per-address` (60), `connections` for the whole server (180), `address.edits-per-second` (100) and `address.edit-burst` (300). `open-networks` is 150 now, so that classes don't push each other's networks out of memory. With sign-in off the server can't tell people apart, so only the limits for an address apply. The WebSocket close codes are 4429 (this person), 4430 (this address) and 4431 (the server), in place of 1008 (#3592).
- With sign-in on, a site footer links the privacy notice, the licence, the source and the user guide on every page except the editor, whose Help menu has the same links. On the first visit a bar says that UnBBayes uses only the cookies it needs to work, with examples; `OK` closes it for good, and `Cookies` shows it again. Both appear only once the operator has set the address of their own notice, `unbbayes.web.auth.privacy-notice`. In English and Portuguese (#3558).
- With sign-in on, `Esc` closes the account's dialogs also after a click on their text. After `Remove` in the `Share` dialog, the focus goes straight to `People`; for a moment it was on the page behind (#3444, #3713).
- With sign-in on, a script with an API token shares the rate of its account's browsers: `POST` and `PATCH` calls to `/api/v1` count like edits in the editor, 20 a second after a burst of 50, and answer `429 rate_limited` with `Retry-After` past it. `GET` reads are counted per account instead of per address. With sign-in off nothing changes (#3696).
- The public copy turns the REST API, `/api/v1`, on and off together with sign-in, so that API tokens work there (#3696).
- `Fit the network on screen`, and opening a network, show every card with a free edge around them, also on a phone and for large networks. The margin was missing, and the canvas couldn't zoom out far enough. Showing or hiding the evidence panel fits the network again, unless you have moved it (#3638).
- Operators: with sign-in on, `DELETE /api/account` deletes the caller's account after a recent sign-in. The name, sign-in methods, tokens, links and memberships go at once, and its networks are deleted, shared ones too. This can't be undone; the same person can sign in again and gets a new, empty account. `unbbayes.web.account.purge` (`off` by default, `list` or `delete`) says whether the row that is left, a random id and times, is removed after `unbbayes.web.account.delete.retention` (7 days). The purge of deleted networks is unchanged (#3824).

## 1.1.0 (2026-12-23)

Web 1.1.0 adds the public REST API v1 (`/api/v1`), the contract the Python client builds on, and
quiets and hardens the server. Built on released core 4.50.0 and MCP module 1.2.2, pinned to their release
commits (`web/pins.env`). Operators: the hosted copy keeps v1 off until sign-in exists (ADR #1315, #1468);
a server you run yourself has it on.

**REST API v1 (#1315, #1463 to #1467).** The same calls as before under `/api/v1/networks`, plus
`POST /api/v1/networks/{id}/actions/{action}` for every action of the action layer and `GET /api/v1/actions`
for the list. The checked-in document `web/server/api/openapi-v1.json` is the contract; CI fails on a breaking
change. Errors carry `code`, `message`, `hint` and, in v1, `action` and `details`. Reads send `ETag` and answer
`304`; edits accept `If-Match` and `Idempotency-Key`. `unbbayes.web.api.v1.enabled=false` turns v1 off.

### Features

| Issue | Summary |
|---|---|
| 1315, 1463, 1464, 1465, 1466, 1467 | The versioned REST API v1 described above, with its error model, ETags and conditional requests, and a parity corpus that runs the ALARM and Cardio cases through it. |
| 1206, 1207, 1208 | Networks with continuous nodes open read-only: the editor draws them and shows their distribution, and edits or evidence on them are refused with a clear message. |
| 1209, 1210, 1395 | Undo uses the exact inverse the server returns, for a whole batch too, so undoing deleting an arc, setting a table, changing states or deleting a node brings the network back as it was. |
| 1225 | A snapshot remembers which tables are defaults, so restoring it does not turn them into entered tables. |
| 1296 | `create_network` and `new_network` take the same names as `rename_network`. |
| 1392 | `GET /api/info` shows the commit the server was built from; the dashboard no longer shows "unknown". |
| 2180 | The container image runs natively on Apple-silicon Macs and Arm servers (`linux/amd64` and `linux/arm64`). The `platform: linux/amd64` workaround of 1.0.0 is not needed. |
| 2137 | The public copy's start page says what it counts and stores, with a link to the Privacy section of the user guide (EN and PT); copies you run yourself show no such line. |

### Bugs

| Issue | Summary |
|---|---|
| 2423 | Opening a network with continuous nodes no longer raises an alert that sends you to the desktop's Global Options; the editor shows a note that its beliefs need the desktop app, and the network still shows read-only. |
| 2162 | Going Back from the editor to the start page no longer leaves it on "Working..." with every button disabled. |
| 1343 | The gallery list reads each network's log once, not on every request. |
| 2103, 2181 | Starting the jar or the container logs no warnings you did not cause: a missing plug-in folder is an information line, the API documentation settings are explicit, and the container's "no sign-in" warning is an information line (`UNBBAYES_WEB_EXPOSURE_ACK=container`, set by the image and `compose.yaml`). |
| 2188 | The server offers the learning actions (`load_data`, `learn_network`, `fit_cpts`) only when `UNBBAYES_WEB_LEARNING=on`; off by default. |
| 2154 | `GET /api/info` reports `networkCount` and `networkLimit`, and the "server is full" answer says when deleting is off. |

Other changes in this release do not change what you see: the privacy inventory (`docs/privacy-inventory-web.yaml`, #2141), the
first-five-minutes check that records browser storage (#2142), and CI and test fixes.

## 1.0.0 (2026-12-16)

1.0.0 is 1.0.0-rc7 with no code change: the same server and editor, with the version number without "-rc7". Core 4.48.85 and MCP module 1.0.0, as in rc7.

### Features

| Issue | Summary |
|---|---|
| 967 | Soft evidence by Jeffrey's rule: give each state the probability it should end up with, instead of a weight. (This replaces the earlier row for this issue, "Inference options", which did not say what the feature is.) |

## 1.0.0-rc7 (unreleased until it is published)

rc6 plus one fix. Core 4.48.85 and MCP module 1.0.0, as in rc6.

### Bugs

| Issue | Summary |
|---|---|
| 1881 | A new, empty network no longer opens with the alert "Beliefs could not be computed: the network has no nodes". A network with no nodes has no beliefs yet, which is how every network starts, so the editor says nothing until the first node exists. |

## 1.0.0-rc6 (unreleased until it is published)

rc5 plus two fixes about who sees whose work on the hosted copy. Core 4.48.85 and MCP module 1.0.0, as in rc5. The server no longer shares an example's copy between visitors (#1879); the start page's list says what it holds (#1918).

### Bugs

| Issue | Summary |
|---|---|
| 1879 | Every visitor gets a private copy of a start-page example. Before, opening Chest clinic (or another example) gave everyone the same network until someone edited it, so strangers saw each other's evidence and edits live. `POST /api/networks/import` with `example` now always makes a new network and answers `201`, never `200`; this browser reopens its own unedited copy. Storage is bounded by the creation limit (`create-per-minute`, 10 per client per minute) and the network cap. |
| 1918 | The start page's list is named for what it holds: on a public server, where the list is only the networks this browser opened, it reads "Your recent networks (this browser)", with a note and an empty state that say another browser or device will not show them; a server that lists its networks keeps "Networks on this server". The Delete message for an unedited example copy no longer says other people may be using it. |

## 1.0.0-rc5 (unreleased until it is published)

rc4 plus the fix below. The hosted copy of rc3 and rc4 listed every visitor's unedited example copy on the start page; operators who set `UNBBAYES_WEB_LIST_NETWORKS=gallery` should upgrade. Core 4.48.85 and MCP module 1.0.0 are unchanged.

### Bugs

| Issue | Summary |
|---|---|
| 1882 | The start page no longer lists other visitors' networks: `UNBBAYES_WEB_LIST_NETWORKS=gallery` listed every visitor's unedited example copy, so anyone could open and edit a stranger's network from the list. `gallery` now lists curated gallery models, and there are none yet; your own networks still show from your browser |

## 1.0.0-rc4 (2026-12-14)

Fixes the hosted copy of rc3, where the editor could not open any network. Nothing else changes: rc4's
code is rc3's, with the same core 4.48.85 and MCP module 1.0.0.

### Bugs

| Issue | Summary |
|---|---|
| 1866 | The editor opens networks again on the hosted copy: behind a proxy that ends TLS (Cloud Run) the live channel was refused (403) and the page stayed on "Connecting…". The hosted copy now lists its own origin in `unbbayes.web.allowed-origins` (`UNBBAYES_WEB_ALLOWED_ORIGINS`); another site's page is still refused. The release smoke test now opens the live channel too. |

## 1.0.0-rc3 (2026-12-14)

Same code as the rc2 that was tagged but never built (its release build stopped at a tag guard that only
accepted commits of main, #1389), so the tag `web-v1.0.0-rc2` has no release; rc3 is the first published
candidate. The release workflow now also accepts commits of a `release/web-*` branch.

A security release candidate. The public server listed every network (#1332); a server now lists only
its gallery on request. Operators of public servers: read the
[security note](https://unbbayes.org/unbbayes/project/security-web-network-list/).

**Released core and MCP module.** This release is built on released versions only: core **4.48.85** and the MCP module **1.0.0**, each built from its release tag (pinned to its commit in `web/pins.env`), not from this repository's `main`. `GET /api/info` shows `coreVersion` 4.48.85. One swap: core 4.48.85's pom names a JPF snapshot (`net.sf.jpf:jpf:1.5-SNAPSHOT`), so this branch excludes it and uses the identical released copy (`org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1`, the same file, see #1485). The build fails on any SNAPSHOT (versioning.md section 8).

**Visit counting.** The hosted copy, web.unbbayes.org, counts page loads with GoatCounter: no cookies, only a
fixed page name, never a network's id, name or content. It is off unless a server sets
`unbbayes.web.analytics.goatcounter`; your own computer sends nothing. To turn it off on a deployment, clear
the variable (`UNBBAYES_WEB_ANALYTICS_GOATCOUNTER`) and redeploy (#1398).

### Features

| Issue | Summary |
|---|---|
| 851 | AI assistants (ChatGPT, Claude) can use a server over MCP at `/mcp`, with a bearer token; the server limits how fast they create networks. |
| 1398 | The hosted public copy counts visits with GoatCounter (cookie-free, aggregate): one count per page load, with a fixed path, and never a network's id, name or content. Off everywhere else unless a server sets `unbbayes.web.analytics.goatcounter`. |

### Bugs

| Issue | Summary |
|---|---|
| 1332 | **Security.** The public server listed every network, so anyone could find and open anyone's model. A server can now list only the gallery (example copies nobody edited) or nothing: set `unbbayes.web.list-networks` (`UNBBAYES_WEB_LIST_NETWORKS`) to `gallery` on a hosted server. Your own computer keeps the full list (`all`). The start page lists the networks your browser opened. A network still opens by its link. |

## 1.0.0-rc1 (2026-12-11)

### Features

| Issue | Summary |
|---|---|
| 747, 755 | The service: networks are edited through a REST API and live over a WebSocket, so every open editor sees each change. |
| 825 | Runs on your own computer with `docker compose up` (with PostgreSQL), or as one jar. |
| 782, 795 | The editor in the browser: the network canvas with belief bars, opened at `/?network=<id>`. |
| 798, 900 | Evidence: click a state to observe it, Alt-click to rule it out; the evidence panel lists every node's beliefs and P(evidence). |
| 797, 901 | The node inspector: name, description, states (add, remove, reorder) and the probability table in the desktop's orientation, with Uniform, Normalize and Zeros → uniform. |
| 800 | Import .net, .dne and XMLBIF files; export .net and XMLBIF. |
| 897, 898, 899 | The desktop's look: its palette in light and dark themes, an app shell with a tool rail and status bar, and node cards like the desktop's. |
| 902 | Undo and redo of every edit (⌘Z / Ctrl+Z, ⇧⌘Z / Ctrl+Y). |
| 790, 903 | Auto layout in one click (L). |
| 904 | A home page: new network, open a file, examples, and the networks on this server. |
| 905 | Command palette (⌘K / Ctrl+K) to find nodes and run commands, the desktop's shortcuts, and a shortcuts list (?). |
| 906 | Soft (likelihood) evidence from a dialog. |
| 907 | Analysis panel: evidence impact, d-separation and a network check. |
| 908 | Influence diagrams: decision and utility nodes, and the expected utility of each decision. |
| 909 | Copy, cut and paste nodes, and export the network as an SVG or PNG image. |
| 958 | Print the network and the probability tables. |
| 960 | Large networks (hundreds of nodes) open fast and stay connected. |
| 961 | Import and export more file formats: .net.gz, XMLBIF and .dne. |
| 962 | Save and load evidence as a file, and run a CSV of scenarios with each row's results downloadable as CSV. |
| 963 | The evidence panel can list nodes in graph order, alphabetically, evidence first, or in the file's order. |
| 964 | Align and distribute selected nodes, give nodes colours, and set node width. |
| 965 | The compilation log and the junction tree view. |
| 966 | Conditional likelihood evidence (a finding that depends on another node's state). |
| 967 | Inference options. |
| 968 | Evaluation of a network against data: PCC, mutual information and cost. |
| 969 | Node folders (the desktop's hierarchy) to group nodes. |
| 970 | Explanation nodes and explanation phrases. |
| 990 | The editor shows the web and core versions. |
| 1260 | Opening a start-page example again reopens its copy nobody has edited, instead of adding another network to the list. |
| 1261, 1283 | Delete a network from the start page. Only the browser that made it can delete it, a deleted network can be restored for a while, and an example's unedited copy, which other people may have open, can't be deleted. |
| 1262 | Rename a network in place: click its name in the top bar, or press F2. One rename is one undo step. |
| 1263 | Safety limits for a server without logins: a cap on networks, rate limits on creating and deleting them, caps on file size, storage and compile cost, and a refusal to listen on a public address unless you say so. |
| 1264 | Every icon button has a tooltip, on hover and on keyboard focus, with its shortcut where it has one. |
| 952, 1269 | The UnBBayes mark, the site's, in the top bar, on the start page and as the browser tab's icon, sharp at any size and in both themes. |

### Bugs

| Issue | Summary |
|---|---|
| 992 | After you remove an arc, a conditional finding that no longer makes sense is dropped, instead of making every query fail until you clear it. |
| 995 | Setting an explanation phrase no longer moves it to another node whose description happens to match the phrase's name. |
| 1256 | Once a network is open you can get back to the start page (the logo and name), and the File menu has New network and Open a file. |
| 1257 | A network opens with its cards apart: positions saved by the desktop are spread, in the view only, so the larger cards no longer stack (Sprinkler showed four cards on top of each other). Nothing is saved until you move a node. The Sprinkler example's "Springler" node is now "Sprinkler", and the example has a title. |
