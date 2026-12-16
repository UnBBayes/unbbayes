# Web editor changes

What changed for people using the web editor (`web/`), one row per issue of
https://github.com/UnBBayes/unbbayes. The columns follow RELEASE.txt. The PR that closes an issue
adds its row under "Unreleased". A release puts its version and date on that heading (see
[docs/developer/web-release.md](../docs/developer/web-release.md)). Changes that only touch tests,
CI or docs are not listed.

## Unreleased (Web 1.0)

Nothing yet.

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
