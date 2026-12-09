# Web editor changes

What changed for people using the web editor (`web/`), one row per issue of
https://github.com/UnBBayes/unbbayes. The columns follow RELEASE.txt. The PR that closes an issue
adds its row under "Unreleased". A release puts its version and date on that heading (see
[docs/developer/web-release.md](../docs/developer/web-release.md)). Changes that only touch tests,
CI or docs are not listed.

## Unreleased (Web 1.0)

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
| 952 | The UnBBayes logo in the editor, on the home page and as the browser tab's icon. |

### Bugs

| Issue | Summary |
|---|---|
