<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# MCP server and Python package

**Owner:** MCP team.

**Who it is for.** Analysts, engineers, clinicians, students and teachers who ask a chat or coding app (Claude Desktop, Claude Code, local Ollama clients, later ChatGPT and claude.ai) questions that need correct probabilities.

**Where it stands.** Built and merged but never released: stdio and Streamable HTTP, 33 tools (every action-layer action), a .mcpb extension and five smoke-tested zips. No CI runs its tests yet (PR #1001), McpServerTest is probably red on main, and nobody has installed the .mcpb in the real Claude Desktop.

**What makes it different.** Exact junction-tree numbers with provenance, local first and open, callable from any MCP client; no other BN tool offers this outside its own commercial app.

## Releases

### `mcp-1.0.0`: MCP 1.0.0: packaged server, tested in CI

- **Slot:** Now, approved 2026-12-09
- **Goal:** The 33 existing tools as a CI-built .mcpb and five zips, tested in CI on every PR, with the desktop's numbers.
- **What it gives users:** UnBBayes inference (BNs and influence diagrams) callable from any MCP client via a one-click .mcpb or a zip with its own Java, with desktop parity checked in CI; gives the release gate a concrete MCP check.
- **Other prerequisites:** Rommel: gate on PR #1001 and one click to install the .mcpb; infra: release tooling (assets attached from the Mac); core: action-layer PRs #858, #866, #867, #876 change tool results; re-run tool tests after each
- **Milestones:**
    - M1 CI green and safe: [#848](https://github.com/UnBBayes/unbbayes/issues/848 "CI: run the mcp/ module's tests") (closed), [#812](https://github.com/UnBBayes/unbbayes/issues/812 "MCP server: a timed-out call leaves its thread propagating while the next call starts another propagation") (closed), [#936](https://github.com/UnBBayes/unbbayes/issues/936 "MCP probabilityOfEvidence: return PET() for influence diagrams") (closed), [#1017](https://github.com/UnBBayes/unbbayes/issues/1017 "Derive the read-only tool list in McpServerTest from Action.isReadOnly()") (closed), [#1018](https://github.com/UnBBayes/unbbayes/issues/1018 "Belief-parity test over MCP: open the example networks through the tools, set evidence, compare beliefs and expected utilities with the desktop engine") (closed)
    - M2 in sync: [#1019](https://github.com/UnBBayes/unbbayes/issues/1019 "Add a test that fails when a tool is missing from mcp/README.md") (closed), [#1020](https://github.com/UnBBayes/unbbayes/issues/1020 "Sync the docs: tool list and counts in design §6.3, mcp-server-design.md, the PT guide, and install-guide download links") (closed)
    - M3 installable: [#739](https://github.com/UnBBayes/unbbayes/issues/739 "MCP server: install without Maven or a Java install (release zip, jlink bundle, registry listing)"), [#1021](https://github.com/UnBBayes/unbbayes/issues/1021 "Build the .mcpb in the MCP packages workflow") (closed), [#1022](https://github.com/UnBBayes/unbbayes/issues/1022 "Set MCP version 1.0.0, add mcp/CHANGELOG.md and write 1.0.0 notes and what's-new lines (EN/PT)")
    - M4 verified: [#741](https://github.com/UnBBayes/unbbayes/issues/741 "Demo: medical base rates end to end, with sources and safety text") (closed), [#1023](https://github.com/UnBBayes/unbbayes/issues/1023 "Check the release assets start and list every tool: .mcpb in Claude Desktop, zip in Claude Code, .cmd launcher on Windows; record the checklist"), [#1024](https://github.com/UnBBayes/unbbayes/issues/1024 "Re-run the MCP evaluation on the release commit and publish the numbers"), [#1313](https://github.com/UnBBayes/unbbayes/issues/1313 "MCP registry listings (official registry, Smithery, Glama, mcp.so) with server.json validated in CI"), [#1314](https://github.com/UnBBayes/unbbayes/issues/1314 "Demo: an agent answers a gallery-model question with exact numbers through UnBBayes MCP")

### `mcp-1.1.0`: MCP 1.1.0: remote transport and protocol 2026-07-28

- **Slot:** Next, approved 2026-12-09
- **Goal:** One McpServer for stdio, HTTP and the web server, on protocol 2026-07-28, with outputSchema and prompts; remote clients connect through a secured HTTP endpoint.
- **What it gives users:** Typed tool results and prompts for every client, the current protocol, and HTTP access for remote clients (ChatGPT, claude.ai), with no second protocol implementation in the web server.
- **Comes after (soft):** `mcp-1.0.0`
- **Other prerequisites:** MCP 1.0.0; web #851 consumes #890; core #816 (PR #876) for parallel calls
- **Milestones:**
    - M1 one server code base: [#890](https://github.com/UnBBayes/unbbayes/issues/890 "MCP server: make McpServer reusable by the web server (tool backend interface, public handle)") (closed)
    - M2 protocol 2026-07-28: [#726](https://github.com/UnBBayes/unbbayes/issues/726 "MCP server: support protocol revision 2026-07-28 (stateless)") (closed), [#1011](https://github.com/UnBBayes/unbbayes/issues/1011 "Declare an outputSchema for every tool from its action's result and validate results against it in McpServerTest"), [#1012](https://github.com/UnBBayes/unbbayes/issues/1012 "Serve MCP prompts (prompts/list, prompts/get): build a network from a description, explain this belief, compare decisions")
    - M3 remote clients: [#727](https://github.com/UnBBayes/unbbayes/issues/727 "MCP server: step-by-step guide for ChatGPT and claude.ai through a tunnel, verified live"), [#1013](https://github.com/UnBBayes/unbbayes/issues/1013 "End-to-end test with a local Ollama MCP client against the zip, and its entry in the install guide (EN/PT)"), [#1014](https://github.com/UnBBayes/unbbayes/issues/1014 "Security check of --http before public tunnels: token strength, failed-token handling, logs, Origin rules, as tests")
    - M4 more than one call at a time: [#1015](https://github.com/UnBBayes/unbbayes/issues/1015 "Decide whether the busy guard (#859) can allow parallel calls once propagation is per thread (#816)")
    - M5 ship: [#1016](https://github.com/UnBBayes/unbbayes/issues/1016 "Cut MCP 1.1.0: notes, registry entry update, links to the new client guides")

### `python-0.1.0`: python 0.1.0: thin REST client

- **Slot:** Next, approved 2026-12-12
- **Goal:** Thin client over REST v1; pytest against a CI server; Asia beliefs match the desktop; shared JSON parity corpus runs in JUnit and pytest
- **What it gives users:** Python users reach the engine in weeks, not months
- **Must ship first (hard):** `web-1.2.0` (the client speaks REST v1 with personal tokens and per-user lists, which ship with login in web-1.2.0)
- **Comes after (soft):** `mcp-1.1.0`
- **Other prerequisites:** web-1.2.0 REST v1 (ADR by the Uber TL)
- **Milestones:**
    - M1 Client: [#1320](https://github.com/UnBBayes/unbbayes/issues/1320 "Python package: python/unbbayes thin client over REST v1, mirroring the MCP tool names"), [#1321](https://github.com/UnBBayes/unbbayes/issues/1321 "Shared JSON parity corpus (CanonicalJson) run by both JUnit and pytest")

### `python-0.2.0`: python 0.2.0: wheels with a runtime and notebooks

- **Slot:** Next, approved 2026-12-12
- **Goal:** Platform wheels with a jlink runtime; pip install unbbayes runs three Colab notebooks in CI (nbmake) with no user-installed JDK
- **What it gives users:** pip install with no JDK, the gate for the launch post
- **Must ship first (hard):** `mcp-1.0.0` (the wheels bundle the jlink runtime published with MCP 1.0.0); `web-1.3.0` (notebooks run anonymously on gallery models, read-only without login)
- **Comes after (soft):** `python-0.1.0`
- **Other prerequisites:** python-0.1.0; mcp #739 jlink work; Rommel owns the PyPI project
- **Milestones:**
    - M1 Wheels: [#1322](https://github.com/UnBBayes/unbbayes/issues/1322 "Platform wheels with a jlink runtime and the server jar, published to PyPI")
    - M2 Notebooks: [#1323](https://github.com/UnBBayes/unbbayes/issues/1323 "Three domain notebooks with Open in Colab badges, executed in CI")

### `mcp-1.2.0`: MCP 1.2.0: learning tools

- **Slot:** Later, approved 2026-12-09
- **Goal:** load_data, learn_network and fit_cpts over MCP: agents combine a modelled structure with data for the numbers, from every package.
- **What it gives users:** Learning from data through MCP, with the hybrid accuracy (within 0.016 of the ceiling) measured through the tools; the evaluation backs this use most strongly (design D2, §5.2).
- **Must ship first (hard):** `learning-1.19.16` (the learning tools wrap load_data, learn_network and fit_cpts)
- **Comes after (soft):** `mcp-1.1.0`
- **Other prerequisites:** MCP 1.0.0; Learning 1.14.14, then Learning 1.19.16 (learning actions and data loader; strategy/learning.md §5); Uber TL layering decision
- **Milestones:**
    - M1 decide the layering: [#1007](https://github.com/UnBBayes/unbbayes/issues/1007 "Design note: how learning reaches the MCP tools (dependency, packaging, time limits), for the TL")
    - M2 tools: [#736](https://github.com/UnBBayes/unbbayes/issues/736 "MCP server: load_data, learn_network and fit_cpts (hybrid building)"), [#1008](https://github.com/UnBBayes/unbbayes/issues/1008 "Ship the learning jar in the MCP zips and .mcpb and smoke-test learn_network from each zip")
    - M3 evidence: [#925](https://github.com/UnBBayes/unbbayes/issues/925 "Eval: compare data-only structure learning against pgmpy and causal-learn baselines"), [#1009](https://github.com/UnBBayes/unbbayes/issues/1009 "Run the evaluation's hybrid arm through load_data/learn_network/fit_cpts with no STATE_RENAMES"), [#1010](https://github.com/UnBBayes/unbbayes/issues/1010 "Worked example: expert structure plus a CSV through the tools, checked in as a runnable script with a guide page (EN/PT)") — not filed yet: Release MCP 1.2.0: learning tools: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

### `mcp-1.3.0`: MCP 1.3.0: explanation tools

- **Slot:** Later, approved 2026-12-09
- **Goal:** MPE and one-way sensitivity as tools: MPE returns the desktop's answer and sensitivity matches published values on the test networks.
- **What it gives users:** Tools that show why a number is what it is, answering the top risk, confident wrong answers (design §8).
- **Must ship first (hard):** `core-new-queries` (do_query and MPE tools wrap the core query actions)
- **Comes after (soft):** `mcp-1.2.0`
- **Other prerequisites:** core #816 (PR #876); plug-ins P6: Noisy-MAX safe for non-GUI callers (#327); a headless MPE entry in the LPE plug-in (plug-ins P6, no issue yet); TL (inference numbers); #1003 mpe/map/lpe actions (LPE plug-in)
- **Milestones:**
    - M1 sensitivity: [#738](https://github.com/UnBBayes/unbbayes/issues/738 "MCP server: sensitivity tool (which numbers move the answer)"), [#1004](https://github.com/UnBBayes/unbbayes/issues/1004 "Design: one-way CPT sensitivity (math, output shape, reference cases) for TL review")
    - M2 most probable explanation: [#729](https://github.com/UnBBayes/unbbayes/issues/729 "MCP server: tools that explain a result (evidence impact, most probable explanation)")
    - M3 checked: [#1005](https://github.com/UnBBayes/unbbayes/issues/1005 "Reference tests for sensitivity and MPE against published results (Asia, Sprinkler, a textbook example) and MPE against the desktop's answer"), [#1006](https://github.com/UnBBayes/unbbayes/issues/1006 "Demo: 'why does the model say this?' transcript with sensitivity and MPE") — not filed yet: Release MCP 1.3.0: explanation tools: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

## Not planned

- No hosted, multi-user endpoint in mcp/ (web platform's job, #715, #851)
- No MCP-only tools: every tool is an action
- No switch to the Java MCP SDK before 3.0 (D4, #728)
- No Python learners inside the product; pgmpy and causal-learn are baselines only
- No advice or trading features; medical and market answers carry fixed safety wording
- Moved out 2026-12-09: download counts of the MCP assets and 'registry listing live' as a metric (adoption measures; the registry entry stays as release hygiene)
- Moved out 2026-12-09: outside issues or discussions that mention MCP (adoption measure, dropped)
- Moved out 2026-12-09: '5 clients verified live' target (replaced by a compatibility metric counting clients with a passing end-to-end check)
- A full Python re-implementation (growth plan, platform options: re-assess after the launch metrics)
