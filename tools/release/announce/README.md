# Announcing 4.37.57 (#406)

Drafts for the final 4.37.57 release. Nothing here is published until Rommel says so.

| File | What it is | Used how |
|---|---|---|
| `release-notes.md` | GitHub release notes | `gh release create v4.37.57 --notes-file tools/release/announce/release-notes.md ...` |
| `announcement-en.md`, `announcement-pt.md` | mailing list and social posts | copied by hand; not sent by any script |

The docs pages that go with them are in the same PR: `docs/news/2026-12-new-editor.md` and
`docs/pt/noticia-2026-12-editor-novo.md` (the news post, #406), `docs/project/whats-new.md` and
`docs/pt/novidades.md`, and the install pages, which now point to the GitHub release and
`unbbayes.jar`. Merge the PR when the release is published, so the site and the release go live together.

## Before publishing

- [ ] **Version number.** These drafts say 4.37.57, the core version on `main` when they were written
      (`tools/release/versions.txt`). Each fix that lands before the release adds a bug line to
      `RELEASE.txt` and raises the number. Then replace it everywhere
      (`git grep -l 4.37.57 -- docs tools/release/announce tools/mkdocs`), update the counts
      ("39 bug fixes (19–57)") in the release notes and both what's-new pages, and the plug-in versions in
      the tables. File names and image folders carry no version, so links stay the same.
- [ ] **Known issues.** The notes say none are known; add anything found in the last candidate.
- [ ] **Tutorials.** The notes say every supported plug-in has a tested tutorial (#408). Check
      `docs/tutorials/index.md` says so before publishing; if not, change that sentence.
- [ ] **Screenshots.** Make the "after" images again from the release commit (below) and look at each one.
- [ ] **Dates.** The posts say "December 2026"; change them if the release slips.
- [ ] **"What's next"** in the news post mentions learning and language-model work (#444). Keep, soften or
      drop.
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
