# When the docs go live

!!! note "Each product's pages come from its own release (#2158)"
    Since #2158 the site is **composed**. `tools/mkdocs/site-manifest.json` names one release for the site (the core
    docs, the nav, every page no product claims) and one for each product (Learning, plug-ins, MCP, web). After every
    Docs run for a published release, the **Docs site** workflow builds the site from those tags and deploys it, so a
    deploy for one product can no longer roll another back. Then it checks the live site page by page. See
    [The composed site](#the-composed-site) below.

The docs site (unbbayes.org/unbbayes/) is published **only when a release is published** (#1487; Rommel,
2026-12-12: "Docs only on release"). **Two workflows run then: Docs builds and checks the release's tag, and Docs site
deploys the composed site** (#3129).

| Event | Docs builds and checks | What goes live |
|---|---|---|
| Pull request, push to `main` | yes (strict build, release-page check) | nothing |
| Weekly run | yes, plus external links | nothing |
| A published release of any product: core (`v*`), docs (`docs-v*`, #1032) or any other (`web-v*`, `mcp-v*`, `learning-v*`, …) | yes, from the release's tag | the **composed site**, through *Docs site*, whatever the Docs run's result |
| Manual run of the **Docs** workflow with `tag` set | yes, from that tag | that tag's own tree, if it has a published release; then the composed site replaces it |
| Manual run without `tag` | yes, plus external links | the composed site again |

What this means in practice:

- **Merge docs with the code, as before** ([Contributing to the docs](../project/contributing-docs.md)). A merged page
  stays off the live site until the manifest names a release that has it, and a release is published. Mark pages for work
  that is not released yet ("Coming in the next release"), or keep them on a branch.
- **A release's pages go live only if the manifest names its tag.** The change comes in a pull request before the release
  is published; see [The composed site](#the-composed-site).
- **If Docs site fails, the site stays as it was.** Nothing disappears, but the new pages are missing, and the site doesn't
  say so. That is why the checklist below asks for the green run.
- **Roll back with Docs site, not Docs (#2158).** To put a product's pages back, change its line in
  `tools/mkdocs/site-manifest.json` through a pull request, then run **Actions → Docs site → Run workflow**. A manual run
  of **Docs** with `tag` set still deploys that tag's whole tree (start it on the tag itself:
  `gh workflow run docs.yml --ref <tag> -f tag=<tag>`; the `github-pages` environment refuses `release/*` branches,
  #1929), but the Docs site run that follows it replaces that tree with the composed site.

## A docs release (when a core release's tag predates its pages)

A core release cut in three steps (versioning §8) is tagged at step 1, before its pages exist, and the tag cannot
move. Step 3 therefore publishes a second, docs-only release after the core's: tag `docs-v<core version>` on a
reviewed commit of `release/<core version>` that holds the pages (what's new, the carried releases' docs), then
`gh release create docs-v<core version> --latest=false --title "Docs for <core version>" --notes "..."`. Its
pages go live when `site.tag` in the manifest names it. The Docs run fails for a `docs-v*` tag whose commit is not on `main` or a `release/*`
branch. The tag needs the `docs-v*` pattern in the "release tags" ruleset, and in the `github-pages` environment for a
manual deploy of the tag.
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

- [ ] Wait for the green **Docs site** run (Actions → Docs site). It starts when the release's **Docs** run ends, and that
      run no longer deploys: a green Docs run alone is not a deploy. Find it with
      `gh run list --workflow docs-site.yml --limit 20` (the *skipped* ones belong to pushes and pull requests) and read its
      jobs with `gh run view <id>`. If its **deploy** or **check** job is red, start it again: Actions → Docs site → Run
      workflow. If only **manifest** is red, the site is up to date with the manifest, but the manifest doesn't name this
      release yet: change that line in a pull request first.
- [ ] Then open each new page. It returns 200 on the live site, signed out (`curl -s -o /dev/null -w '%{http_code}' <url>`).
- [ ] Update the product's line in the site's `src/data/releases.ts` (UnBBayes/unbbayes.github.io) to the new
      tag, in a pull request, and run `node scripts/check-releases.mjs` there: every pin must say `ok`. If the pull
      request was open before you published the release, its **Download page** check is red, because the release didn't
      exist yet. Start that check again before you merge: `gh run rerun <id> --repo UnBBayes/unbbayes.github.io`. The download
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

Publishing a release also pushes its tag, which starts a second Docs run (event "push") on the same ref. Until #1929 both
runs shared one concurrency group, and the push run cancelled the release run. The group now includes the event, so the two
runs no longer touch each other.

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
   expires. It also compares the list of plug-ins (below). A page that regressed, is missing, or never got the deploy fails the run.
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

**The list of plug-ins (#4065):** UnBBayes 5 reads the published plug-ins at `https://unbbayes.org/unbbayes/plugins.json`. It is
`plugin-pages/published.json` on `main`, and Docs site puts it there.

- **After the pull request with a new list is merged, run Docs site by hand** (Actions → Docs site → Run workflow). The merge
  alone publishes nothing.
- **A manual run of Docs with `tag` set takes the list away for some minutes:** that tag's own tree has no list. The Docs site run that
  follows puts it back. If that run fails, start it again, because until then UnBBayes can't read the list.
- **There is no list before the plug-ins for UnBBayes 5 are released.** Until then nothing is at the address, and nothing is checked.

What the list says, and how to make it: [`plugin-pages/README.md`](https://github.com/UnBBayes/unbbayes/blob/main/plugin-pages/README.md).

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

**Releases from an older branch:** a tag brings its own copy of `docs.yml`. A core or docs release cut before #3129, such as
a 4.52.1, still puts its own tree online first, without the other products' newer pages. The Docs site run that starts
when it ends replaces it some minutes later, so nothing has to be picked to that branch.

## Setup (once, by a maintainer)

GitHub Pages deploys through the `github-pages` environment. Its deployment rules must allow `main`, for Docs site, and
**tags**, for a manual Docs run on a tag: Settings → Environments → github-pages → Deployment branches and tags → add a tag rule (`*`, or
`v*`, `web-v*`, `mcp-v*`). Without it that deploy job is rejected.

The rule lives in `.github/workflows/docs.yml`; whether a run deploys is decided by `tools/mkdocs/docs_deploy.py`.
`tools/mkdocs/test_docs_workflow.py` fails if a later edit lets a push to `main` deploy again, and
`tools/mkdocs/test_docs_deploy.py` pins that no release deploys from there (#3129).
