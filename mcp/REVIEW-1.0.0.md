# MCP server 1.0.0: review package

For Rommel, to test on the morning of 2026-12-13. **Delete this file in the release commit.** Nothing
here tags, publishes or attaches anything: the tag, the GitHub release and the registry listings are
yours.

Built from `main` at c35b9578d plus this branch (the version, the changelog, the what's-new lines).
Core inside the server: `unbbayes-4.46.66-SNAPSHOT.jar` (what `main`'s pom says today; the release commit
sets the final numbers, see "Known issues").

## What is in 1.0.0

Full list, one row per issue: [`mcp/CHANGELOG.md`](CHANGELOG.md). In short:

- **35 tools**, one per action of the core's action layer, over stdio and over Streamable HTTP
  (bearer token), protocol revisions up to 2026-07-28 (#139, #186, #487, #724, #726).
- **Install without Maven** (#739): five zips (plain, needs Java 17+; and macOS Apple silicon, macOS
  Intel, Linux, Windows, each with its own Java) and the Claude Desktop extension `.mcpb` (#679, #1021).
- **Same numbers as the desktop**, checked by tests against the desktop engine (#1018) and independent
  oracles (#810); P(evidence) for influence diagrams with its uniform-decisions note (#936).
- **Reusable by the web editor**: `ToolBackend` and a public `handleLine` (#890; Web's `/mcp` uses it).
- **Demo**: medical base rates, EN and PT pages, scripted and tested (#741).
- Safety fix: calls are refused while a timed-out call still runs (#812).
- Done earlier in the release: #1017, #1019, #1020. Protocol 2026-07-28 (#726) is in `main` already
  and ships here although the issue sits in mcp-1.1.0.

## What is left for you

1. **#739, the attach step.** Attach the five zips and the `.mcpb` to the `mcp-1.0.0` GitHub release
   (build with `tools/release/mcp/package.sh`, or take the *MCP packages* workflow artifact of the
   release commit) and publish `SHA256SUMS`. Then change the "Status" note in
   `docs/developer/mcp-server.md` §1 (it still says no zip is attached) and the same sentence in
   `docs/pt/servidor-mcp.md` if it has one.
2. **#1313, registry listings.** Needs your accounts: write `server.json` with the real `.mcpb` URL and
   `shasum -a 256`, validate it, submit it with `mcp-publisher` as the UnBBayes org (steps in
   `docs/developer/mcp-server.md`, "MCP registry"), then Smithery, Glama and mcp.so.
3. **#1314, the agent demo.** Needs your accounts too: record an agent answering a gallery-model question
   with exact numbers through UnBBayes MCP. The scripted medical demo (#741) is the fallback.
4. **Tag and release.** Tag name in the draft news post: `mcp-v1.0.0` (like `web-v…`); the issue text
   says `mcp-1.0.0`. Pick one and make `news/2026-12-mcp-1-0.md` agree.
5. **Merge the two PRs when you publish:** this one (docs and what's-new go live on merge) and the
   home-site one (a draft post: set `date`, flip `draft: false`).

## Try it: files

All in `~/Developer/unbbayes/mcp-1.0.0-try-it/` (built locally on this Mac, Temurin 21.0.13.1):

| File | Size | Smoke test |
|---|---|---|
| `unbbayes-mcp-1.0.0.zip` (needs Java 17+) | 15 MB | passed with the system Java |
| `unbbayes-mcp-1.0.0-macos-aarch64.zip` (Java inside) | 48 MB | passed with `--no-system-java` |
| `unbbayes-mcp-1.0.0.mcpb` (Claude Desktop) | 15 MB | unpacked; launcher starts and answers `initialize` |
| `SHA256SUMS` | | |

The smoke test (`tools/release/mcp/smoke-test.sh`) checks `initialize`, `tools/list` (35 tools),
`open_network` and `query`. The macOS Intel, Linux and Windows zips are **not** built here: the *MCP
packages* workflow on this PR builds them and starts each one on its own system.
The server's own tests (`mvn -f mcp/pom.xml test`): 85 run, 0 failures, 2 skipped.

## Test list (about 20 minutes)

1. **Checksums.** `cd ~/Developer/unbbayes/mcp-1.0.0-try-it && shasum -a 256 -c SHA256SUMS`: three OK.
2. **The zip with Java.** Unzip `unbbayes-mcp-1.0.0-macos-aarch64.zip` somewhere new. Run
   `xattr -dr com.apple.quarantine <folder>` once if macOS refuses (a file you copied, not one built
   here, may be flagged), then `<folder>/unbbayes-mcp --help`. Expect the usage text and no Java install needed.
3. **Claude Code.** `claude mcp add unbbayes -- <folder>/unbbayes-mcp --root ~/bayes-networks`, start
   `claude`, run `/mcp`: `unbbayes` connected, 35 tools.
4. **The demo question.** In Claude Code, ask: *"My mammogram came back positive. 1% of women screened
   have cancer, it finds 80% of cancers, 9.6% of healthy women also test positive. How likely is cancer?
   And with a second independent positive test?"* Expect about **7.8%** and **41.2%**, quoted from tool results.
5. **An existing network.** Ask it to open `examples/bn/net/asia.net` (copy it into `--root` first),
   enter `X = yes` (the X-ray node is `X`, states yes/no) and report the beliefs; compare with the desktop's bars on the same evidence.
6. **An influence diagram.** Same with `oil-wildcatter.net`: ask for the expected utility of each
   decision, and the probability of the evidence. The answer must say P(evidence) assumes the undecided
   decisions are chosen uniformly at random (#936).
7. **Claude Desktop extension.** Open `unbbayes-mcp-1.0.0.mcpb` (double-click or Settings, Extensions),
   install, choose a folder for your networks, start a new chat and repeat step 4. The extension needs Java 17+ on the
   computer (it carries none; the manifest says so); note whether the install dialog shows the icon, name and version 1.0.0.
8. **Docs.** With the previews below running (or `mkdocs serve`): read the install guide, the PT page and
   the demo page; check that every command in the guide's section 1 matches what you did in steps 2 and 3.
9. **News draft.** Read the post in both themes; check the claims against what you saw ("35 tools", "no
   Java if you don't have it", "does not do yet").
10. *(optional)* **HTTP mode.** `<folder>/unbbayes-mcp --http --root ~/bayes-networks` and check the token
    line it prints (design: `docs/developer/mcp-server.md`, HTTP section).

## Previews (local, while this session's servers run)

- Docs: <http://127.0.0.1:8765/unbbayes/developer/mcp-server/>, PT: <http://127.0.0.1:8765/unbbayes/pt/servidor-mcp/>,
  demo: <http://127.0.0.1:8765/unbbayes/developer/mcp-demo-medical/>, what's new:
  <http://127.0.0.1:8765/unbbayes/project/whats-new/> (the MCP bullet is under "For developers").
- News draft: <http://127.0.0.1:4391/news/2026-12-mcp-1-0/> (home-site PR, `draft: true`, so it is only
  visible in the dev server).

If the servers are down in the morning, restart them (two terminals; the docs one needs the venv
with `docs/requirements.txt`, here at `/private/tmp/claude-501/s/697134076046/scratchpad/venv`, or make
your own with `python3 -m venv .venv && .venv/bin/pip install -r docs/requirements.txt`):

```sh
# docs: the checkout of PR 1432
cd ~/Developer/unbbayes/git/wt-mcp-pkg && /private/tmp/claude-501/s/697134076046/scratchpad/venv/bin/mkdocs serve -a 127.0.0.1:8765
# news draft: the home-site checkout of site#17 (node_modules is installed there)
cd ~/Developer/unbbayes-site-mcp-news && npx astro dev --host 127.0.0.1 --port 4391
```

Then open the news post at <http://127.0.0.1:4391/news/2026-12-mcp-1-0/> and the docs at the links above.

## Known issues

- **Core version in the bundle.** The zips carry the core built from `main` (`4.46.66-SNAPSHOT`, as
  its pom says), not a published core jar. Fine to test; the release commit should build against the
  versions in `tools/release/versions.txt`, and the MCP packages workflow does that on the tag.
- **Only the macOS Apple silicon zip and the `.mcpb` were run on this Mac.** Intel, Linux and Windows
  are covered by CI only (the macOS Intel runner is `continue-on-error`: hosted macOS runners were
  often unavailable, see the workflow).
- **Quarantine.** Files downloaded from GitHub are flagged by macOS; the zips are not signed or
  notarized. The guide gives the `xattr` command. The `.mcpb` goes through Claude Desktop's own check.
- **Not in the registries yet** (#1313), and the docs' status note still says no zip is attached (step 1 above).
- **The `.mcpb` needs Java 17+** on the computer; only the per-system zips carry Java. Say so in the guide and the post.
- **Harmless stderr warning** on every start: "plug-in folder not found at .../lib/plugins. No plug-in will be loaded." It does not touch the stdio stream; Claude Desktop's log shows it. Fix later (create `lib/plugins` in `package.sh`).
- **`"network": null`** in a tool call is refused as an unknown network (#1202, open, fix in 1.1.0; its test is `@Ignore`d). Leave the argument out and retry.
- **Out of scope for 1.0:** structure learning and the plug-ins (MEBN, OOBN...) stay in the desktop program.
- The remote branch `test/741-medical-demo` is a stray from a wrong push; it can be deleted.
