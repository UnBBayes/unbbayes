# Contributing

<!-- tutorial-test: unbbayes.docs.ContributingPageTest -->

This page takes you from a copy of the code to a pull request: build it, run the tests (also on a machine without a
display), and redo the pictures of the docs. The full rules are in [CONTRIBUTING.md](../../CONTRIBUTING.md).

*Em português: [Como contribuir](../pt/contribuir.md).*

!!! success "Checked by a test"
    `ContributingPageTest` runs the test of step 3 and compares its result with the output below. It also checks that
    the files, programs and pictures named here exist. The commands ran on macOS with JDK 21 on 2026-12-24. The Linux
    command is the one the project's own checks use.

## 1. Choose what to do

- Issues labelled [`good first issue`](https://github.com/UnBBayes/unbbayes/labels/good%20first%20issue) are small and say
  when they are done. The [mentored projects](../project/mentored-projects.md) are bigger and come with a mentor.
- Comment on the issue before you start, so that two people don't do the same work.
- If you found a problem that has no issue yet, open one first. Security problems are the exception: report them in
  private, as [SECURITY.md](../../SECURITY.md) explains.

## 2. Get the code

You need [Git](https://git-scm.com/), JDK 21 and [Maven](https://maven.apache.org/) 3. Fork
[the repository](https://github.com/UnBBayes/unbbayes) on GitHub, then clone your fork and start a branch:

```sh
git clone https://github.com/<your-user>/unbbayes.git
cd unbbayes
git switch -c fix/123-short-description
```

Use the number of your issue instead of `123`. To build UnBBayes and start it, see
[Build from the source code](../get-started/install.md#option-b-build-from-the-source-code).

## 3. Run the tests

Start with one test class. The first run also downloads the libraries, so it takes longer.

```sh
mvn -B test -Dtest=FirstNetworkPageTest
```

Near the end, Maven prints:

```text
Tests run: 12, Failures: 0, Errors: 0, Skipped: 0
```

Before you open a pull request, run them all. Some tests open UnBBayes windows, so the command depends on your computer:

| Your computer | Command |
|---|---|
| macOS, Windows, or Linux with a display | `mvn -q test` |
| Linux without a display (a server, a container) | `xvfb-run -a mvn -q test` |

`xvfb-run` gives the tests a virtual display. On Debian and Ubuntu, `sudo apt-get install xvfb` installs it. The tests on
GitHub run the same way.

A plug-in's tests are in its own folder under `modules/`; the command is in
[CONTRIBUTING.md](../../CONTRIBUTING.md#build-and-test).

## 4. Open the pull request

1. **A bug fix starts with a test** that fails without the fix. Say in the pull request that it failed before.
2. **Update the docs in the same pull request** when you change something a page describes. See
   [Contributing to the docs](../project/contributing-docs.md).
3. **Add a release note** for a feature or a bug fix: one small file in `release-notes/`, as its
   [README](../../release-notes/README.md) shows. Changes to tests, the build or the docs need none.
4. **Push your branch and open the pull request.** Name the issue in it (`Fixes #123`), and say what changed, why, and how
   you tested it.

If you aren't a member of the project, GitHub holds the checks of your pull request until a maintainer allows them, so it is
normal that nothing runs at first. The `PR labels` check asks for two labels. If you can't set labels, leave it red: a
maintainer adds them. Someone reviews every pull request before it is merged.

## 5. Redo the pictures of the docs

The pictures of the UnBBayes window are made by programs, so a change in the interface doesn't mean taking them by hand.
Each program in [`tools/docs-screenshots`](../../tools/docs-screenshots/README.md) starts UnBBayes, does the steps of a page,
and paints the window into a file after each step. This one makes the pictures of
[Your first Bayesian network](../get-started/first-network.md):

```sh
tools/docs-screenshots/capture.sh FirstNetworkTutorial examples/bn/net/asia.net docs/assets/tutorials/first-network
```

It takes about a minute, and writes the same five pictures for the light and the dark theme:

```text
light/01-open.png
light/02-table.png
light/03-compiled.png
light/04-xray.png
light/05-explaining-away.png
```

- Add `pt` at the end, and use the folder `docs/assets/tutorials/first-network-pt`, for the pictures of the Portuguese page.
- The program deletes the old `light` and `dark` folders first. Look at the new pictures before you commit them.
- On Linux without a display, put `xvfb-run -a` before the command.
- For a page about a plug-in, the program needs an UnBBayes folder with that plug-in in it. The
  [README](../../tools/docs-screenshots/README.md) shows how.

## Next steps

- [Architecture](architecture.md): where things are in the code.
- [Plug-ins: overview](plugins.md): write a plug-in instead of changing UnBBayes itself.
- Questions: ask in [GitHub Discussions](https://github.com/UnBBayes/unbbayes/discussions), in the Q&A category.
