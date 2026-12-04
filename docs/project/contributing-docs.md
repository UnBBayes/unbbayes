# Contributing to the docs

The documentation lives in this repository, next to the code it describes, and is reviewed in pull
requests like the code. This page says how to build it, where each page goes, and the one rule that keeps
it current. (A general `CONTRIBUTING.md` is proposed in
[PR #128](https://github.com/UnBBayes/unbbayes/pull/128); this page covers the docs part.)

## The rule: update the docs in the same PR

**A pull request that changes something a page describes updates that page in the same pull request.**
That includes menu and button labels, shortcuts, dialogs, command-line options, file formats and what they
keep, algorithm names, build steps, and numbers quoted from UnBBayes. If no page describes the change, say
so: the pull request template has a checkbox, *Docs updated (or not needed)*.

To find the pages that mention something, search `docs/` for the label, class or option you changed, for
example `grep -rn "Propagate evidence" docs/`.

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
| Wiki copy | `docs/wiki/` | Generated from the SourceForge wiki; see [below](#the-wiki-importer). |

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
- **Executable examples** in the Java tests. Numbers a page quotes from UnBBayes are recomputed by a test
  that names the page, so a change in the numbers fails `mvn test` and says which page to update:
  [`FirstNetworkPageTest`](../../src/test/java/unbbayes/docs/FirstNetworkPageTest.java) checks every
  probability on [Your first Bayesian network](../get-started/first-network.md) and its Portuguese version.
  When you quote new numbers, add them to a test like it.

On `main`, the same workflow publishes the site to GitHub Pages.

## Screenshots

The pages have no screenshots yet: they carry a "Screenshots pending (new look)" note until the new-look
pull requests are merged. Screenshots will then be produced by a scripted capture harness, so that a UI
change refreshes them in one run, rather than taken by hand
([#166](https://github.com/UnBBayes/unbbayes/issues/166)).

## The wiki importer

The pages in `docs/wiki/` are a copy of the
[SourceForge wiki](https://sourceforge.net/p/unbbayes/wiki/browse_pages/), made by
[`tools/wiki-import/import_wiki.py`](../../tools/wiki-import/import_wiki.py). While the SourceForge wiki may
still be edited, keep them in sync by re-running it:

```sh
python3 tools/wiki-import/import_wiki.py --dry-run   # report what would change
python3 tools/wiki-import/import_wiki.py             # rewrite docs/wiki/
```

- **Do not edit the generated pages by hand**: the next run overwrites them. Put lasting corrections in
  [`tools/wiki-import/fixes.json`](../../tools/wiki-import/fixes.json) (page, exact text, replacement,
  reason). The "Edit this page" link on those pages opens the generated file all the same.
- Details of the conversion are in [About the wiki copy](../wiki/README.md).

**When it is retired.** Once the maintainers freeze the SourceForge wiki (with a banner pointing here) and
the pages are rewritten for `main` ([#150](https://github.com/UnBBayes/unbbayes/issues/150)), the files in
the repository become the source of truth. The PR that does that moves the pages out of `docs/wiki/` into
their sections, removes the importer and `fixes.json`, and updates this section. From then on, edit the
pages directly like any other.
