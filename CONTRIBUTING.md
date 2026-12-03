# Contributing to UnBBayes

## Where changes go

The canonical source is **Subversion on SourceForge**
(<https://sourceforge.net/projects/unbbayes/>; see `<scm>` in `pom.xml`).
This GitHub repository is a mirror. The maintainers have **not decided**
whether development moves to GitHub, so a pull request merged here may still
have to be carried over to SVN by a maintainer. Open pull requests and the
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
`-d` prints debug output that often helps. `pom.xml` names the SourceForge
tracker as the project's issue tracker; the work on this mirror so far has
been tracked in GitHub issues.

## Pull requests

The conventions used so far on this mirror:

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
