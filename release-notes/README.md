# Release-note fragments

A pull request that adds a feature or fixes a bug adds one small file here. It doesn't edit `RELEASE.txt`,
`src/changes/changes.xml` or `tools/release/versions.txt`, so two pull requests don't conflict in them (#2797).

In use on `main` since Core 4.52.0 was cut (2026-12-24). An entry that was already in the three files stays there: the
release step adds the fragments below it.

**Web, MCP and the Python packages** aren't in `versions.txt`: they keep their own `CHANGELOG.md` and use no fragments. The
plug-in `unbbayes.learning.mebn` does use them, for changes of the plug-in itself.

**A release branch without `tools/release/fragments.py`,** such as `release/4.51.1` or a branch cut from an older tag, can't
assemble. `release/4.52.0` has the script. On a branch without it:
1. The fix goes to `main` first, with its fragment as usual. When you pick it to the branch, leave the fragment out and write
   the entry by hand in the branch's three files.
2. Before the tag, one pull request into `main` brings the branch's section over (`README.txt`, step 2e) and its entries in
   `changes.xml`, and deletes the fragments of every fix that the branch ships. If one stays, `main` announces that fix again
   in the next version.

## The file

`release-notes/<component>/<issue>.<type>.md`

- `<component>`: its name in `tools/release/versions.txt`; the core is `unbbayes`.
- `<issue>`: the GitHub issue's number.
- `<type>`:

| Type | Use it for | Raises the version by |
|---|---|---|
| `feature` | something new | a minor |
| `fix` | a bug fix | a patch |
| `breaking` | something that stops working as it did; ask the Uber TL first | a major |
| `api` | a row under API CHANGES, for people who write code against UnBBayes | nothing |
| `note` | a line above the lists, such as "Needs core 4.51.0 or later." | nothing |

A second file for the same issue and type adds a word: `2905.fix.save-as.md`.

**One file is one change in one pull request.** Don't add to a fragment that another pull request wrote, even for the
same issue: parts of an issue can ship in different releases. A change in two components needs a file in each.

The text is what a user of the program should read, in English. Don't write the entry's number, the next version or
the plug-in's name: the release step adds them.

```
Save and Save as ask before they replace another file. Cancelling Save as keeps the window's file; the window used to
forget it.

changes.xml: Save and Save as ask before they replace another file, and cancelling Save as no longer makes the window
forget its file.
also: 2906
```

The first part goes to the component's `RELEASE.txt`. The other lines are optional:
- `changes.xml:` a shorter text for `src/changes/changes.xml`. Without it both files get the first part;
  `changes.xml: none` leaves that file out. Two plug-ins with the same issue and the same text here share one entry.
- `also:` more issues of the same change.
- `dev:` the name in `changes.xml`, when it isn't the usual one.

A plug-in's entry reaches `changes.xml` only when that plug-in is assembled for its release. So the core's notes never
name a plug-in version that isn't being released.

A change to tests, the build, CI or the docs needs no fragment.

## Commands

```bash
python3 tools/release/fragments.py check
python3 tools/release/fragments.py next unbbayes.prs.mebn
```

`check` says whether every fragment can be assembled; CI runs it too. `next` prints the version that the pending
fragments lead to: use it for texts such as "MEBN 1.24.0 and later".

**If your change needs the new number now**, for example because another plug-in's `plugin.xml` must ask for it, raise it by
hand in `versions.txt`, run `set_versions.py`, add the section to `RELEASE.txt`, and say why in the pull request. The
release step keeps the higher number.

Releases: see `README.txt`, "CREATING A RELEASE", step 2. The files in `assembled/` keep the fragments that each version
shipped; the script writes them. A component that has only `note` or `api` fragments waits for a fix or a feature, or for
a number raised by hand.
