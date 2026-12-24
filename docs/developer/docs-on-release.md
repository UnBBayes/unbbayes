# When the docs go live

!!! note "Each product's pages come from its own release (#2158)"
    Since #2158 the site is **composed**. `tools/mkdocs/site-manifest.json` names one release for the site (the core
    docs, the nav, every page no product claims) and one for each product (Learning, plug-ins, MCP, web). After every
    Docs run for a published release, the **Docs site** workflow builds the site from those tags and deploys it, so a
    deploy for one product can no longer roll another back. Then it checks the live site page by page. See
    [The composed site](#the-composed-site) below; the table that follows still says which runs build and check.

The docs site (unbbayes.org/unbbayes/) is published **only when a release is published** (#1487; Rommel,
2026-12-12: "Docs only on release"). **Publishing a core release or a docs release publishes the docs; no other release does.**

| Event | Builds and checks | Deploys |
|---|---|---|
| Pull request, push to `main` | yes (strict build, release-page check) | no |
| Weekly run | yes, plus external links | no |
| A **core** release (`v*`, pre-releases included) | yes, from the release's tag | **yes, from that tag**, but only if no `docs-v*` tag of its version or a newer one exists (#1859) |
| A release of any other component (`web-v*`, `mcp-v*`, `python-v*`, …) or of a module that a Core release carries (`learning-v*`, `plugins-v*`, `assistant-v*`; #1506, decision 8) | yes, from the release's tag | no: a release cut from an older commit must not roll the site back (#1859) |
| A **docs release** (`docs-v<core version>`, published with `--latest=false`, #1032) | yes, from its tag, after a check that the commit is on `main` or a `release/*` branch | **yes**, from that tag |
| Manual run of the **Docs** workflow with `tag` set | yes, from that tag | **yes**, if the tag has a published release |
| Manual run without `tag` | yes, plus external links | no |

What this means in practice:

- **Merge docs with the code, as before** ([Contributing to the docs](../project/contributing-docs.md)). A merged page
  stays off the live site until the next release of any component is published.
- **The live site is the docs of the last docs release or core release.** The MCP server's or the web editor's
  release no longer touches it (#1859): their pages go live with the next core or docs release. Mark pages for work that
  is not released yet ("Coming in the next release"), or keep them on a branch.
- **Docs go live through `docs-v*` only, in practice.** A core release's tree predates its own pages when the core is cut in
  three steps (versioning §8), so publish the docs release right after it. Once `docs-v<version>` exists, a later publication of
  that core tag, or of an older core tag, no longer deploys: the Docs run for it builds and checks, and its "Decide whether this
  run deploys" step says why.
- **Roll back with Docs site, not Docs (#2158).** To put a product's pages back, change its line in
  `tools/mkdocs/site-manifest.json` through a pull request, then run **Actions → Docs site → Run workflow**. A manual run
  of **Docs** with `tag` set still deploys that tag's whole tree (start it on the tag itself:
  `gh workflow run docs.yml --ref <tag> -f tag=<tag>`; the `github-pages` environment refuses `release/*` branches,
  #1929), but the Docs site run that follows it replaces that tree with the composed site.

## A docs release (when a core release's tag predates its pages)

A core release cut in three steps (versioning §8) is tagged at step 1, before its pages exist, and the tag cannot
move. Step 3 therefore publishes a second, docs-only release after the core's: tag `docs-v<core version>` on a
reviewed commit of `release/<core version>` that holds the pages (what's new, the carried releases' docs), then
`gh release create docs-v<core version> --latest=false --title "Docs for <core version>" --notes "..."`. Publishing it
deploys the docs from that tag. The Docs workflow refuses a `docs-v*` tag whose commit is not on `main` or a `release/*`
branch. The tag needs the `docs-v*` pattern in the `github-pages` environment and in the "release tags" ruleset.
`--latest=false` keeps the core's release as the repository's latest.

**Release kit (#2439):** every non-desktop publish says `--latest=false` (`python3 tools/release/check_latest.py --flags` fails a workflow that doesn't, in the `checks` job). Before and after every publish, run `python3 tools/release/check_latest.py --latest`: it fails, and the kit stays open, unless GitHub's latest release is the newest `v4.*` desktop tag. If it fails, reset it with `gh release edit v<core> --latest`.

**ZIPs on the release page (#2943):** before publishing a release with core or plug-in ZIPs, run
`python3 tools/release/announce/check_release_page.py --tag <tag>` on its draft. It fails if the page names a ZIP that
people can't find, or if a ZIP was published before under the same name with other contents. The Docs run
of the published release repeats it (job `release-page`); a failure there doesn't stop the docs from going live.

**Maven Central (#2979):** once the release's Maven Central uploads are published, and before its notes go out, run
`python3 tools/release/check_central.py`. It fails if a module's README or newest notes name a version that isn't on
Maven Central. If it can't reach Maven Central, it only warns, so run it again.

## Release checklist line

Every component's release checklist gets one more check after publishing:

- [ ] The **Docs** run for the release (Actions → Docs, event "release") finished, not cancelled, and its **deploy**
      job shows **success**: a green build alone is not a deploy. Check it with
      `gh run list --workflow docs.yml --event release --limit 3` and `gh run view <id>`.
- [ ] Each new page returns 200 on the live site, signed out (`curl -s -o /dev/null -w '%{http_code}' <url>`).
- [ ] Update the product's line in the site's `src/data/releases.ts` (UnBBayes/unbbayes.github.io) to the new
      tag, in a pull request, and run `node scripts/check-releases.mjs` there: every pin must say `ok`. The download
      page and these docs link each product's own release, never GitHub's "latest release", which is whichever
      product shipped last (#1107).
- [ ] **Only then** merge any news post that links those pages. On 2026-12-14 the gallery post went live while
      docs-v4.49.0 had silently not deployed, and its links answered 404 for about 18.5 hours (#1929).
- [ ] Run the site's **Draft posts after release** workflow by hand, right after publishing
      (`gh workflow run draft-after-release.yml --repo UnBBayes/unbbayes.github.io`, then
      `gh run list --repo UnBBayes/unbbayes.github.io --workflow draft-after-release.yml --limit 1`). It fails when a news
      post about the release you just published is still `draft: true`, so the post does not wait for the next
      scheduled run (daily, 13:17 UTC), as the Core 4.50.0 post did (#2665). Set `release: <tag>` in the post's front
      matter when its title does not name the version.

Why "not cancelled" matters: publishing a release also pushes its tag, which starts a second Docs run (event "push") on the
same ref. Until #1929 both runs shared one concurrency group, and the push run, which never deploys, cancelled the
release run. The group now includes the event, so the two runs no longer touch each other.

## The composed site

**Why:** the site used to be the tree of whichever tag deployed last. On 2026-12-16 the docs-v4.49.0.x deploys from
`release/4.49.0` put back Learning pages older than learning-v1.15.0 (#2158) and an SBN API tutorial older than
plugins-v4.49.0-p1 (#2163), and nothing failed.

**How it works** (`.github/workflows/docs-site.yml`, run from `main`):

1. `tools/mkdocs/compose_site.py` extracts the `site` tag's whole tree, then writes each product's pages (the `pages`
   globs) from that product's `tag`, with the pictures and downloads under `docs/` they link to. A product's page links
   to source files at its own tag. Every page gets a stamp, `<meta name="unbbayes-docs-source" content="<product> <tag>">`.
2. `mkdocs build --strict` builds it, and the deploy job publishes it.
3. `tools/mkdocs/check_live.py` fetches every page (without the SourceForge and wiki archives) from the live site and
   compares its main text and stamp with the page just built, retrying for 15 minutes while GitHub Pages' cache
   expires. A page that regressed, is missing, or never got the deploy fails the run.
4. A separate job fails when the release that started the run is a final release that the manifest does not name yet.

**When it runs:** after every Docs run for a published release, whatever its result (a cancelled release run still gets
its deploy), and by hand (Actions → Docs site → Run workflow). Never on a push or a pull request.

These deploys run one at a time, and the ones that arrive meanwhile wait their turn. In the Actions list you also see
*Docs site* runs after the Docs runs of pushes and pull requests: they skip every job, and they can't cancel a waiting
deploy (#3129).

**What a release does:** before publishing, change its product's `tag` line in `tools/mkdocs/site-manifest.json`
through a pull request to `main` (a core or docs release changes `site.tag`). If the pages were written after the
product's tag was cut, name the docs release that carries them (the web pages name `docs-v4.49.0.3`). A product page
that is new must already be in the `site` tag's nav, or the strict build fails.

**A product that isn't released yet** (#2722): its pages can be on `main`, and in a core or docs release, before the
product's tag has them. Give its manifest entry `"unreleased": true`. Its `tag` can be an earlier release of the product.
For a product that has never had a release, name an older tag that doesn't have its pages, such as an earlier core tag.
The composed site then leaves out:

- the pages its `pages` globs match;
- their nav entries, and any section that this empties;
- the table rows that link only to those pages, such as its row in the tutorials index.

Any other link to one of those pages fails the compose, which names the page and the line. Pictures that only those
pages use stay in the site's files, but no page shows them. In the pull request that sets the `tag` to the release,
remove `"unreleased"`; the compose fails while both are there. Without the mark, a product whose tag has none of its
pages fails too, so a typo in a tag or a glob can't take live pages off the site.

**A product whose pages the core's tag has too** (#1063): the Assistant ships inside the core, so its pages are in every
core tag. Its entry was added for Assistant beta 1, whose tag has a step that 4.52.0's pages don't. While the
entry stands, a core release no longer updates these pages by itself. So it has `"decide_by": "4.53.0"`: once `site.tag`
is at that version or later, the tests and the compose fail until someone sets the product's new `tag` and `decide_by`, or
removes the entry.

**Rolling back:** change the line back through a pull request, then run **Docs site** by hand.

**Renamed or deleted pages:** a product's pages are laid over the site tag's tree; nothing is removed. A page that a
product renamed or deleted at its newer tag stays on the site as the `site` tag has it, until a core or docs release
whose tree no longer has it becomes the `site` tag. Remove it from the nav there.

**Checking the live site any time:**

```bash
python3 tools/mkdocs/compose_site.py --out /tmp/composed
(cd /tmp/composed && mkdocs build --strict --site-dir site)
python3 tools/mkdocs/check_live.py --tree /tmp/composed --wait 0
```

The Docs workflow (`docs.yml`) still deploys a `docs-v*` or core tag's own tree as before; the composed deploy starts
when that run ends and replaces it.

## Setup (once, by a maintainer)

GitHub Pages deploys through the `github-pages` environment. Its deployment rules must allow **tags**, not only
`main`: Settings → Environments → github-pages → Deployment branches and tags → add a tag rule (`*`, or
`v*`, `web-v*`, `mcp-v*`). Without it the deploy job is rejected.

The rule lives in `.github/workflows/docs.yml`; which releases deploy is decided by `tools/mkdocs/docs_deploy.py`.
`tools/mkdocs/test_docs_workflow.py` fails if a later edit lets a push to `main` deploy again, and
`tools/mkdocs/test_docs_deploy.py` pins which release tags deploy (#1859).
