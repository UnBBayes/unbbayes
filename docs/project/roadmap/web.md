<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Web editor

**Owner:** Web team.

**Who it is for.** Learners and teachers first, then desktop users who want the same numbers in a browser, and later AI agents editing through the same actions. (Audience only; phases and goals are feature-based since 2026-12-09.)

**Where it stands.** Never released, but about 50 PRs are merged: Spring Boot service with an op log, REST and WebSocket, a React editor, Docker compose, and browser tests against the desktop's numbers. All of #974 groups 1 to 4 and hierarchy (#994) are merged; the release workflow PR #980 waits for Rommel's three settings and a rebase.

**What makes it different.** Same Java engine and same numbers as the desktop, open source where every other browser BN tool is commercial, with agents as first-class, attributed editors.

## Releases

### `web-1.0.0`: web-v1.0.0

- **Slot:** Now
- **Goal:** Installable web build with desktop parity: the release workflow publishes the jar, a multi-arch Docker image and the compose bundle, with hierarchy folders, the action-layer fixes and licence notices.
- **What it gives users:** Every #974 group 1-5 row works in the browser with 0 parity differences against the desktop; first public web release.
- **Other prerequisites:** core #992 and #995; core #627 answer; core #844 (known limitation unless it lands first)
- **Milestones:**
    - M1 Release workflow: [#973](https://github.com/UnBBayes/unbbayes/issues/973 "Web 1.0: release process (version, changelog, jar and Docker image, checklist)") (closed)
    - M2 Desktop parity fixes (group 5): [#969](https://github.com/UnBBayes/unbbayes/issues/969 "Web 1.0: node hierarchy folders") (closed), [#992](https://github.com/UnBBayes/unbbayes/issues/992 "Drop a conditional finding whose nodes no longer share a clique") (closed), [#995](https://github.com/UnBBayes/unbbayes/issues/995 "set_explanation: a phrase name can match another node's description and move") (closed)
    - M3 web-v1.0.0-rc2: security pre-release (unlisted networks), deployed to web.unbbayes.org: [#1389](https://github.com/UnBBayes/unbbayes/issues/1389 "Release: web-v1.0.0-rc2 (security: unlisted networks), deploy to web.unbbayes.org"), [#1332](https://github.com/UnBBayes/unbbayes/issues/1332 "Web: GET /api/networks lists every network on a public instance, so every network's link is discoverable") (closed)
    - M4 Installable build and ship: [#990](https://github.com/UnBBayes/unbbayes/issues/990 "Web: show the web and core versions in the editor") (closed), [#974](https://github.com/UnBBayes/unbbayes/issues/974 "Web 1.0 plan: desktop parity (excluding learning), then release"), [#1002](https://github.com/UnBBayes/unbbayes/issues/1002 "web/README.md: state the LGPL-3.0 licence") (closed) — not filed yet: Web: update the user guide for #961-#968 and hierarchy (#994), EN and PT, with screenshots; Web: drop CoreSetup.java once #876 (per-thread temporaries) merges, keep the concurrency test; Web: publish the Docker image for amd64 and arm64; Web: third-party licence notices (Maven and npm) inside the jar and the image; Web: web-v1.0.0 notes and what's-new page (EN/PT) with known limitations (#844, #627, no continuous nodes, no login, local only)

### `web-1.1.0`: web-v1.1.0

- **Slot:** Next
- **Goal:** Noisy-OR/MAX, MPE and sampling algorithms in the browser, with the desktop's numbers. REST v1 (/api/v1, ADR #1315) served with auth.mode=off, the contract the Python client (python-0.1.0) builds on.
- **What it gives users:** Closes the remaining P2 modelling and inference rows of the gap table, each checked by a parity fixture.
- **Comes after (soft):** `web-1.0.0`
- **Other prerequisites:** web-v1.0.0; REST v1 ADR #1315 (merged); keys and auth.mode=on stay in web-1.2.0; core: GaussianMixture stays deprecated or not (#971); core: set_cpt_noisy_max action (no issue yet); LPE plug-in headless MPE entry (no issue yet); #1003 mpe/map/lpe actions (LPE plug-in)
- **Milestones:**
    - M0 REST v1 with auth.mode=off: [#1315](https://github.com/UnBBayes/unbbayes/issues/1315 "ADR: versioned public REST API v1 for the web server (contract for Python, notebooks and agents)"), [#1463](https://github.com/UnBBayes/unbbayes/issues/1463 "REST v1: /api/v1 routing, versions in /api/info, deterministic checked-in OpenAPI with an oasdiff CI check"), [#1464](https://github.com/UnBBayes/unbbayes/issues/1464 "REST v1: the error model (ErrorCodesDocTest, action and details fields, Retry-After, new codes)"), [#1465](https://github.com/UnBBayes/unbbayes/issues/1465 "REST v1: POST /actions/{action}, batch cap, Idempotency-Key, If-Match, ?version=, gallery list"), [#1466](https://github.com/UnBBayes/unbbayes/issues/1466 "REST v1: read path (ETags with the engine version, 304, Cache-Control, GET args with 308/414, reads-per-second)"), [#1467](https://github.com/UnBBayes/unbbayes/issues/1467 "REST v1: parity corpus (recorder, Java and REST runners)")
    - M1 Modelling breadth: [#971](https://github.com/UnBBayes/unbbayes/issues/971 "Web 1.0: continuous nodes") — not filed yet: Web: Noisy-OR table editor on the set_cpt_noisy_or action; Core + web: set_cpt_noisy_max action and a Noisy-MAX table editor; Web: choose the inference algorithm per network (likelihood weighting, Gibbs) with a time limit; Web: most probable explanation (MPE) query and view; Web: parity fixtures for Noisy-OR/MAX tables, MPE answers and sampling within tolerance, compared with desktop output
    - M2 Quality: accessibility, upgrades, latency: not filed yet: Web: accessibility pass (keyboard-only editing, contrast in both themes, labels) with an axe check in Playwright; Web: upgrade test: networks stored by 1.0 in PostgreSQL reopen in 1.1 (op replay across action schema versions); Web: propagation latency benchmark in CI: evidence to beliefs on 100- and 1000-node networks, p95 per run
    - M3 Ship: not filed yet: Release: cut web-v1.1.0 (CHANGELOG, guide, notes, tag)

### `web-1.2.0`: 

- **Slot:** Next, approved 2026-12-12
- **Goal:** REST v1, served with auth.mode=off since 1.1.0, gains personal API keys and auth.mode=on with login.
- **What it gives users:** 
- **Comes after (soft):** `web-1.1.0`
- **Other prerequisites:** login ADR #1346 (Rommel); REST v1 ADR #1315 (v1 itself ships in web-1.1.0)
- **Milestones:**
    - M1 ADRs: [#1346](https://github.com/UnBBayes/unbbayes/issues/1346 "ADR: web login (OIDC: Google, GitHub), guest limits and sharing"), [#1246](https://github.com/UnBBayes/unbbayes/issues/1246 "Web 1.2 plan (draft): durable networks, staleness check, share by link")
    - M2 Saved networks and sign-in: [#1351](https://github.com/UnBBayes/unbbayes/issues/1351 "Web 1.2: security baseline: Spring Security, auth.mode=off by default, JDBC sessions, CSRF"), [#1338](https://github.com/UnBBayes/unbbayes/issues/1338 "Web 1.2: saved networks: append-only op log on PostgreSQL, replayed on start"), [#1347](https://github.com/UnBBayes/unbbayes/issues/1347 "Web 1.2: sign-in with Google and GitHub, with pluggable providers")
    - M3 Guests, ownership (90-day legacy grace), REST v1 keys: [#1348](https://github.com/UnBBayes/unbbayes/issues/1348 "Web 1.2: guest mode with limits; the full feature set for signed-in users"), [#1349](https://github.com/UnBBayes/unbbayes/issues/1349 "Web 1.2: networks owned by accounts, a my networks list, and migration of existing networks"), [#1352](https://github.com/UnBBayes/unbbayes/issues/1352 "Web 1.2: personal access tokens (read, write, mcp) for REST v1")
    - M4 Privacy notice and ship: [#1341](https://github.com/UnBBayes/unbbayes/issues/1341 "Web 1.2: privacy and data notice for accounts and stored networks"), [#1353](https://github.com/UnBBayes/unbbayes/issues/1353 "Web 1.2: Cloud Run auth config with Secret Manager references")

### `web-1.3.0`: web-v1.3.0: model gallery and copy links

- **Slot:** Next, approved 2026-12-12
- **Goal:** A gallery of versioned read-only models opens in one click, guests and users get per-learner copies, share links work for signed-in owners, and the read path is cached for launch load.
- **What it gives users:** The front door for the launch and for classes.
- **Comes after (soft):** `web-1.2.0`
- **Other prerequisites:** docs-gallery-1 content
- **Milestones:**
    - M1 Gallery and copy links: [#1339](https://github.com/UnBBayes/unbbayes/issues/1339 "Web 1.2: gallery endpoint and per-learner copy links"), [#1303](https://github.com/UnBBayes/unbbayes/issues/1303 "Web: validate a shareable classroom model with independent student copies")
    - M2 Read cache and ship: [#1340](https://github.com/UnBBayes/unbbayes/issues/1340 "Web 1.2: read-path cache and size cap for the public instance")
    - M3 Gallery maintainers (by account): [#1362](https://github.com/UnBBayes/unbbayes/issues/1362 "Web 1.3: gallery_maintainer role and the operator grant command (two linked providers required)"), [#1363](https://github.com/UnBBayes/unbbayes/issues/1363 "Web 1.3: publish to the gallery from the editor, with step-up re-auth and a 10/day cap"), [#1364](https://github.com/UnBBayes/unbbayes/issues/1364 "Web 1.3: unpublish a gallery model (soft; pinned URLs answer 410)"), [#1361](https://github.com/UnBBayes/unbbayes/issues/1361 "Web 1.3: gallery_events log and its operator page")

### `web-1.4.0`: web-v1.4.0

- **Slot:** Later
- **Goal:** /mcp endpoint lets an MCP client add a node that appears in an open browser; the Assistant panel proposes ops a person accepts one by one.
- **What it gives users:** Agents edit through the same action log as people, attributed and undoable; the same endpoint later serves the collaborative instance.
- **Must ship first (hard):** `core-new-queries` (the Intervene toggle calls the do() action); `mcp-1.1.0` (agent edits use the shared McpServer and the 2026-07-28 protocol)
- **Comes after (soft):** `web-1.3.0`
- **Other prerequisites:** MCP #890 (reusable McpServer); MCP #848 / PR #1001 (CI); assistant: shared prompts and evaluation (release E)
- **Milestones:**
    - M1 /mcp on the web server: [#851](https://github.com/UnBBayes/unbbayes/issues/851 "Web phase 1, slice 7: MCP over HTTP at /mcp on the web server") (closed) — not filed yet: Web: per-session rate and op-size limits on /mcp; Web: e2e test: an MCP client calls add_node on /mcp and the node appears in an open browser and in the op log with the agent as author; Web: action-coverage test: every ActionRegistry action is listed and callable on /mcp, count reported; Docs: connect Claude Desktop or Claude Code to the web server's /mcp, EN and PT
    - M2 Agents visible and accepted: not filed yet: Web: history panel listing each op with its author (person or agent), from the op log; Web: suggestion layer: agent ops held as proposals until a person accepts or rejects each; Web: Assistant panel in the editor (chat, proposals, accept op by op)
    - M2b Staleness check (from #1246 item 2): [#634](https://github.com/UnBBayes/unbbayes/issues/634 "Web platform phase 0 follow-ups: composed inverses, batch inverse, staleness check")
    - M3 Ship: not filed yet: Release: cut web-v1.2.0

### `web-2.0.0`: web-v2.0.0

- **Slot:** Later
- **Goal:** Two browsers and an MCP agent edit one network shared by link, with login, roles, presence and per-author undo.
- **What it gives users:** Live co-editing with per-person evidence in an open-source BN tool; the browser co-editing tools in the landscape (BayesTeam) are commercial.
- **Must ship first (hard):** `web-1.2.0` (collaboration needs accounts and ownership)
- **Comes after (soft):** `web-1.4.0`
- **Other prerequisites:** core #876 (per-thread temporaries); web-v1.2.0
- **Milestones:**
    - M1 Decide: not filed yet: Privacy notice and terms for the hosted instance, with data deletion on request
    - M2 Identity and access: not filed yet: Web: owner, editor and viewer roles per network, checked on every op; Web: abuse limits for a public instance (rate limits, upload and network size caps, no file access)
    - M3 Live collaboration: [#634](https://github.com/UnBBayes/unbbayes/issues/634 "Web platform phase 0 follow-ups: composed inverses, batch inverse, staleness check") — not filed yet: Web: presence (named cursors, selections, drag previews; agents shown too); Web: per-author undo through server inverses (after #634); Web: evidence per person, with shared named scenarios; Web: collaboration test: two browsers and an MCP agent edit one network, no invalid state
    - M4 Host and ship: not filed yet: Web: deploy pipeline and monitoring for the hosted instance (op latency, rejections, propagation time, reconnects; PostgreSQL backups); Release: cut web-v2.0.0

## Not planned

- Replacing the desktop app
- Inference in the browser and offline editing
- Plug-in formalisms in the editor this half
- A public instance before login and per-caller lists
- Reviving modules/unbbayes.server.springframework.boot
- Moved out 2026-12-09: install page for students and teachers (adoption material; README and guide already cover installing jar, image and compose)
- Moved out 2026-12-09: tutorial 'your first network in the browser' (tied to class use; per-feature guide pages stay as release hygiene)
- Moved out 2026-12-09: 'Report a problem' link (existed only to count outside issues)
- Moved out 2026-12-09: monthly download and image-pull counts (adoption metric, dropped)
