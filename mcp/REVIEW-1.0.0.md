# MCP server 1.0.0: review package

For Rommel, to test on the morning of 2026-12-13. **Delete this file in the release commit.** Nothing
here tags, publishes or attaches anything: the tag, the GitHub release and the registry listings are
yours.

Built from `main` plus this branch (the version, the changelog, the what's-new lines). **Core inside the
server: the released 4.48.85** (`unbbayes-4.48.85.jar` in `lib/`; pinned on the release branch, see "Known issues"). The tag will be
**`mcp-v1.0.0`** (like `web-v…`).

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

Only this: **test (list below), then say "push".** The order, as the TL set it (#1471):

1. This PR merges first (main stays on `1.0.0-SNAPSHOT` and core `4.49.0-SNAPSHOT`).
2. `release/mcp-1.0.0` is cut from main after that, so it contains this PR's docs. A release commit
   removes `REVIEW-1.0.0.md`, sets `mcp/pom.xml`, `McpServer.SERVER_VERSION` and web's `unbbayes.mcp.version`
   to `1.0.0` where needed, and pins `unbbayes.version` to the released core `4.48.85` (on the branch only).
3. MCP 1.0 is the next release published from main; the docs deploy from the `mcp-v1.0.0` tag.

On your "push" the MCP team runs the publish steps:

1. tag `mcp-v1.0.0` on the release branch head and create the GitHub release;
2. attach the five zips, the `.mcpb` and `SHA256SUMS` (#739) from the `mcp-v1.0.0` tag's *MCP packages* run
   (all built against core 4.48.85; the Mac-built files are only for your local test);
3. change the "Status" note in `docs/developer/mcp-server.md` §1 and its PT twin;
4. merge the home-site PR (set the post's `date`, `draft: false`), then merge the release branch's
   version commits back to main without the core pin.

Not part of 1.0, **after publishing** and moved to mcp-1.1.0 because they need your accounts: **#1313**
(registry listings: `server.json` with the real `.mcpb` URL and `shasum -a 256`, `mcp-publisher`, then
Smithery, Glama, mcp.so) and **#1314** (the agent demo).

## Try it: files

All in `~/Developer/unbbayes/mcp-1.0.0-try-it/` (built locally on this Mac against core 4.48.85, Temurin 21.0.13.1):

| File | Size | Smoke test |
|---|---|---|
| `unbbayes-mcp-1.0.0.zip` (needs Java 17+) | 15 MB | passed with the system Java |
| `unbbayes-mcp-1.0.0-macos-aarch64.zip` (Java inside) | 48 MB | passed with `--no-system-java` |
| `unbbayes-mcp-1.0.0.mcpb` (Claude Desktop) | 15 MB | unpacked; launcher starts and answers `initialize` |
| `SHA256SUMS` | | |

The smoke test (`tools/release/mcp/smoke-test.sh`) checks `initialize`, `tools/list` (35 tools),
`open_network` and `query`. The macOS Intel, Linux and Windows zips are **not** built here: the *MCP
packages* workflow on this PR builds them and starts each one on its own system.
The server's own tests (`mvn -f mcp/pom.xml test`): 85 run, 0 failures, 2 skipped (against core 4.48.85).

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
   install (no folder question: the default is `~/Documents/UnBBayes`, made on the first start; check it exists and that the
   assistant cannot open a file in `~/Documents` outside it), start a new chat and repeat step 4. Change the folder under Settings → Extensions →
   UnBBayes → "Networks folder"; the Read-only switch is there too. The extension needs Java 17+ on the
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

- **Claude may not call UnBBayes.** In Rommel's Claude Desktop test, Claude answered the mammogram
  question from its own knowledge and made no tool call (0 calls; Claude Desktop, the `.mcpb`, 2026-12-12). For 1.0 the install guide (EN, PT) tells users
  to ask ("use UnBBayes") or to add "For probability questions, use the UnBBayes tools." to their
  preferences or project instructions. The real fix is in mcp-1.1.0: #1494 (`bayes_update`, a
  question-shaped tool; the posterior comes from UnBBayes inference on a two-node network), #1495 (tool
  descriptions that say when to use each tool, sharper server instructions; folds in #1254) and #1496
  (a tool-selection eval of about 30 prompts, in Claude Desktop and Claude Code, before and after).
- **Core in the bundle** is the released 4.48.85 in all six files. The pin (`unbbayes.version` in `mcp/pom.xml`) is on `release/mcp-1.0.0` and its tag only (main stays on the SNAPSHOT, #1471). There the MCP packages workflow builds that core from its tag `v4.48.85` (it is not on Maven Central) and fails if a zip lacks `lib/unbbayes-4.48.85.jar`. The files to attach come from the `mcp-v1.0.0` tag's run (five zips, the `.mcpb`, `SHA256SUMS`); the Mac-built files in the try-it folder are only for your local test. On main the same workflow builds the check zips against main's core.
- **Only the macOS Apple silicon zip and the `.mcpb` were run on this Mac.** Intel, Linux and Windows
  are covered by the MCP packages workflow (green on the earlier head; the run for the final head is the one to cite) (the macOS Intel runner is `continue-on-error`: hosted macOS runners were
  often unavailable, see the workflow).
- **Quarantine.** Files downloaded from GitHub are flagged by macOS; the zips are not signed or
  notarized. The guide gives the `xattr` command. The `.mcpb` goes through Claude Desktop's own check.
- **Not in the registries yet** (#1313, after publishing), and the docs' status note still says no zip is attached (publish step 3).
- **The `.mcpb` needs Java 17+** on the computer; only the per-system zips carry Java. Say so in the guide and the post.
- The stderr warning about `lib/plugins` is fixed: the zips now carry an empty `lib/plugins` folder (checked: none on `open_network`). The `.mcpb` packer drops empty folders, and it printed no warning either.
- **`"network": null`** in a tool call is refused as an unknown network (#1202, open, fix in 1.1.0; its test is `@Ignore`d). Leave the argument out and retry.
- **Out of scope for 1.0:** structure learning and the plug-ins (MEBN, OOBN...) stay in the desktop program.
- The remote branch `test/741-medical-demo` is a stray from a wrong push; it can be deleted.
