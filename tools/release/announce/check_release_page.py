#!/usr/bin/env python3
"""Compare a release's page with the ZIPs attached to it (#2943).

The page of v4.50.0 named 26 plug-in ZIPs, and only 14 of them were attached. Before publishing a release, run::

    python3 tools/release/announce/check_release_page.py --tag v4.52.0                       # the draft on GitHub; needs gh
    python3 tools/release/announce/check_release_page.py --page notes.md --files <folder>    # before there is a draft

It fails when

1. the page names a ZIP that isn't attached. A line may name a ZIP of another release if it also names that release's tag
   (as text or in the link), and the ZIP is there;
2. an attached ZIP has the name of a ZIP that an earlier release published with other contents. Give the plug-in a new
   version instead: two different files under one version can't be told apart. Pre-releases don't count as earlier
   releases, because their files are builds of a version that isn't final.

Only the core's and the plug-ins' ZIPs are read (``unbbayes-4.51.0.zip``, ``<artifactId>-<version>-dist.zip``). The
job release-page of docs.yml runs this on each release when it is published, which is too late to stop it.
``check_published.py`` is another check: it compares our own list of the newest ZIPs, ``published.tsv``, with GitHub.
"""

import argparse
import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path

ZIP = re.compile(r"(?<![\w.-])unbbayes[\w.]*-\d+(?:\.\d+)+[\w.-]*?\.zip\b")

#: ZIPs whose name was used again for a newer file, with the release that has the older one. A published release doesn't
#: change, so the older files stay (#2099, #2943). Don't add a line here: give the plug-in a new version instead.
KNOWN_OLD = {
    ("unbbayes.prs.mln-1.0.7-dist.zip", "v4.49.0"),
    ("unbbayes.prs.sbn.plugin-0.2.0-dist.zip", "v4.49.0"),
}


def zips(release):
    """``{file name: SHA-256}`` of the core and plug-in ZIPs attached to a release of GitHub's API."""
    return {asset["name"]: (asset.get("digest") or "").replace("sha256:", "")
            for asset in release["assets"] if ZIP.fullmatch(asset["name"])}


def names_tag(line, tag):
    """Whether the line names the tag itself, not a longer one such as ``v4.51.0.1`` for ``v4.51.0``."""
    return re.search(r"(?<![\w.-])" + re.escape(tag) + r"(?![\w-]|\.\w)", line) is not None


def missing(page, attached, others):
    """The ZIPs that the page names and a reader can't find, one sentence each. ``others``: ``{tag: {name: SHA-256}}``."""
    wrong = {}
    for line in page.splitlines():
        for name in ZIP.findall(line):
            if name in attached or any(name in files and names_tag(line, tag) for tag, files in others.items()):
                continue
            where = [tag for tag, files in others.items() if name in files]
            wrong[name] = (f"{name}: the page names it, but it isn't attached"
                           + (f". It is on {', '.join(where)}: attach that file, or name the release on the same line"
                              if where else ", and no published release has it"))
    return list(wrong.values())


def changed(attached, earlier):
    """The attached ZIPs that an earlier release published with other contents, one sentence each."""
    wrong = []
    for name, sha in attached.items():
        if not sha:
            wrong.append(f"{name}: GitHub gives no SHA-256 for it, so it can't be compared")
            continue
        other = [tag for tag, files in earlier.items()
                 if files.get(name) and files[name] != sha and (name, tag) not in KNOWN_OLD]
        if other:
            wrong.append(f"{name}: {', '.join(other)} already published this name with other contents. "
                         "Attach that file, or give the plug-in a new version")
    return wrong


def published(releases):
    """The published final releases of GitHub's API, without drafts and pre-releases."""
    return [release for release in releases if not release["draft"] and not release["prerelease"]]


def check_release(releases, tag):
    """Check the release ``tag``, a draft or a published one, against the others. Returns the ZIPs and what is wrong."""
    found = [release for release in releases if release["tag_name"] == tag]
    if len(found) != 1:
        raise ValueError(f"{len(found)} releases have the tag {tag}, expected 1")
    release, final = found[0], [other for other in published(releases) if other["tag_name"] != tag]
    # a draft isn't published yet, so every published release is an earlier one
    before = [other for other in final if release["draft"] or other["published_at"] < release["published_at"]]
    attached = zips(release)
    return attached, (missing(release["body"] or "", attached, {other["tag_name"]: zips(other) for other in final})
                      + changed(attached, {other["tag_name"]: zips(other) for other in before}))


def check_files(releases, page, folder):
    """Check a page and a folder with the files to attach, before the release exists."""
    attached = {path.name: hashlib.sha256(path.read_bytes()).hexdigest()
                for path in sorted(Path(folder).iterdir()) if ZIP.fullmatch(path.name)}
    others = {other["tag_name"]: zips(other) for other in published(releases)}
    return attached, missing(Path(page).read_text(encoding="utf-8"), attached, others) + changed(attached, others)


def fetch(repo):
    """Every release of ``repo``, from GitHub's API; drafts only for someone who may edit them."""
    text = subprocess.run(["gh", "api", "--paginate", "--slurp", f"repos/{repo}/releases?per_page=100"],
                          check=True, capture_output=True, text=True).stdout
    return [release for page in json.loads(text) for release in page]


def main(argv=None, fetch=fetch):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--tag", help="the tag of a release on GitHub, a draft or a published one")
    parser.add_argument("--page", help="the page's text, before the release exists (with --files)")
    parser.add_argument("--files", help="the folder with the files to attach (with --page)")
    parser.add_argument("--repo", default="UnBBayes/unbbayes")
    args = parser.parse_args(argv)
    if bool(args.tag) == bool(args.page) or bool(args.page) != bool(args.files):
        parser.error("give --tag, or --page and --files")
    releases = fetch(args.repo)
    try:
        attached, wrong = (check_release(releases, args.tag) if args.tag
                           else check_files(releases, args.page, args.files))
    except ValueError as e:
        attached, wrong = {}, [str(e)]
    for line in wrong:
        print("::error::" + line)
    print(f"{args.tag or args.page}: {len(attached)} core and plug-in ZIPs attached, {len(wrong)} problems")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
