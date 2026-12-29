# Web editor changes

What changed for people using the web editor (`web/`), one row per issue of
https://github.com/UnBBayes/unbbayes. The columns follow RELEASE.txt. The PR that closes an issue
adds its row under "Unreleased". A release puts its version and date on that heading (see
[docs/developer/web-release.md](../docs/developer/web-release.md)). Changes that only touch tests,
CI or docs are not listed.

## 1.3.0 (2026-12-29)

Web 1.3.0 adds class mode: the owner of a shared network can let everybody else only watch. It also keeps your last changes
through a reload or a lost connection, puts the network first on a phone, and corrects numbers in influence diagrams and soft
evidence. It repairs the [known limits of 1.2.0](https://unbbayes.org/unbbayes/user-guide/web-editor/#known-limits-of-120).

Built on the released core 4.54.2 and MCP module 1.3.0, pinned to their release commits (`web/pins.env`).

**Operators:** the update runs the database migration V10, so make a backup first. Back on 1.2.0, class mode doesn't count:
a network that had it switched on lets its editors change it again. Edits that a browser still holds wait there, for 30 days
at most, and are made when 1.3.0 is back.

**Known limits:** deleting an account deletes its shared networks too; they can't be handed over to somebody else yet (#3825).
Somebody who loses the account at Google or GitHub, and has linked no second one, can't get back into theirs. On a phone, a tap on a
node's name sets evidence instead of choosing the node (#4492), and the message after signing in covers buttons (#3980). The first node
of an empty network makes the view zoom in (#3783). *Undo* after a deleted node is back can stop with a message that somebody else
changed it (#4527). In an influence diagram, ruling out every option of a decision but one says that you decided it (#4538).
API tokens work on `/api/v1` only, so a server that has the REST API off can't use them.
[What helps](https://unbbayes.org/unbbayes/user-guide/web-editor/#known-limits-of-130).

### Bugs

| Issue | Summary |
|---|---|
| 3778 | Opening and exporting a network through the REST API now have a rate limit, the same as the other reads: 20 a second after 100 in a row, per account or else per address. Past it: `429` with `Retry-After`. |
| 4185 | Netica files: evidence saved in the file is entered when the file is opened, so the answers count it, and a message names its nodes. Evidence that is impossible is left out, with a message. Networks opened before this version stay as they are. Needs Core 4.54.0. |
| 4185 | What the reader says about a file is shown when it is opened, in English or Portuguese, for example that a node has no probability table. The page used to drop these messages. |
| 3494 | Soft evidence by target probabilities (Jeffrey's rule) on several nodes: each node ends on the numbers you gave. Before, they could end far from them, so these answers change. If no probabilities fit all the numbers, a message names them. |
| 3886 | Soft evidence on a large network: if it can't be calculated in 20 seconds, the server stops, keeps your evidence as it was and says so. Other people's changes to the network no longer wait behind it. |
| 3488 | Influence diagrams: P(evidence) and the probabilities of the chance nodes were wrong while a decision was open and evidence depended on it; an observed state could show 50%. They are right now, so these numbers can change from 1.2.0. |
| 3491 | Influence diagrams: a utility that has no connection to the decision is counted. It was left out, and every option could show 0. |
| 3490 | Influence diagrams: an option under which the evidence is impossible says **impossible** instead of an expected utility of 0, and is never marked as the best one. |
| 3531 | Influence diagrams with several decisions: no utility is left out any more, and a decision after another open one shows the best expected utility you can still reach with each option. Options that are equally good are all in bold. These numbers can change from 1.2.0. |
| 3528 | Influence diagrams: a decision whose expected utilities can be wrong, because evidence depends on another open decision, shows **?** instead, and the status bar says what to do. |
| 3675 | Influence diagrams: evidence that rules out one option of a decision leaves the others open. It was refused as too improbable. |
| 3803 | Evaluation: a target state that can't happen no longer counts as never recognized, so the PCC is higher for such a target. The exact method now answers for it; it used to fail. |
| 3809 | Your last changes are no longer lost when you reload or leave the page before the server has them: they stay in the browser, for 30 days at most, and are made when you open the network there again. This also works without an account. After 2 seconds the status bar says that a change isn't saved yet, and the browser asks before you leave. |
| 3809 | A large network also opens over a slow connection, at the first attempt, and the changes that others make while it loads are there afterwards. The page used to connect again and again without getting further. |
| 3809 | A connection that hangs is noticed. After at most a minute the page connects again by itself, and at once when the computer is online again, and sends the changes that waited. It used to say *Connected* and wait. When the Wi-Fi of a whole class fails, every page gets its own place back, also when no other is free. |
| 3791 | An *Undo* that the server refuses as too large is told as an *Undo*, also when you edit right after it. *Undo* then offers that edit and nothing older. Before, the notice spoke of a change, and *Undo* could skip to an older step. |
| 4038 | Nodes moved with the arrow keys are saved, and other people see them in their new place. Presses in a row are one step in undo. A drag that ends because a second finger touches the screen is saved too. Before, such moves were lost at the next change or reload. The nodes also no longer flicker after each change of the network. |
| 4378 | The canvas no longer goes on scrolling by itself after a drag at its edge that a second finger ended, or whose node somebody else deleted meanwhile. |
| 3742 | In a network with continuous nodes, an edit that such a node doesn't allow, such as deleting it or one of its parents, is no longer sent: the page says why, in English or Portuguese, and nothing leaves the canvas. An edit that the server refuses no longer empties **Undo** and **Redo**. When **Undo** brings back a deleted node, its colour, explanation and finding come back too. |
| 3777 | In Portuguese, **Salvar evidências** in the evidence panel is no longer cut at the panel's edge: it stands below **Carregar evidências…** where the two don't fit side by side. |
| 3848 | A tab that was offline while you deleted your account in the same browser says, when it is back, that the account was deleted and how many changes weren't saved, and keeps none. It used to promise to keep them until you sign in with the same account, which is gone. |
| 3609 | Influence diagrams: once you have made a decision, the option you chose is no longer marked as the best one, on its card or in the evidence panel. It was, also when another option had a higher expected utility. It still shows its expected utility and that it is observed. |

### Features

| Issue | Summary |
|---|---|
| 3892 | On web.unbbayes.org you must be at least 17 to make an account; it was 16. The sign-in dialog, the terms of use and the privacy notice say so. Accounts that exist already stay. |
| 3034 | The belief bars have one colour, with the most likely state in blue, so that green means only that you observed something. Uncertain evidence has a dashed green outline and *≈ soft evidence*. In *Evidence impact*, rises and falls are both in the normal text colour, told apart by their sign. |
| 3888 | Class mode: the owner of a shared network can let everybody else only watch, with a switch in **Share**. Nobody loses a link or a role: when it is switched off, everybody can do again what they could before. |
| 4039 | A deleted account is confirmed at the top of the start page, in colour, until you close the message. And no message lies over an open window any more: what went wrong shows in the window, and the rest waits until you close it. After signing in, *Keep the networks you made here?* says who signed in, and *Link copied* stands in the **Share** window. |
| 4042 | **Browse the gallery** on the start page is always there and opens the *Gallery* tab, which is now the second one and says how many models it has. Below the models, a line leads to nine more. **From a URL…** has a place of its own below the cards. |
| 3658 | On a phone, or in any window narrower than 600 pixels, the evidence panel starts closed, so you see the network first. Opening or closing it there isn't remembered: your choice on a wide screen stays. |
| 3745 | On a phone, choosing a node no longer hides the network. The node's panel, the evidence panel and the analysis open under the network, or beside it on a phone held sideways and on a tablet, one at a time, and the chosen node stays in sight. The others wait and come back as you left them, with what you typed. The node's panel has a **Close** button there. In a window of any width, what you typed in a node's panel is still there after a look at the analysis, the analysis panel no longer makes the page wider than the window, and a button of the tool rail that is on stays blue under the pointer. |

## 1.2.0 (2026-12-25)

Web 1.2.0 adds accounts: people sign in with Google, GitHub or another OpenID Connect provider, and their networks are
private until they share them. Guests can still work without an account, with limits. Sign-in is off by default, and with it off a
server works as before. The user guide's
[Guests and accounts](https://unbbayes.org/unbbayes/user-guide/web-editor/#guests-and-accounts) shows what people see.

**Operators:** the update runs the database migrations V3 to V9, with sign-in off too, so make a backup first. How to turn sign-in on is in
[Sign-in on your own server](https://unbbayes.org/unbbayes/developer/web-hosting/#sign-in-on-your-own-server).

**Known limits:** deleting an account deletes its shared networks too; they can't be handed over to somebody else yet (#3825). Somebody who loses the account at Google or GitHub, and has
linked no second one, can't get back into theirs. API tokens work on `/api/v1` only, so a server that has the REST API off
can't use them.

**Known limits of influence diagrams, new probabilities and Evaluation.** Web 1.1.0 has them too, and the next Web release on Core 4.53.0 is planned to repair them:
[what they are, and what helps](https://unbbayes.org/unbbayes/user-guide/web-editor/#known-limits-of-120).

Built on the released core 4.52.1 and MCP module 1.3.0, pinned to their release commits (`web/pins.env`).

### Features

| Issue | Summary |
|---|---|
| 1347, 1351 | Sign in with Google, GitHub or any OpenID Connect provider (`unbbayes.web.auth.mode=on`). The server keeps an account id, a display name and the provider's id: no password, no e-mail address and no provider token. An account page links a second provider, changes the name and signs out everywhere. |
| 1348, 3448 | Work as a guest, without an account: up to 3 networks of 50 nodes, files up to 256 KB, each network deleted 7 days after its last edit. The editor says which limit was met. After signing in it offers to keep the networks made in this browser before. |
| 1349 | A network belongs to the account that made it, and nobody else can open it. The owner shares it with links to view or to edit, with or without an end date, and sees, changes or removes the people who joined. |
| 1349, 3434 | The start page has the tabs `My networks`, `Shared with me` and `Gallery`. Deleted networks can be restored there. |
| 1349, 2972 | Networks from before accounts still open by their link until the date the operator sets (`unbbayes.web.auth.legacy-grace-end`). Whoever made one can claim it; others can save a copy. **For operators:** a network that nobody claims within 7 days after that date is deleted, and 7 days after that it is removed for good. A server that starts after the date logs a warning with the day the deleting begins. |
| 3885 | Earlier versions of a shared network, and its past edits, are for its owner and the people who may edit it. Whoever may only view gets the current version; `?version=` with an earlier one answers `403 forbidden_role`. The Share window says who can read them. With sign-in off nothing changes. |
| 1349 | Someone who may only view a network sees `View only`, and `Open a copy` makes one of their own. |
| 1352, 3335 | Personal access tokens for `/api/v1`, to read or also to write, for 30 days, 90 days or a year. A token is shown once and can be revoked at any time; the server keeps only its hash. |
| 3075, 3376 | When a sign-in or the access to a network ends, the editor says so and turns read-only. Edits not sent yet are kept in the browser for 30 days and made after signing in again, but never over something that somebody else changed since. |
| 3645 | On a phone, or in a narrow window, the editor no longer scrolls sideways. The top bar keeps the network's name and `Share`; its new `⋯` menu has every other command. |
| 3592 | People behind one internet connection no longer share the limits of one person: each person may have 10 editors open, and an address 60. An editor that finds no room says why and connects by itself when there is some; it used to show an empty page. |
| 1800 | `From the gallery or a URL…` opens 11 gallery models, with their licence and source, or any `https` address of a `.net`, `.net.gz`, `.dne` or `.xml` file. Your browser downloads the file, never the server. Four models have to be downloaded from their source first. |
| 3558 | A site footer and a bar about the cookies the site needs, once the operator has set the address of their privacy notice (`unbbayes.web.auth.privacy-notice`). |
| 3830 | The privacy notice of web.unbbayes.org, at `/privacy`, in English and Portuguese. The banner for guests on the start page and the account page link it. A server of your own links your own notice. |
| 3863 | The terms of use of web.unbbayes.org, at `/terms`, in English and Portuguese. The footer and the Help menu link them, and the sign-in dialog and the guests' banner say that you accept them. The **Share** window now begins with what people with a link can do, copies included. A server of your own can link its own terms (`unbbayes.web.auth.terms-of-use`). |
| 2968 | Turning sign-in off again keeps private networks closed: nobody can open them until it is on again. Networks made without accounts work as before. |
| 3592 | Limits for operators: `connections-per-client` and `edits-per-second` count people instead of addresses. New ones, all under `unbbayes.web.limits.`: `connections-per-address` (60), `connections` for the whole server (180), `address.edits-per-second` (100), `address.edit-burst` (300), `address.create-burst` and `address.sign-in-burst` (60 each). With sign-in off, only the limits for an address apply. |
| 3434 | `unbbayes.web.allow-delete=with-sign-in` turns deleting on together with sign-in. |
| 3824 | People can delete their own account on the account page. The dialog says what goes with it and names the shared networks. `DELETE /api/account` does it, after a recent sign-in: the name, sign-in methods, tokens, links and memberships go at once, and its networks are deleted, shared ones too. This can't be undone; the same person can sign in again and gets a new, empty account. **For operators:** a row with a random id and times is left. `unbbayes.web.account.purge` is `off` by default; `list` counts such rows in the log, and `delete` removes them after `unbbayes.web.account.delete.retention` (7 days). The purge of deleted networks is unchanged. |
| 3696 | On the public copy, switching sign-in on also opens the REST API, `/api/v1`, and switching it off closes both. On your own server the API is on unless you turn it off (`unbbayes.web.api.v1.enabled`). |
| 3696 | With sign-in on, a script with an API token shares the rate of its account's browsers: 20 edits, queries or other `POST` and `PATCH` calls a second after 50 in a row, then `429` with `Retry-After`. `GET` reads are counted per account instead of per address. With sign-in off nothing changes. |

### Bugs

| Issue | Summary |
|---|---|
| 3521 | Influence diagrams: once a decision is made, the options not chosen show a dash instead of 0, and say which option was chosen. |
| 3531 | Influence diagrams with several decisions: in many cases a utility is no longer left out of the expected utilities. The rest is under Known limits. These numbers can change from 1.1.0. |
| 2953 | Networks with two or more parents on a node, with several findings, or with a node at the edge of the canvas are now stored as snapshots, so they load without replaying their whole history. Nothing was lost before. |
| 3638 | `Fit the network on screen`, and opening a network, show every card with a free edge around them, also for large networks and on a phone once the Evidence panel is closed. Cards used to touch the edge or were cut off. Showing or hiding the Evidence panel fits the network again, unless you have moved it. |
| 3670 | A change that is too large to send no longer keeps the editor from saving the ones after it. The page says that it wasn't made and goes on. Before you delete or cut so much that it can't be undone, the page asks first. |
| 3875 | **For operators:** an open editor that nobody uses no longer keeps the database awake, so a hosted database that sleeps when idle can sleep. The server asked it every minute; now all clean-ups run together, a minute after the start and then every hour. A deleted network is therefore removed for good up to an hour after its 7 days. |
| 3737 | An edit that arrives just as a busy server unloads its network waits a moment and goes to the reopened network. Before, it was refused, and the person had to make it again. |
| 3075 | The Evidence panel no longer cuts off the percentages of a network that is read-only. |
| 3592 | An editor whose computer went away, such as a laptop that was shut, gives back its place after about a minute. |
| 1349, 1351 | A WebSocket client may no longer pick the author names that the server uses itself, such as `admin` or `user:...`. |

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
