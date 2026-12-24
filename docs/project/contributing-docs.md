# Contributing to the docs

The documentation lives in this repository, next to the code it describes, and is reviewed in pull
requests like the code. This page says how to build it, where each page goes, and the one rule that keeps
it current. For the code, start with [Contributing](../developer/contributing.md); the full rules are in
[CONTRIBUTING.md](../../CONTRIBUTING.md).

## The rule: update the docs in the same PR

**A pull request that changes something a page describes updates that page in the same pull request.**
That includes menu and button labels, shortcuts, dialogs, command-line options, file formats and what they
keep, algorithm names, build steps, and numbers quoted from UnBBayes. If no page describes the change, say
so: the pull request template has a checkbox, *Docs updated (or not needed)*.

To find the pages that mention something, search `docs/` for the label, class or option you changed, for
example `grep -rn "Propagate evidence" docs/`.

The docs site goes live only when a release is published, not on every merge: see
[When the docs go live](../developer/docs-on-release.md).

## Build the site locally

The site is built with [MkDocs](https://www.mkdocs.org/) and the
[Material](https://squidfunk.github.io/mkdocs-material/) theme. You need Python 3.11.5 or later
(the pinned Material version requires it; CI uses 3.13).

```sh
python3 -m venv .venv
. .venv/bin/activate                     # on Windows: .venv\Scripts\activate
pip install -r docs/requirements.txt
mkdocs serve                             # http://127.0.0.1:8000/, reloads on save
mkdocs build --strict --site-dir site    # what CI runs: any warning fails
```

`--strict` fails on a broken link to another page, a missing `#anchor`, a page missing from the nav, or a
link to a repository file that does not exist. The pull request's Docs workflow run also uploads the built
site as an artifact (`docs-site`) you can download and open.

## Where pages live

| Section | Folder | What goes there |
|---|---|---|
| Get started | `docs/get-started/` | Install, first network. Portuguese versions in `docs/pt/`. |
| User guide | `docs/user-guide/` | The editor and its tools, for people who use the GUI. |
| Modelling | `docs/modelling/` | MEBN/PR-OWL, learning, sampling. |
| Developer | `docs/developer/` | API, plug-ins, building and debugging. |
| Reference | `docs/reference/` | File formats, algorithms, command-line options. |
| Project | `docs/project/` | History, licence, this page. |
| Wiki copy | `docs/wiki/` | The pages copied from the SourceForge wiki, now edited here; see [below](#the-wiki-pages). |

- A new page is added to `nav` in [`mkdocs.yml`](../../mkdocs.yml) and to its section's `index.md`.
- Write plain Markdown that also reads well on github.com. Link to other pages with relative `.md` paths
  (`../reference/file-formats.md`) and to repository files with relative paths
  (`../../examples/bn/net/asia.net`). The build hook
  [`tools/mkdocs/repo_links.py`](../../tools/mkdocs/repo_links.py) turns the latter into links to the file
  on `main` on github.com, and fails the build if the file does not exist.
- The Portuguese pages (`docs/pt/`) translate the Get started pages. Change both in the same PR.
- Describe what is on `main`, not what an open PR will add. If a PR changes behaviour, it changes the page.

## What CI checks

The Docs workflow ([`.github/workflows/docs.yml`](../../.github/workflows/docs.yml)) runs:

- **`mkdocs build --strict`** on every push and pull request that touches the docs, the workflow, or the
  files the pages link to (Java sources, resource bundles, `examples/`), and **every Monday**. So renaming a
  source file that a page links to fails the build of that PR, or at the latest of the next weekly run.
- **An external link check** with [lychee](https://lychee.cli.rs/), weekly and when run by hand
  (*Actions > Docs > Run workflow*). It does not run on pull requests, so a site that is down for a day does
  not block anybody. When the weekly check fails, it opens an issue titled *Docs: broken external links*,
  or comments on it if it is already open. Fix the link, or, if a site only blocks automated clients, add
  it to [`.github/lychee.toml`](../../.github/lychee.toml) with a comment saying why.
- **No new SourceForge links** ([#1123](https://github.com/UnBBayes/unbbayes/issues/1123)), on every push and
  pull request with the build. Releases, issues and docs are on GitHub now, so
  [`tools/docs/check_sourceforge_links.py`](../../tools/docs/check_sourceforge_links.py) fails, with
  `file:line`, on any `sourceforge.net` or `sf.net` link in `docs/`, `README.md` or `mkdocs.yml` that its
  `ALLOW` list does not cover. The list keeps history and attribution (the wiki pages' **Source:** lines,
  `docs/project/sourceforge/`), older versions up to 4.22.18 and files with no GitHub copy yet
  ([#190](https://github.com/UnBBayes/unbbayes/issues/190)). Link to
  [GitHub Releases](https://github.com/UnBBayes/unbbayes/releases) instead; if a link really must stay, add
  an entry with its reason. An entry that no longer matches a link also fails, so remove it with the link.
  Run it locally with `python3 tools/docs/check_sourceforge_links.py`.
- **Executable examples** in the Java tests. Numbers a page quotes from UnBBayes are recomputed by a test
  that names the page, so a change in the numbers fails `mvn test` and says which page to update:
  [`FirstNetworkPageTest`](../../src/test/java/unbbayes/docs/FirstNetworkPageTest.java) checks every
  probability on [Your first Bayesian network](../get-started/first-network.md) and its Portuguese version.
  When you quote new numbers, add them to a test like it.

A merge doesn't publish the site; a release does. See [When the docs go live](../developer/docs-on-release.md).

## Screenshots

The pictures of the UnBBayes window are made by the programs in
[`tools/docs-screenshots`](../../tools/docs-screenshots/README.md), not by hand, so one command redoes a page's pictures
after a change in the interface. See
[Redo the pictures of the docs](../developer/contributing.md#5-redo-the-pictures-of-the-docs).

## The wiki pages

The pages in `docs/wiki/` are a copy of the
[SourceForge wiki](https://sourceforge.net/p/unbbayes/wiki/browse_pages/), made in #145 by
[`tools/wiki-import/import_wiki.py`](../../tools/wiki-import/import_wiki.py) and updated by hand for `main` in
[#150](https://github.com/UnBBayes/unbbayes/issues/150). Since #150 they are **frozen**: the files in the
repository are the source of truth.

- **Edit them directly**, like any other page. The `<!-- frozen: edited by hand ... -->` comment at the top of
  each file tells the importer never to overwrite it; keep it.
- While the SourceForge wiki is still open, `python3 tools/wiki-import/import_wiki.py --dry-run` reports pages
  edited on SourceForge after they were copied. Merge such changes by hand and update the page's
  **Last edited on SourceForge** date.
- They stay in `docs/wiki/`, with their file names, so links to them keep working. New pages go into the
  sections above, not into `docs/wiki/`.
- Details, the list of changes and the open review notes are in [About the wiki copy](../wiki/README.md).

**When the importer is removed.** Once the maintainers freeze the SourceForge wiki (with a banner pointing
here), remove the importer and `tools/wiki-import/fixes.json`. Moving the pages into their sections can be done
then too, with redirects for the old addresses.
