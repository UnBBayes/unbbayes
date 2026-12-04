# Contributing to UnBBayes

## Where changes go

This GitHub repository is the official home of UnBBayes: the maintainers
agreed in December 2026 to move development here from Subversion on
SourceForge, whose full history (trunk, branches and tags) has been imported.
Send changes as pull requests here; do not commit to the SourceForge SVN,
which is kept for now only as a read-only archive. Open pull requests and the
order to review them in are listed in issue
[#97](https://github.com/UnBBayes/unbbayes/issues/97).

## Build and test

You need a JDK (the code targets Java 8; JDK 21 works) and Maven
(3.9 works).

```sh
mvn -q -DskipTests package   # compile and build target/unbbayes-<version>.jar
xvfb-run -a mvn -q test      # run the tests on Linux without a display
mvn -q test                  # on a desktop (macOS, Windows, Linux with a display)
```

Some tests open Swing windows, so on a headless Linux machine run them under
`xvfb-run`. On `main` at the time of writing, `xvfb-run -a mvn test` runs 115
tests with 0 failures and 1 skipped, in about 15 seconds once dependencies
are downloaded. To build a runnable zip, see "Build" in [README.md](README.md).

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
  After a change that counts as a feature or a bug fix, add it to the
  component's `RELEASE.txt` and raise its number in `versions.txt`.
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
