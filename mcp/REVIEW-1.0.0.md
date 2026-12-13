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

All in the `mcp-1.0.0-try-it/` folder (built locally on this Mac against core 4.48.85, Temurin 21.0.13.1):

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

1. **Checksums.** `cd mcp-1.0.0-try-it && shasum -a 256 -c SHA256SUMS`: three OK.
2. **The zip with Java.** Unzip `unbbayes-mcp-1.0.0-macos-aarch64.zip` somewhere new. Run
   `chmod -R u+w <folder> && xattr -dr com.apple.quarantine <folder>` once if macOS refuses (a file you copied, not one built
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

One page links everything: **<http://127.0.0.1:8770/hub/index.html>** (the tutorial, user guide, install guide and
demo in English and Portuguese, the what's-new pages, the news post in light and dark, the try-it files, the
2-minute final re-check and this file). Behind it: docs on port 8771 (`mkdocs serve` of this PR), the news
draft on 4391 (`astro dev` of site#17, `draft: true`) and the files on 8770.

If the servers are down, restart the preview servers from your local launch configuration.

## Review status

- **Release kit** (tutorial, user guide, install guide, demo, news post and pictures, EN and PT): reviewed and
  approved by Rommel on 2026-12-12 ("lgtm").
- **Final build:** he re-checks it (checksums, start with no log4j lines, 35 tools, the demo question) before
  the tag. The tag waits for his OK.

## Final build (rebuilt after the extension fix, #1525)

Built on the release branch with the core 4.48.85 jar inside; SHA-256 of the files Rommel re-checks:

```text
82235adf21c40a3524c36ba629f7da4a3a13a57d3551e8b507d29281e6659a09  unbbayes-mcp-1.0.0-macos-aarch64.zip
733663c45467ce9bf1f2badcac40430e5d833afeeea5423209d0ca2d857f5cde  unbbayes-mcp-1.0.0.zip
e24490c505350ec085bc0653faf0fd3afe77f4d8433d7997f86ed650e6f1d228  unbbayes-mcp-1.0.0.mcpb
```

`mcp/extension/check-mcpb.py` passes on this `.mcpb` (35 tools with the defaults and with no saved settings).
The clean-install step of the kit reads "from no saved extension settings".

## First-use evidence (Claude Desktop, macOS, 2026-12-12)

The rebuilt `.mcpb` (SHA-256 `e24490c5...1d228`, as in the table above) installed through Claude Desktop's own dialog
after the old UnBBayes extension was removed. Its saved settings file was then just `{"isEnabled": true}`: no saved
settings, and the extension was enabled.

`main.log` (the lines that matter, 16:49:13 local):

```text
Installing unsigned extension from .../unbbayes-mcp-1.0.0.mcpb
can_install check completed: canInstall: true
Enabling extension local.mcpb.unbbayes-contributors.unbbayes after installation
Successfully installed extension local.mcpb.unbbayes-contributors.unbbayes v1.0.0
Launching MCP Server: UnBBayes
```

There is no "has missing required configuration, not enabling automatically" (the 1.0.0 candidate before this fix logged it).
`mcp-server-UnBBayes.log`:

```text
[UnBBayes] [info] Server started and connected successfully
[UnBBayes] [info] Message from client: method="initialize" id=0
unbbayes-mcp 1.0.0: serving on stdio; allowed folders [~/Documents/UnBBayes]
[UnBBayes] [info] Message from server: id=0 result
[UnBBayes] [info] Message from client: method="tools/list" id=1
[UnBBayes] [info] Message from server: id=1 result
```

- The server started on its own and answered `tools/list`; the allowed folder is the default `~/Documents/UnBBayes`.
- **macOS Documents privacy prompt:** none appeared in the logs, but `~/Documents/UnBBayes` already existed on this
  machine, so the first creation of that folder was not exercised here.
- **Known, harmless:** the server logs one `[WARNING] ... plug-in folder not found at .../server/lib/plugins`.
  The build makes that empty folder, but the zip format drops empty folders. Fix for 1.0.1: ship a placeholder file in it.
- **Rommel's demo check (passed, 2026-12-12):** he asked the mammogram question in a new Claude Desktop chat. Claude
  answered through a "Used UnBBayes" tool row (no sandbox, no jar run): prior 1.0%, 7.8% after one positive test,
  41.2% after two, and said the network was open in UnBBayes as "Mammogram" but not saved yet. This is his re-check
  result; the go to publish ("push") is separate and still to come.
- The zip and the jlink bundle: the smoke test and the re-check page's step 2 (35 tools, version 1.0.0, 0 log4j lines).

## Dependencies of the release (no SNAPSHOT)

On `release/mcp-1.0.0`: `mcp/pom.xml` is `1.0.0`, pins the released core `4.48.85`, excludes `net.sf.jpf:jpf` (the
core's pom still asks for `1.5-SNAPSHOT`) and adds `org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1` from
`lib/repository` (git blob `9e84186`, byte-identical; SHA-1 `dfa8049d...` as in its `.sha1`). The enforcer
(`requireReleaseVersion`, `requireReleaseDeps`) runs in `validate` and passes. `mvn dependency:tree`:

```text
br.unb.cic:unbbayes-mcp:jar:1.0.0
+- br.unb.cic:unbbayes:jar:4.48.85:compile
|  +- com.formdev:flatlaf:jar:3.8:compile
|  +- com.formdev:flatlaf-extras:jar:3.8:compile
|  |  \- com.github.weisj:jsvg:jar:2.2.0:runtime
|  +- org.commonmark:commonmark:jar:0.21.0:compile
|  +- org.commonmark:commonmark-ext-gfm-tables:jar:0.21.0:compile
|  +- jaxme:jaxme2:jar:0.5.1:compile
|  +- jaxme:jaxme2-rt:jar:0.5.1:compile
|  +- jaxme:jaxmeapi:jar:0.5.1:compile
|  +- jaxme:jaxmejs:jar:0.5.1:compile
|  +- jaxme:jaxmexs:jar:0.5.1:compile
|  +- xalan:xalan:jar:2.7.0:compile
|  |  \- xml-apis:xml-apis:jar:1.0.b2:compile
|  +- log4j:log4j:jar:1.2.17:compile
|  +- org.apache.commons:commons-math3:jar:3.6.1:compile
|  +- cc.mallet:mallet:jar:2.0.8:compile
|  |  +- org.beanshell:bsh:jar:2.0b4:compile
|  |  +- jgrapht:jgrapht:jar:0.6.0:compile
|  |  +- net.sf.jwordnet:jwnl:jar:1.4_rc3:compile
|  |  |  \- commons-logging:commons-logging:jar:1.1.1:compile
|  |  +- net.sf.trove4j:trove4j:jar:2.0.2:compile
|  |  +- com.googlecode.matrix-toolkits-java:mtj:jar:0.9.14:compile
|  |  |  \- com.googlecode.netlib-java:netlib-java:jar:0.9.3:compile
|  |  |     \- net.sourceforge.f2j:arpack_combined_all:jar:0.1:compile
|  |  \- org.jdom:jdom:jar:1.1:compile
|  +- org.apache.commons:commons-csv:jar:1.5:compile
|  \- org.json:json:jar:20190722:compile
+- org.unbbayes.thirdparty:jpf:jar:1.5.0-unbbayes.1:compile
\- junit:junit:jar:4.12:test
   \- org.hamcrest:hamcrest-core:jar:1.3:test
```

Every zip has one JPF jar (`lib/jpf-1.5.0-unbbayes.1.jar`) and `lib/unbbayes-4.48.85.jar`; the packages workflow checks both.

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
