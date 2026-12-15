# When the docs go live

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
- **A manual run is the way back.** To redeploy an older tag, or to put the site back after a bad deploy: **Actions → Docs →
  Run workflow**, with `tag` set to a published release's tag. A manual run with a tag always deploys it. **Start it on the
  tag itself**, not on a branch: `gh workflow run docs.yml --ref <tag> -f tag=<tag>` (in the web form, pick the tag under
  "Use workflow from"). The `github-pages` environment judges the ref the run started on, and it refuses `release/*`
  branches; the workflow stops such a run at its first step and prints the command to use (#1929).

## A docs release (when a core release's tag predates its pages)

A core release cut in three steps (versioning §8) is tagged at step 1, before its pages exist, and the tag cannot
move. Step 3 therefore publishes a second, docs-only release after the core's: tag `docs-v<core version>` on a
reviewed commit of `release/<core version>` that holds the pages (what's new, the carried releases' docs), then
`gh release create docs-v<core version> --latest=false --title "Docs for <core version>" --notes "..."`. Publishing it
deploys the docs from that tag. The Docs workflow refuses a `docs-v*` tag whose commit is not on `main` or a `release/*`
branch. The tag needs the `docs-v*` pattern in the `github-pages` environment and in the "release tags" ruleset.
`--latest=false` keeps the core's release as the repository's latest.

## Release checklist line

Every component's release checklist gets one more check after publishing:

- [ ] The **Docs** run for the release (Actions → Docs, event "release") finished, not cancelled, and its **deploy**
      job shows **success**: a green build alone is not a deploy. Check it with
      `gh run list --workflow docs.yml --event release --limit 3` and `gh run view <id>`.
- [ ] Each new page returns 200 on the live site, signed out (`curl -s -o /dev/null -w '%{http_code}' <url>`).
- [ ] **Only then** merge any news post that links those pages. On 2026-12-14 the gallery post went live while
      docs-v4.49.0 had silently not deployed, and its links answered 404 for about 18.5 hours (#1929).

Why "not cancelled" matters: publishing a release also pushes its tag, which starts a second Docs run (event "push") on the
same ref. Until #1929 both runs shared one concurrency group, and the push run, which never deploys, cancelled the
release run. The group now includes the event, so the two runs no longer touch each other.

## Setup (once, by a maintainer)

GitHub Pages deploys through the `github-pages` environment. Its deployment rules must allow **tags**, not only
`main`: Settings → Environments → github-pages → Deployment branches and tags → add a tag rule (`*`, or
`v*`, `web-v*`, `mcp-v*`). Without it the deploy job is rejected.

The rule lives in `.github/workflows/docs.yml`; which releases deploy is decided by `tools/mkdocs/docs_deploy.py`.
`tools/mkdocs/test_docs_workflow.py` fails if a later edit lets a push to `main` deploy again, and
`tools/mkdocs/test_docs_deploy.py` pins which release tags deploy (#1859).
