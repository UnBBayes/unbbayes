# Release-note fragments

A pull request that adds a feature or fixes a bug adds one small file here. It doesn't edit `RELEASE.txt`,
`src/changes/changes.xml` or `tools/release/versions.txt`, so two pull requests don't conflict in them (#2797).

**Status: proposed format, under review in the pull request for #2797. Keep editing the three files until it merges.**

## The file

`release-notes/<component>/<issue>.<type>.md`

- `<component>`: its name in `tools/release/versions.txt`; the core is `unbbayes`.
- `<issue>`: the GitHub issue's number.
- `<type>`: `feature`, `fix`, `breaking`, `api` (a row under API CHANGES) or `note` (a line above the lists, such as
  "Needs core 4.50.0 or later.").
- A second file for the same issue and type adds a word: `2905.fix.save-as.md`.

**One file is one change in one pull request.** Don't add to a fragment that another pull request wrote, even for the
same issue: parts of an issue can ship in different releases.

The text is what a user of the program should read, in English. Don't write the entry's number or the next version:
the release step works them out.

```
Save and Save as ask before they replace another file. Cancelling Save as keeps the window's file; the window used to
forget it.

changes.xml: Save and Save as ask before they replace another file, and cancelling Save as no longer makes the window
forget its file.
```

The first part goes to the component's `RELEASE.txt`. The `changes.xml:` part is optional: a shorter text for
`src/changes/changes.xml`. Without it both files get the first part; `changes.xml: none` leaves that file out.

A change to tests, the build, CI or the docs needs no fragment.
