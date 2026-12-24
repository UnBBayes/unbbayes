# Announcing the release (#406)

Drafts for the first GitHub release. Nothing here is published until Rommel says so.

## The files

**Where things go.** The announcement (the news post, with before and after pictures) is on the home site,
[unbbayes.org/news](https://unbbayes.org/news/), in UnBBayes/unbbayes.github.io, which has the
news list and its RSS feed. The details (every feature, fix and plug-in) are on the documentation site's
What's new pages, in English and Portuguese, and the post links to them.

The release notes, the what's-new pages and the news post are **rendered from templates**. Every number in
them (the core version, the feature and bug counts, plug-in versions, the plug-in table) comes from
`released-versions.txt` in this folder: a copy of `tools/release/versions.txt` as it was when the last release
was published (#781). `versions.txt` moves on to the next release as soon as a fix lands, but the published
pages must keep naming the release people can download, so a version bump alone changes no page.

| Template (`templates/`) | Rendered file | Used how |
|---|---|---|
| `release-notes.md` | `tools/release/announce/release-notes.md` | `gh release create v<core> --notes-file tools/release/announce/release-notes.md ...` |
| `announcement-en.md`, `announcement-pt.md` | `tools/release/announce/announcement-*.md` | mailing list and social posts, copied by hand; no script sends them |
| `whats-new-en.md`, `whats-new-pt.md` | `docs/project/whats-new/<core>.md`, `docs/pt/novidades/<core>.md` | the site's what's-new page of this release: only what is new since the last published one |
| `whats-new-index-en.md`, `whats-new-index-pt.md` | `docs/project/whats-new/index.md`, `docs/pt/novidades/index.md` | the "Latest" lead and the list of earlier releases, from `releases.tsv` |
| `news-release.md` | `src/content/news/2026-12-core-stable.md` in the home-site repo, only with `--site` | the announcement post (English) |

**One page per release, kept for good.** Each release has its own what's-new page and its own pictures in
`docs/assets/whats-new/<core>/`. Rendering writes the page of the current core (a new file) and the two index
pages, and never touches an earlier release's page or pictures: those stay as they were published. For a new
release, add its line to `releases.tsv` (the index lists every line newest first), add its two pages to the
`nav` of `mkdocs.yml`, and move `PUBLISHED` in `render.py` to the release just published. The URL of the
index, `/project/whats-new/` (`/pt/novidades/`), never changes.

**Edit the template, then render.** A rendered file starts with a comment that names its template.

```sh
python3 tools/release/announce/render.py           # write the rendered files in this repo
python3 tools/release/announce/render.py --site "$SITE"   # and the home-site post ($SITE: your checkout of UnBBayes/unbbayes.github.io)
python3 tools/release/announce/render.py --check   # exit 1 if one is out of date
python3 tools/release/announce/render.py --links   # list every link in the rendered pages, numbered
python3 -m unittest discover tools/release/announce
```

The Docs workflow runs `--check` (without `--site`) and the tests, so a change to a template or to
`released-versions.txt` without a render fails CI. Placeholders are listed at the top of `render.py`: `{{core}}`, `{{plugin:<artifactId>}}`,
`{{features}}`/`{{feature_first}}`/`{{feature_last}}`, the same for `bugs`, `{{previous}}` and
`{{plugin_table}}`, whose rows (tier, plug-ins it also needs) are in `plugins.tsv`. An unknown placeholder or
plug-in fails the render.

Pages outside this list (install, first network, home page, banner, nav) carry no version number on purpose:
they link to the site's [download page](https://unbbayes.org/download/#products), which pins each product's current release (#1107). Page and image file
names carry no version either, so links stay the same.

**Published vs. new.** 4.38.64 was published on 2026-12-06 and its home-site post (`2026-12-new-editor.md`) is
live, so it is no longer rendered from here. `PUBLISHED` in `render.py` names it, `{{published}}` and the
`{{since_*}}` counts put "new since 4.38.64" first in the notes and What's new, and `news-release.md` is the post
for the next release. When a release is published, set `PUBLISHED` to it and write the next post.

Merge the PR when the release is published, so the site and the release go live together.
Publishing the GitHub release also deploys the docs site from the release tag (#1487,
`docs/developer/docs-on-release.md`): check that the Docs run for the release is green.

## Before publishing

- [ ] **Pin the versions and render.** After the last version bump, copy `tools/release/versions.txt` to
      `tools/release/announce/released-versions.txt`, run `render.py`, and commit both (#781). For a release
      candidate, render with `--versions tools/release/versions.txt` to preview without pinning.
- [ ] **Text that is not a number.** Fixes found in the last candidate may need a line in the templates
      ("What's new" lists, plug-in "main changes" tables). Known issues: check the list in the notes against #500 and #681.
- [ ] **Tutorials.** The notes say every supported plug-in has a tested tutorial (#408). Check
      `docs/tutorials/index.md` says so before publishing; if not, change that sentence.
- [ ] **Screenshots.** Make the "after" images again from the release commit (below) and look at each one.
- [x] **Dates.** "December 2026" stays (Rommel, 2026-12-05). The home-site post's front-matter `date`
      is 2026-12-12: set it to the publishing day, and keep it the newest post (the site sorts by date, then by file name).
      Every post has a picture: image and imageAlt are required (the site build fails without them).
      Copy `docs/assets/whats-new/4.48.85/after/light/02-edit.png` to `public/news/2026-12-core-stable/02-edit.png` in the home-site repo.
- [x] **"What's next"** in the news post (learning and language-model work, #444) stays (Rommel, 2026-12-05).
- [ ] **Assistant left out.** Rommel (2026-12-05): the UnBBayes Assistant is not in this release; it comes
      when it works well enough. The pages don't mention it. Since #682, **Help → UnBBayes Assistant...** shows only
      in `-SNAPSHOT` builds (`-Dunbbayes.assistant=true|false` overrides), so release and rc builds hide it.
      The Help-menu pictures (`05-help-menu.png`) must be retaken from the release commit, after #682 is merged:
      today's show the item.
- [ ] **Home site.** Render with `--site` and commit the post in UnBBayes/unbbayes.github.io#1 (which also
      has the RSS feed and the download page). Copy the retaken pictures there (below), set `draft: false`
      and the date in `templates/news-release.md`, render again, and merge that PR with this release.
- [ ] **"Where to go next" and known limits.** Every announcement (`announcement-en.md`, `announcement-pt.md`)
      ends with a "Where to go next" list, one line per link saying what it is good for (tutorials, user
      guide, what's new, release page, issues), and a line linking the user guide's
      [Known limits](https://unbbayes.org/unbbayes/user-guide/#known-limits) (Rommel's rule, from the
      Assistant alpha 1 post, #1025). `test_render.py` fails if either is missing. Before publishing, bring
      the Known limits section of `docs/user-guide/index.md` up to date with this release's known issues,
      and check that each line's claim still matches the page it links.
- [ ] **Every ZIP on the page can be downloaded there (#2943).** Run
      `python3 tools/release/announce/check_release_page.py --tag v<core>` on the draft, after the files are attached.
      It fails when the page names a core or plug-in ZIP that isn't attached, unless the same line names the release
      that has it. It also fails when an attached ZIP has the name of an already published one but other contents.
      Before there is a draft, use `--page <page.md> --files <folder>`. The Docs run of the published
      release repeats the check (job `release-page`). After editing a published page, run it by hand again.
- [ ] **A release without plug-in ZIPs** has `{{plugin_links}}` in place of `{{plugin_table}}`: a table that links to the
      newest published ZIP of each plug-in, from `published.tsv`. Run `check_published.py --open` right before publishing.
      It fails if a newer version is out, a checksum differs or a link doesn't open. If it fails, correct
      `published.tsv` and render again.
- [ ] **Links checked: n of n.** Run `render.py --links` (add `--site "$SITE"` for the home-site post). It
      prints each http(s) link in the rendered pages once, numbered. Open every one and confirm it loads
      and says what the text around it promises. Then add a comment on the release candidate's issue:
      "links checked: n of n", plus the number and the fix of each one that failed. Relative links in the
      docs are checked by `mkdocs build --strict` in CI. Some links (the home-site post, the what's-new
      pages, the release tag) exist only after both PRs are merged, both sites are deployed and the
      release is published. Check those again after publishing, and update the count.

## Screenshots

Every picture in the post is made by `tools/docs-screenshots/NewsPostShots.java`, which runs on both the
current core and the SVN import (`eeaad58b0`, 4.22.18). The "after" pictures live in `docs/assets/whats-new/<core>/`
(the What's new and install pages use them) and are copied to the home site; the "before" ones are only on the
home site. From the repository root, with `$SITE` set to your checkout of UnBBayes/unbbayes.github.io:

```sh
N=examples/bn/net/asia.net; D=docs/assets/whats-new/<core>; S="$SITE/public/news/2026-12-new-editor"
tools/docs-screenshots/capture.sh NewsPostShots $N $D/after en
tools/docs-screenshots/capture.sh NewsPostShots $N $D/after-pt pt
rm -rf $S/after && cp -R $D/after $S/after
tools/docs-screenshots/capture-before.sh NewsPostShots $N $S/before en   # only if the scenario changes
```

The "after" pictures should be redone from the release commit. Each run opens UnBBayes windows for about a
minute; keep them off the main screen (see the dev-display notes, if you have them).
