# When the docs go live

The docs site (unbbayes.org/unbbayes/) is published **only when a release is published** (#1487; Rommel,
2026-12-12: "Docs only on release"). **Publishing a release now also publishes the docs.**

| Event | Builds and checks | Deploys |
|---|---|---|
| Pull request, push to `main` | yes (strict build, release-page check) | no |
| Weekly run | yes, plus external links | no |
| A GitHub release of any other component is published (core `v*`, `web-v*`, `mcp-v*`, …, pre-releases included) | yes, from the release's tag | **yes, from that tag** |
| A release of a module that a Core release carries (`learning-v*`, `plugins-v*`, `assistant-v*`; #1506, decision 8) | yes | no: its docs go live with the next Core release |
| A **docs release** (`docs-v<core version>`, published with `--latest=false`, #1032) | yes, from its tag, after a check that the commit is on `main` or a `release/*` branch | **yes**, from that tag |
| Manual run of the **Docs** workflow with `tag` set | yes, from that tag | **yes**, if the tag has a published release |
| Manual run without `tag` | yes, plus external links | no |

What this means in practice:

- **Merge docs with the code, as before** ([Contributing to the docs](../project/contributing-docs.md)). A merged page
  stays off the live site until the next release of any component is published.
- **The live site is the docs at the tag published last.** If the MCP server is released before the core,
  the core's merged but unreleased pages go live with it. Mark pages for work that is not released yet
  ("Coming in the next release"), or keep them on a branch.
- **A release cut from an older release branch publishes that branch's docs**, which can be older than
  `main`. After such a release, redeploy the newest release tag: **Actions → Docs → Run workflow**, with `tag`
  set to it.
- **Roll back** the same way: run the workflow with an earlier release tag.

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

- [ ] The **Docs** run for the release (Actions → Docs, event "release") is green, and the live docs show the
      release's pages.

## Setup (once, by a maintainer)

GitHub Pages deploys through the `github-pages` environment. Its deployment rules must allow **tags**, not only
`main`: Settings → Environments → github-pages → Deployment branches and tags → add a tag rule (`*`, or
`v*`, `web-v*`, `mcp-v*`). Without it the deploy job is rejected.

The rule lives in `.github/workflows/docs.yml`, and `tools/mkdocs/test_docs_workflow.py` fails if a later edit
lets a push to `main` deploy again.
