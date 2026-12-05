# Announcing the release (#406)

Drafts for the first GitHub release. Nothing here is published until Rommel says so.

## The files

The release notes, the what's-new pages and the news post are **rendered from templates**. Every number in
them (the core version, the feature and bug counts, plug-in versions, the plug-in table) comes from
`tools/release/versions.txt`, so they stay right when a release candidate's fixes raise the version.

| Template (`templates/`) | Rendered file | Used how |
|---|---|---|
| `release-notes.md` | `tools/release/announce/release-notes.md` | `gh release create v<core> --notes-file tools/release/announce/release-notes.md ...` |
| `announcement-en.md`, `announcement-pt.md` | `tools/release/announce/announcement-*.md` | mailing list and social posts, copied by hand; no script sends them |
| `whats-new-en.md`, `whats-new-pt.md` | `docs/project/whats-new.md`, `docs/pt/novidades.md` | the site's what's-new pages |
| `news-en.md`, `news-pt.md` | `docs/news/2026-12-new-editor.md`, `docs/pt/noticia-2026-12-editor-novo.md` | the news post |

**Edit the template, then render.** A rendered file starts with a comment that names its template.

```sh
python3 tools/release/announce/render.py           # write the rendered files
python3 tools/release/announce/render.py --check   # exit 1 if one is out of date
python3 -m unittest discover tools/release/announce
```

The Docs workflow runs `--check` and the tests, so a version bump in `versions.txt` without a render fails
CI. Placeholders are listed at the top of `render.py`: `{{core}}`, `{{plugin:<artifactId>}}`,
`{{features}}`/`{{feature_first}}`/`{{feature_last}}`, the same for `bugs`, `{{previous}}` and
`{{plugin_table}}`, whose rows (tier, plug-ins it also needs) are in `plugins.tsv`. An unknown placeholder or
plug-in fails the render.

Pages outside this list (install, first network, home page, banner, nav) carry no version number on purpose:
they link to the [latest release](https://github.com/UnBBayes/unbbayes/releases/latest). Page and image file
names carry no version either, so links stay the same.

Merge the PR when the release is published, so the site and the release go live together.

## Before publishing

- [ ] **Render** after the last version bump (`render.py`), and commit the result.
- [ ] **Text that is not a number.** Fixes found in the last candidate may need a line in the templates
      ("What's new" lists, plug-in "main changes" tables). Known issues: the notes say none are known.
- [ ] **Tutorials.** The notes say every supported plug-in has a tested tutorial (#408). Check
      `docs/tutorials/index.md` says so before publishing; if not, change that sentence.
- [ ] **Screenshots.** Make the "after" images again from the release commit (below) and look at each one.
- [x] **Dates.** "December 2026" stays (Rommel, 2026-12-05). The home-site post's front-matter `date`
      is 2026-12-11: set it to the publishing day.
- [x] **"What's next"** in the news post (learning and language-model work, #444) stays (Rommel, 2026-12-05).
- [ ] **Assistant preview.** The posts present the UnBBayes Assistant as a preview (#488, #489). The
      assistant pages (`docs/user-guide/assistant.md`, `docs/pt/assistente.md`) say it is "not in a release
      yet": change that warning to "a preview in {{core}}" when the release ships.
- [ ] **Home site.** A shorter English post, `src/content/news/2026-12-new-editor.md`, is in
      UnBBayes/unbbayes.github.io#1 (with the RSS feed and the download page). It has no version numbers, but
      its pictures are copies: after retaking the screenshots, copy `docs/assets/news/2026-12-new-editor/`
      (`before/light` → `before`, `after/light` → `light`, `after/dark` → `dark`) into its
      `public/news/2026-12-new-editor/`. Then set `draft: false` and merge that PR with this release.
- [ ] **Links.** The release notes link to the site's news and what's-new pages, which exist only after
      this PR is merged and the site is deployed.

## Screenshots

Every image in the news post is made by `tools/docs-screenshots/NewsPostShots.java`, which runs on both the
current core and the SVN import (`eeaad58b0`, 4.22.18). From the repository root:

```sh
D=docs/assets/news/2026-12-new-editor; N=examples/bn/net/asia.net
tools/docs-screenshots/capture-before.sh NewsPostShots $N $D/before en
tools/docs-screenshots/capture-before.sh NewsPostShots $N $D/before-pt pt
tools/docs-screenshots/capture.sh NewsPostShots $N $D/after en
tools/docs-screenshots/capture.sh NewsPostShots $N $D/after-pt pt
```

The "before" images only change if the scenario changes; the "after" ones should be redone from the release
commit. Each run opens UnBBayes windows on the screen for about a minute.
