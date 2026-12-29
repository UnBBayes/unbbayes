# Contributing to UnBBayes

Thank you for helping. Everyone taking part in the project follows the
[Code of Conduct](CODE_OF_CONDUCT.md) (Contributor Covenant 2.1).

**Where to start.** Issues labelled
[`good first issue`](https://github.com/UnBBayes/unbbayes/labels/good%20first%20issue)
are small, standalone and come with a done-when. Bigger pieces of work with a
mentor are on the
[mentored projects](docs/project/mentored-projects.md) page. Comment on an issue before you
start, so that two people don't do the same work.

**Questions.** Ask in [GitHub Discussions](https://github.com/UnBBayes/unbbayes/discussions), in the Q&A category: a question
there helps the next person too. Ideas that aren't ready to be an issue go in its Ideas category.
The SourceForge mailing lists and forums are retired (#1954).

**Security problems.** Don't post them in public: report them privately, as
[SECURITY.md](SECURITY.md) explains (Security tab → Report a vulnerability).

## Where changes go

This GitHub repository is the official home of UnBBayes: the maintainers
agreed in December 2026 to move development here from Subversion on
SourceForge, whose full history (trunk, branches and tags) has been imported.
Send changes as pull requests here; do not commit to the SourceForge SVN,
which is kept for now only as a read-only archive. Open pull requests and the
order to review them in are listed in issue
[#97](https://github.com/UnBBayes/unbbayes/issues/97).

## Build and test

You need JDK 21 or later and Maven (3.9 works). The core is compiled
for Java 21; the plug-ins move to it with their versions for Core 5.0.

```sh
mvn -q -DskipTests package   # compile and build target/unbbayes-<version>.jar
xvfb-run -a mvn -q test      # run the tests on Linux without a display
mvn -q test                  # on a desktop (macOS, Windows, Linux with a display)
```

Some tests open Swing windows, so on a headless Linux machine run them under
`xvfb-run`. On `main` at the time of writing, `xvfb-run -a mvn test` runs 115
tests with 0 failures and 1 skipped, in about 15 seconds once dependencies
are downloaded. To build a runnable zip, see "Build" in [README.md](README.md).

Other parts of the repository have their own checks:

```sh
# one plug-in module (add xvfb-run -a on a headless Linux machine)
mvn -q install -DskipTests && mvn -B test -f modules/pom.xml -pl <module> -am \
  -Dsurefire.failIfNoSpecifiedTests=false
# the documentation site: --strict fails on broken links
pip install -r docs/requirements.txt && mkdocs build --strict
```

CI runs the same checks on every pull request; `build` and `headless` must
pass before a PR can merge.

## Code style

- Follow the style of the file you are editing (tabs, brace placement,
  Javadoc).
- **Line endings are mixed.** About half of the Java files use CRLF and the
  rest LF, and there is no `.gitattributes`. Keep each file's existing line
  endings so diffs only show real changes: set your editor to preserve them
  and use `git config core.autocrlf false`. Check a file with
  `git ls-files --eol <path>`. Do not convert files in an unrelated change.
- Sources are UTF-8 (`project.build.sourceEncoding`).
- User-visible text goes in the resource bundles (for example
  `unbbayes/gui/resources/GuiResources.java` and its `_pt` variant), not in
  the code.

## Reporting bugs

Open an issue with: what you did (steps, and the network file if you can
share it), what you expected, what happened (stack trace or screenshot),
and the UnBBayes version, Java version and operating system. Running with
`-d` prints debug output that often helps. Issues are tracked on GitHub;
the old SourceForge tracker is being migrated (#187).

## Pull requests

The conventions used in this repository:

1. **Issue first.** Open (or find) an issue describing the problem or
   feature, and reference it in the PR title or body (`Fixes #123`).
   One issue per change keeps PRs small.
2. **Failing test first.** For a bug, add a test that fails on `main` and
   passes with the fix; say in the PR that it failed before.
3. **PR description:** what changed and why, how it was tested (commands
   and test counts before and after), and a **"Revisit"** section listing
   decisions the reviewer may want to change and anything not verified.
4. **Stacked PRs.** When a change builds on another open PR, base it on that
   PR's branch rather than `main`, and say so in the body. Issue #97 lists
   the stacks in merge order.
5. Keep `mvn -DskipTests package` and the test suite passing on every
   commit.
6. Code is contributed under the project's license, the GNU LGPL v3
   (`LICENSE.txt`).
7. **Review.** Every PR is reviewed before it merges, and a PR that changes
   what a page under `docs/` describes updates that page in the same PR (see
   [Contributing to the docs](docs/project/contributing-docs.md)). The PR
   template has the checklist.

### PR labels check

Every pull request needs two labels, or the `PR labels` check
([`.github/workflows/pr-labels.yml`](.github/workflows/pr-labels.yml)) fails and says which one is missing:

- a **gate**: `gate:auto` (merges when CI is green and the team's reviewer approves), `gate:tl` (also needs the Uber TL:
  big or risky changes) or `gate:rommel` (a major direction change, waits for Rommel);
- a **project**: `project:core`, `project:web`, `project:mcp`, `project:python`, ... so the PR goes to that team's reviewer.

Add the label on the PR page and the check re-runs by itself. PRs opened by Dependabot are exempt.

### Fast PR checks

Every pull request runs three quick jobs (about 30 seconds each) in
[`.github/workflows/checks.yml`](.github/workflows/checks.yml), before the
long build. Run them locally the same way. They need Python 3.11 or later and
nothing else:

```bash
python3 tools/checks/private_paths.py --base origin/main
python3 tools/checks/doc_links.py --base origin/main
python3 tools/checks/release_kit.py --base origin/main
python3 tools/checks/security_manager.py     # always reads every file
python3 tools/checks/plugin_imports.py       # always reads every plug-in
python3 tools/checks/log4j1.py               # always reads every pom.xml
python3 tools/checks/plugin_api.py packages  # always reads every plug-in's sources
python3 tools/checks/plugin_pages.py --all      # the texts of the plug-ins' pages, plugin-pages/
python3 -m unittest discover tools/checks    # the checks' own tests
```

`--base` checks only what your branch changes; `--all` checks every file, as
the runs on `main` do. Each failure prints `file:line: problem`, and on GitHub
it also shows next to the line in "Files changed".

| Job | Fails when | How to fix it |
|---|---|---|
| `private-paths` | A line you add holds a private local path: someone's home folder (`/Users/<name>/`, `C:\Users\<name>\`), a macOS temporary folder (`/private/tmp`, `/var/folders/…`) or a private workspace name. It also fails on a secret: GitHub, AWS, Anthropic, OpenAI, Slack or Google keys, or a private-key block. | Use a relative path or a placeholder user: `/Users/you/…` is allowed. For a secret, **revoke it first**, then remove it. Deleting the line doesn't undo the leak, because it stays in the history. The log names the kind of secret, never its value. |
| `private-paths` (SecurityManager) | Java code names `SecurityManager` or `AccessController`, or a launch script, pom or property file turns a security manager on (`java.security.manager`, `org.osgi.framework.security`). Java 24 removed it (#1437). | Remove the use. Comments don't count. |
| `private-paths` (plug-in imports) | A plug-in that ships doesn't import the core with a version and `match="compatible"`, or an entry of the list of exceptions is no longer needed (#3167). | Write the import as in [Say which core your plug-in needs](docs/developer/plugins.md#say-which-core-your-plug-in-needs), and take the plug-in off the list. |
| `private-paths` (plug-in API) | A plug-in in `modules/` or `plugins/` uses a package of the core that isn't on the list in `tools/checks/plugin_api.toml` (#1048). | Add the package to the list: from then on its public classes can't change in a way that breaks plug-ins. |
| `build` (Plug-in API against the last release) | A public or protected class, method, field or extension point that plug-ins use is gone or changed since the last release (#1048). Try it with `mvn -DskipTests package` and `python3 tools/checks/plugin_api.py compare --jar target/unbbayes-<version>.jar`. | Keep the old one beside the new one, marked `@Deprecated`. If the next major should drop it, add it to `accepted` with the reason the check prints, its issue and what to use instead. |
| `doc-links` | A relative link or `#anchor` in a Markdown file you changed outside `docs/` doesn't resolve. Anchors follow GitHub's rule: the heading in lower case, punctuation dropped, spaces turned into `-`. Also fails when your PR touches the docs site and `mkdocs build --strict` fails. | Fix the path or the heading text. For the docs site, run `mkdocs build --strict` locally (see [Build and test](#build-and-test)). |
| `release-kit` | A `REVIEW*.md` file you changed has no **Release kit** section, leaves out a kit item, or says "not applicable" without a reason. The items are what's-new and changelog, tutorial, user guide or reference docs, news post, screenshots and worked examples, try-it build, test list and review hub. | Add one line per item saying where it is, or "Not applicable:" followed by why. |
| `release-checks` (version steps) | A next version in `tools/release/versions.txt` is neither what that component last shipped nor one [versioning.md §4](docs/design/versioning.md) step above it. Shipped means its line at the last core tag `v<x.y.z>`, a final `pom.xml` version at a final tag since, such as `learning-v1.15.0` (#2073), or a final `pom.xml` version on a cut release branch such as `release/mebn-1.23.0`, tagged or not (#2849). If a release is abandoned after its cut, delete its branch. | Count from the shipped number: one feature or more raises the minor and resets the patch (`1.1.3` → `1.2.0`); fixes alone raise the patch (`1.1.3` → `1.1.4`). Run `python3 tools/release/check_version_steps.py` locally after `git fetch --tags`. |

**Exceptions are listed in one place:
[`tools/checks/allowlist.toml`](tools/checks/allowlist.toml).** Each entry
gives its reason: placeholder user names, exact snippets, and legacy data files
whose saved paths are part of the model. Keep entries narrow, and get them
reviewed like code. Secrets have no exceptions. On `main`, each check also
fails when an allow-list entry no longer matches any file, so the list
shrinks as files go.

## Agent attribution

Much of the work here is done by AI agents (Claude Code sessions), reviewed by
other agents and by the maintainers; [AGENTS.md](AGENTS.md) and
[the agent-team page](docs/developer/agent-team.md) describe how they work. So
that a reader can always tell who or what wrote a change:

- **Commits** written with an AI assistant end with a `Co-Authored-By:`
  trailer naming the model, for example
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **Pull requests** opened by an agent say which role wrote them in an
  `Agent-Role:` line (`hunter`, `implementer`, `reviewer` or `uber-tl`), end
  with a "Generated with Claude Code" line, and carry the session's label
  (`claude-mac` or `claude-cloud`).
- **Bugs** found by agents are labelled `bot-found`.

Human contributors are welcome to use AI tools too. Add the same trailer to
the commits, and say so in the PR. You stay responsible for the change: run
the tests and read the diff before you ask for review.

## Names and versions

**Version numbers.** Every component (the core and each plug-in) is numbered
`major.features.bugs`, as `README.txt` ("CREATING A RELEASE") describes:
`features` and `bugs` count every feature added and every bug fixed since the
component's first release, so the number says how much changed. The items
behind each number are in the component's `RELEASE.txt` (the core's in the
root, a plug-in's in its module); the core's are also in
`src/changes/changes.xml`. Changes that only touch tests, the build, CI or the
docs are not counted.

- On `main`, versions end in `-SNAPSHOT` and carry the number of the next
  release.
- `tools/release/versions.txt` lists the next version of every component, and
  `tools/release/set_versions.py` writes them into the poms, the plug-in
  manifests (`plugin.xml` jar paths) and `application.properties`
  (`python3 tools/release/set_versions.py tools/release/versions.txt --suffix=-SNAPSHOT`).
  Run it after every change to `versions.txt`: the Build fails when a pom's own version is not
  its `versions.txt` number (`--check-poms`, #2874).
- A pull request with a feature or a bug fix adds a small file in
  `release-notes/`, for example `release-notes/unbbayes/2905.fix.md`, and
  leaves `RELEASE.txt`, `changes.xml` and `versions.txt` alone (#2797;
  `release-notes/README.md` has the format). The release step writes the
  entries and works out the next version. Before a
  release, `tools/release/notes_check.py` lists the fixes merged since the last
  tag that have no line (README.txt, "CREATING A RELEASE", step 2b; #1101).
- A plug-in that did not change keeps its number. Its ZIP is still rebuilt
  against the current core.

**Releases and tags.** A release ships the core and the plug-in ZIPs together.

| What | Name | Example |
|---|---|---|
| Release tag (core version) | `vX.Y.Z` | `v4.37.52` |
| Release candidate | `vX.Y.Z-rcN`, a GitHub pre-release | `v4.37.52-rc1` |
| Release branch | `release/X.Y.Z` | `release/4.37.52` |
| Core download | `unbbayes-X.Y.Z.zip`, with `unbbayes.jar` inside | `unbbayes-4.37.52.zip` |
| Plug-in download | `<artifactId>-<version>-dist.zip` | `unbbayes.prs.mebn-1.20.18-dist.zip` |
| Old SourceForge files (#190, #194) | `core-`, `plugin-<name>-`, `framework-` prefixes, "(legacy)" in the title | `core-4.22.18` |

On a release branch the versions lose `-SNAPSHOT`, and the core alone gets
`-rcN` while it is a candidate
(`set_versions.py tools/release/versions.txt --core-suffix=-rc1`). A fix found
in a candidate goes to `main` first, with its `RELEASE.txt` line and number,
and is then cherry-picked, so the final number counts it. The next candidate
therefore carries the new number and starts again at rc1 (after four fixes,
`v4.37.52-rc1` is followed by `v4.37.56-rc1`).

**Branches and pull requests.** Branches are named `<kind>/<issue>-<words>`,
with kind `feat`, `fix`, `docs`, `test`, `build` or `ci`
(`fix/438-evidence-decimal-separator`). PR titles say what changes, in the
imperative, and end with the issue: `Help opens the docs site (#449)`. An
item of the imported backlog keeps its id in front
(`LEARN-05: EM for missing data converges on every state (#363)`).
