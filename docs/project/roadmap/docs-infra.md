<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Docs, community and infrastructure

**Owner:** Docs & community team.

**Who it is for.** Users and teachers who install and learn UnBBayes, the four product teams that need a green main and a release path, and Rommel with the agent team. (Audience only; phases and goals are feature-based since 2026-12-09.)

**Where it stands.** Docs ship on every push and are healthy (38/38 green, 26 verified plug-in tutorials, EN and PT); the home site has one news post. Releases are cut from the Mac; CI is green but noisy with flaky tests, and main has no required checks. The desktop ships as one zip that needs Java 17+ installed; only the MCP server ships zips with their own Java (jlink, tools/release/mcp/).

**What makes it different.** Docs that are tests, one version file that drives all release text, and every plug-in verified before a release.

## Releases

### `infra-2026.12a`: Correct release numbers, MCP CI

- **Slot:** Now, approved 2026-12-09
- **Goal:** Release notes list every fix since 4.38.64, a check reports fixes with no RELEASE.txt line, MCP tests run in CI, and board labels match issue state
- **What it gives users:** Next desktop RC can be cut with complete notes; MCP changes get a CI signal
- **Comes after (soft):** `sourceforge-exit`
- **Other prerequisites:** core: list of fixes for #1000; Rommel: approval recorded on #1001; TL gate for the CI step (#827); #826 retake at the RC commit
- **Milestones:**
    - M1 Release numbers and gate: [#1000](https://github.com/UnBBayes/unbbayes/issues/1000 "Count the core fixes since 4.38.64 in the next release number") (closed), [#916](https://github.com/UnBBayes/unbbayes/issues/916 "Release gate: re-verify every plug-in and module on main before the Desktop next RC (Assistant alpha 2)"), [#826](https://github.com/UnBBayes/unbbayes/issues/826 "Learning tutorial screenshots still show Net Learning Edition (retake from the next core release, 4.48.85)"), [#1101](https://github.com/UnBBayes/unbbayes/issues/1101 "Report fixes merged since the last tag that have no RELEASE.txt line")
    - M2 CI hygiene and MCP tests: [#827](https://github.com/UnBBayes/unbbayes/issues/827 "CI: rename the Release pages match versions.txt step to released-versions.txt"), [#817](https://github.com/UnBBayes/unbbayes/issues/817 "Docs: broken external links"), [#848](https://github.com/UnBBayes/unbbayes/issues/848 "CI: run the mcp/ module's tests") (closed)

### `infra-2026.12b`: Model-free status dashboard

- **Slot:** Now, approved 2026-12-09
- **Goal:** Dashboard shows every release from portfolio.yaml, flags stale roles and offers pause/approve, with zero model calls
- **What it gives users:** 
- **Comes after (soft):** `launch-2027`
- **Other prerequisites:** agent-org approval; mapping output and clean-up approved
- **Milestones:**
    - M1 Labels and release list: [#1102](https://github.com/UnBBayes/unbbayes/issues/1102 "Create the project: and status: labels and portfolio.yaml as the release list")
    - M2 Dashboard watchdog and controls: [#1103](https://github.com/UnBBayes/unbbayes/issues/1103 "Dashboard watchdog: flag a role whose last run is too old"), [#1104](https://github.com/UnBBayes/unbbayes/issues/1104 "Add pause and approve buttons to the dashboard")
    - M3 Retire old channels: [#590](https://github.com/UnBBayes/unbbayes/issues/590 "Agent team: daily digest"), [#309](https://github.com/UnBBayes/unbbayes/issues/309 "Working agreement: kanban for parallel Claude sessions (cloud and Mac) and hand-off"), [#1105](https://github.com/UnBBayes/unbbayes/issues/1105 "Move the #309 working agreement into agent-team.md, then close #309 and #146"), [#1106](https://github.com/UnBBayes/unbbayes/issues/1106 "Release Model-free status dashboard: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `docs-2026.12`: Desktop release text and per-product downloads

- **Slot:** Next, approved 2026-12-09
- **Goal:** render.py produces the next desktop release's news post and what's-new pages (EN and PT; 4.48.85, the 4.4x stable cut, #1027) from the version file, and the download page links each product's release
- **What it gives users:** Download page serves the right artifact per product once web-v1.0.0 exists; desktop release text generated, not hand-written
- **Must ship first (hard):** `web-1.0.0` (the download page links the published web release)
- **Comes after (soft):** `infra-2026.12a`
- **Other prerequisites:** Rommel: render the alpha text now or at beta (Q7); assistant: wording of the post
- **Milestones:**
    - M1 Desktop release text (news post, what's new): [#406](https://github.com/UnBBayes/unbbayes/issues/406 "Website: weekly news section with RSS (This week in UnBBayes)") (closed), [#1408](https://github.com/UnBBayes/unbbayes/issues/1408 "Site: Portuguese news posts (PT list page and RSS, language switch)")
    - M2 Download page per product: [#1107](https://github.com/UnBBayes/unbbayes/issues/1107 "Download page: link each product's release, not releases/latest"), [#1108](https://github.com/UnBBayes/unbbayes/issues/1108 "Release Desktop release text and per-product downloads: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `infra-2027.01a`: Gated main

- **Slot:** Next, approved 2026-12-09
- **Goal:** Main requires build and headless, modules gates, and every commit range gets a full Build within an hour
- **What it gives users:** A red Build on main points to a real failure: required checks, retried downloads, hourly full Build
- **Comes after (soft):** `infra-2026.12b`
- **Other prerequisites:** Flaky tests: assistant #870/#930, plug-ins #882/#887, learning #779; Rommel (Q3, Q4)
- **Milestones:**
    - M1 Plug-in descriptor check: [#332](https://github.com/UnBBayes/unbbayes/issues/332 "PLUG-21: Add a build check that plugin.xml matches the pom") (closed)
    - M2 Required checks: [#1109](https://github.com/UnBBayes/unbbayes/issues/1109 "Require build and headless on main with a ruleset"), [#1110](https://github.com/UnBBayes/unbbayes/issues/1110 "Drop continue-on-error on modules after two green weeks")
    - M3 Every commit tested: [#1111](https://github.com/UnBBayes/unbbayes/issues/1111 "Run one full Build per hour on main"), [#1112](https://github.com/UnBBayes/unbbayes/issues/1112 "Retry Maven Central downloads in CI"), [#1113](https://github.com/UnBBayes/unbbayes/issues/1113 "Weekly CI health report: share green, share of commits with a full Build")
    - M4 Build risks: [#1114](https://github.com/UnBBayes/unbbayes/issues/1114 "Record the vendored JPF 1.5-SNAPSHOT as a build risk with source and checksum"), [#1115](https://github.com/UnBBayes/unbbayes/issues/1115 "Release Gated main: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `infra-2027.01b`: Scripted releases and zero-install desktop app

- **Slot:** Next, approved 2026-12-09
- **Goal:** A tag per product builds, tests and publishes its artifacts and generated notes, following one runbook; a v4.* tag also builds the desktop as four download-and-double-click archives with their own Java (macOS Apple silicon and Intel, Windows x64, Linux x64), each smoke-tested on its platform
- **What it gives users:** Desktop, web and MCP releases with zero hand edits; desktop release moves from Mac-only steps into CI; the desktop opens from an unzipped folder on macOS, Windows and Linux with no Java, installer or admin rights
- **Comes after (soft):** `infra-2027.01a`
- **Other prerequisites:** web PR #980 (#973); mcp #739; Mac release rights; Hosted macOS runners (macos-latest, macos-15-intel) available; otherwise the macOS archives are built on the Mac; plug-ins: the verified list from tools/plugin-check (#916 gate)
- **Milestones:**
    - M1 Tags and notes: [#1116](https://github.com/UnBBayes/unbbayes/issues/1116 "Teach render.py to write web and MCP release notes"), [#1117](https://github.com/UnBBayes/unbbayes/issues/1117 "Define the tag scheme per product (v4.x, web-v*, mcp-v*)"), [#1118](https://github.com/UnBBayes/unbbayes/issues/1118 "Desktop release workflow: a v4.* tag builds, tests and attaches the zip and SHA256SUMS.txt")
    - M2 Runbook and dry runs: [#1119](https://github.com/UnBBayes/unbbayes/issues/1119 "Write one release runbook for desktop, web and MCP in docs/developer"), [#1120](https://github.com/UnBBayes/unbbayes/issues/1120 "Re-test tag and release rights from a cloud session"), [#1121](https://github.com/UnBBayes/unbbayes/issues/1121 "Do one release dry run per product")
    - M3 Zero-install desktop app (unsigned): [#1161](https://github.com/UnBBayes/unbbayes/issues/1161 "tools/release/desktop/package.sh: jlink a Java runtime and jpackage an app image per platform with the core, the verified plug-ins and the examples, packed as a zip (macOS, Windows) or tar.gz (Linux)"), [#1162](https://github.com/UnBBayes/unbbayes/issues/1162 "Plug-ins load from the read-only app folder plus a per-user folder (~/.unbbayes/plugins) for plug-ins the user adds"), [#1163](https://github.com/UnBBayes/unbbayes/issues/1163 "desktop-packages.yml: four-runner matrix (macos-latest, macos-15-intel, windows-latest, ubuntu-latest) builds the four archives on main, workflow_dispatch and v4.* tags and uploads them as artifacts"), [#1164](https://github.com/UnBBayes/unbbayes/issues/1164 "Smoke test per platform with no system Java: the app's console launcher runs the first tutorial (asia.net, evidence X=yes) and its output matches docs/get-started/first-network.md; PluginLoadCheck ..."), [#1165](https://github.com/UnBBayes/unbbayes/issues/1165 "Size check: fail the workflow if any archive is over 150 MB, and print the per-part sizes (runtime, core, plug-ins)"), [#1166](https://github.com/UnBBayes/unbbayes/issues/1166 "Download page and install guide (EN and PT): one link per platform, unzip and double-click, and the first-open steps for unsigned builds (macOS Open Anyway, Windows SmartScreen Run anyway)")

### `infra-2027.02a`: Signed zero-install desktop app

- **Slot:** Next, approved 2026-12-09
- **Goal:** The macOS archives are Developer ID-signed, notarized and stapled and the Windows archive is Authenticode-signed, so the app opens on a double-click without a Gatekeeper block, checked by signature verification in CI
- **What it gives users:** UnBBayes opens from a download on macOS with no Open Anyway step and on Windows with a signed publisher; signatures are verified on every v4.* tag
- **Comes after (soft):** `infra-2027.01b`
- **Other prerequisites:** infra-2027.01b M3 (the unsigned archives); Rommel: Apple Developer Program membership and a Developer ID Application certificate (Q11); Rommel: a Windows code-signing route (Q12)
- **Milestones:**
    - M1 macOS signed and notarized: [#1167](https://github.com/UnBBayes/unbbayes/issues/1167 "Scan the bundled jars and runtime for native libraries and list the JVM entitlements notarization needs"), [#1168](https://github.com/UnBBayes/unbbayes/issues/1168 "Sign the .app with Developer ID and hardened runtime (jpackage --mac-sign plus JVM entitlements), notarize with notarytool, staple, then zip with ditto")
    - M2 Windows signed: [#1169](https://github.com/UnBBayes/unbbayes/issues/1169 "Authenticode-sign UnBBayes.exe, the console launcher and the runtime's .exe and .dll files with an RFC 3161 timestamp")
    - M3 Verified and released: [#1170](https://github.com/UnBBayes/unbbayes/issues/1170 "Signature checks in desktop-packages.yml: codesign --verify --deep --strict, spctl -a -t exec and stapler validate on macOS; signtool verify /pa on Windows"), [#1171](https://github.com/UnBBayes/unbbayes/issues/1171 "Install guide (EN and PT): drop the macOS first-open workaround and note what Windows shows for a signed app"), [#1172](https://github.com/UnBBayes/unbbayes/issues/1172 "Release workflow: a v4.* tag attaches the signed archives and SHA256SUMS.txt to the GitHub release")

### `sourceforge-exit`: SourceForge history on GitHub

- **Slot:** Next, approved 2026-12-09
- **Goal:** SourceForge tickets, forums, news and legacy downloads are on GitHub, and docs links point there
- **What it gives users:** Code, tickets, history and downloads in one place; no docs link depends on sourceforge.net
- **Comes after (soft):** `community-2027.01`
- **Other prerequisites:** Rommel (Q1); Shou on SVN (Q2); #194 rebased to main
- **Milestones:**
    - M1 Tickets, forums and news archive: [#188](https://github.com/UnBBayes/unbbayes/issues/188 "Archive the SourceForge tickets and turn the open ones into GitHub issues") (closed), [#189](https://github.com/UnBBayes/unbbayes/issues/189 "Archive the SourceForge forums and news in the docs site") (closed)
    - M2 Legacy downloads: [#190](https://github.com/UnBBayes/unbbayes/issues/190 "Mirror SourceForge downloads to GitHub Releases")
    - M3 Close out: [#187](https://github.com/UnBBayes/unbbayes/issues/187 "Finish the move from SourceForge to GitHub: tickets, forums, news, releases"), [#1](https://github.com/UnBBayes/unbbayes/issues/1 "Keep this mirror in sync with SourceForge SVN") (closed), [#1122](https://github.com/UnBBayes/unbbayes/issues/1122 "Point docs and home-site links from SourceForge to GitHub, keeping history links") (closed), [#1123](https://github.com/UnBBayes/unbbayes/issues/1123 "Docs check: fail on sourceforge.net links outside history pages") (closed), [#1124](https://github.com/UnBBayes/unbbayes/issues/1124 "Release SourceForge history on GitHub: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)"), [#1302](https://github.com/UnBBayes/unbbayes/issues/1302 "Relaunch: connect returning SourceForge users to a one-minute browser demo and collect use cases")

### `community-2027.01`: Community set-up and measurement

- **Slot:** Next, approved 2026-12-12
- **Goal:** Discussions on, CONTRIBUTING and CoC merged, at least 15 good-first-issues with mentor notes, CITATION.cff validated in CI, analytics with referrers live, LGPL embed line on the site
- **What it gives users:** Every growth move becomes measurable, and newcomers have a place to ask and start
- **Other prerequisites:** Rommel: Discussions setting, LGPL wording, analytics tool
- **Milestones:**
    - M1 Measure and cite: [#1309](https://github.com/UnBBayes/unbbayes/issues/1309 "Analytics with referrers on the site and web.unbbayes.org, plus a weekly growth snapshot") (closed), [#1310](https://github.com/UnBBayes/unbbayes/issues/1310 "Add CITATION.cff with CI validation, and a Cite block in the README and on the site") (closed), [#1331](https://github.com/UnBBayes/unbbayes/issues/1331 "LGPL licence line on the site, README and docs home") (closed)
    - M2 Community: [#1311](https://github.com/UnBBayes/unbbayes/issues/1311 "CONTRIBUTING.md, CODE_OF_CONDUCT.md and a mentored-projects page") (closed), [#1312](https://github.com/UnBBayes/unbbayes/issues/1312 "Good-first-issue pipeline: 3–5 per release per team, counted on the dashboard") (closed) — not filed yet: GitHub Discussions with category templates

### `docs-gallery-1`: Model gallery content

- **Slot:** Next, approved 2026-12-12
- **Goal:** 20 gallery models with source, licence and a one-paragraph page each, every one checked against the desktop by a scripted test
- **What it gives users:** The front door of web.unbbayes.org: one-click textbook and domain models
- **Must ship first (hard):** `web-1.3.0` (gallery pages open models through the gallery endpoint)
- **Comes after (soft):** `docs-2026.12`
- **Other prerequisites:** web-1.2.0 gallery (re-scoped #1246); core BIF reader
- **Milestones:**
    - M1 Curate and import: [#1316](https://github.com/UnBBayes/unbbayes/issues/1316 "Gallery list: 20 models with source, licence and a one-paragraph description"), [#1317](https://github.com/UnBBayes/unbbayes/issues/1317 "Gallery importer: bnlearn/bnRep to BIF with provenance into gallery.yaml")
    - M2 Pages: not filed yet: Static gallery pages with Open in browser, link-checked

### `launch-2027`: Launch: Show HN and r/MachineLearning

- **Slot:** Next, approved 2026-12-12
- **Goal:** The launch post goes out when login, the gallery, an MCP registry listing, a working notebook, the read cache and two weeks of analytics are all live.
- **What it gives users:** One coordinated moment that sends visitors to working front doors.
- **Must ship first (hard):** `web-1.2.0` (launch gate: login live); `web-1.3.0` (launch gate: gallery and read cache live); `docs-gallery-1` (launch gate: gallery content); `python-0.2.0` (launch gate: a notebook runs with pip install); `mcp-1.0.0` (launch gate: MCP listed in a registry); `community-2027.01` (launch gate: analytics baseline and community set-up)
- **Comes after (soft):** `docs-gallery-1`
- **Milestones:**
    - M1 Post: [#1337](https://github.com/UnBBayes/unbbayes/issues/1337 "Launch post: Show HN and r/MachineLearning, once the three front doors are live")

### `docs-2027.Q1`: Complete, redesigned docs site

- **Slot:** Later, approved 2026-12-09
- **Goal:** No Planned pages, module READMEs point to the site, the redesigned theme builds strictly with links resolving, and the PT scope passes a parity test
- **What it gives users:** Every feature has a written, tested docs page; build, link and PT parity checks stay green
- **Comes after (soft):** `docs-teach-1`
- **Other prerequisites:** #308 retargeted to main; product designer (needs-design); PT scope (Q8)
- **Milestones:**
    - M1 Missing pages: [#151](https://github.com/UnBBayes/unbbayes/issues/151 "Expand the docs: getting started, user guide for the editor, file formats, API/MCP, plug-in guide"), [#153](https://github.com/UnBBayes/unbbayes/issues/153 "Docs plan: improve, update and expand the UnBBayes documentation"), [#1125](https://github.com/UnBBayes/unbbayes/issues/1125 "Docs check: fail the build on a page still marked Planned")
    - M2 Module READMEs: [#171](https://github.com/UnBBayes/unbbayes/issues/171 "README.txt files still describe assembly:assembly and Eclipse")
    - M3 Redesign: [#312](https://github.com/UnBBayes/unbbayes/issues/312 "Uplevel the docs site: diagrams, screenshots, visual design and content"), [#1126](https://github.com/UnBBayes/unbbayes/issues/1126 "Design spec for the docs site redesign")
    - M4 Portuguese and legacy docs: [#1127](https://github.com/UnBBayes/unbbayes/issues/1127 "Translate the PT scope chosen in Q8"), [#1128](https://github.com/UnBBayes/unbbayes/issues/1128 "Test that each EN user-guide page has a PT page or a listed exemption"), [#1129](https://github.com/UnBBayes/unbbayes/issues/1129 "Move what is worth keeping from doc/ into the site and archive the rest"), [#1130](https://github.com/UnBBayes/unbbayes/issues/1130 "Release Complete, redesigned docs site: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `docs-teach-1`: Teaching kit

- **Slot:** Later, approved 2026-12-12
- **Goal:** EN/PT slides, 6 exercises with per-learner copy links, and an instructor page; each link passes the two-session copy test
- **What it gives users:** Courses can switch from installed tools to a zero-install editor
- **Must ship first (hard):** `web-1.3.0` (exercises use per-learner copy links)
- **Comes after (soft):** `infra-2027.02a`
- **Other prerequisites:** web-1.2.0 copy links (#1303); docs-gallery-1
- **Milestones:**
    - M1 Kit: [#1324](https://github.com/UnBBayes/unbbayes/issues/1324 "Teaching kit: EN/PT slides, exercises with per-learner copy links, instructor page")

## Not planned

- No new doc tooling (no move off MkDocs or Astro)
- No hosted dashboard service or database
- No releases from the cloud until tag rights work there (#190)
- No translation of developer docs or the Research Corner unless in the DoD
- No more SourceForge work past the exit; wiki copy stays frozen (#150)
- Moved out 2026-12-09: news on a steady rhythm (old phase-6 exit for #406; outreach cadence, not a capability; release text stays as release hygiene)
- Moved out 2026-12-09: news posts per month and RSS subscribers (audience metrics, dropped)
- Moved out 2026-12-09: 'users learn the alpha exists' and 'project looks alive' as goals (reframed as generated release text and one GitHub home)
- No installers (.msi, .pkg) or app stores (Mac App Store, Microsoft Store, Flatpak, Snap): Rommel asked for no installation (2026-12-09); an unzipped folder is the app
- No auto-update in the zero-install app; a new version is a new download
- No Linux arm64 or Windows arm64 archives in the first cut (jdks.txt pins x64 for both); see Q14
