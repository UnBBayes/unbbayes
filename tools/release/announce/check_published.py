#!/usr/bin/env python3
"""Compare ``published.tsv`` with the ZIPs on GitHub's releases (#3344, #2943).

The page of a release that attaches no plug-ins links to the newest published ZIP of each one, and the list of those
ZIPs is ``published.tsv``. A plug-in may be published after the page is written, so run this again right before
publishing::

    python3 tools/release/announce/check_published.py          # versions, tags and checksums; needs gh
    python3 tools/release/announce/check_published.py --open   # also ask for each link, as a browser would

It fails when a plug-in of ``plugins.tsv`` has no line, when a newer version is published, when the ZIP isn't on the
release that the line names, when its SHA-256 is another one, and when the same file name is on two releases with
different contents (``KNOWN_OLD`` has the one old case). Drafts and pre-releases don't count.
"""

import argparse
import json
import re
import subprocess
import sys
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import render  # noqa: E402

ZIP = re.compile(r"^(?P<artifact>.+)-(?P<version>\d+(?:\.\d+)+)-dist\.zip$")


#: Releases that hold an older file under a name that was used again later: ``{(artifactId, version): {tag}}``. A published
#: release doesn't change, so they stay as they are. Don't add a new case: give the plug-in a new version instead.
KNOWN_OLD = {("unbbayes.prs.mln", "1.0.7"): {"v4.49.0"}}  # fixes made after 4.49.0 kept the version (#2099, #2943)


def number(version):
    """``1.10.0`` as ``(1, 10, 0)``, so that it is newer than ``1.9.0``."""
    return tuple(int(part) for part in version.split("."))


def zips(releases):
    """Return ``{artifactId: {version: {tag: SHA-256}}}`` from the releases of GitHub's API."""
    found = {}
    for release in releases:
        if release["draft"] or release["prerelease"]:
            continue
        for asset in release["assets"]:
            match = ZIP.match(asset["name"])
            if match:
                sha = (asset.get("digest") or "").replace("sha256:", "")
                found.setdefault(match["artifact"], {}).setdefault(match["version"], {})[release["tag_name"]] = sha
    return found


def problems(plugins, published, found):
    """Return what is wrong, one sentence each. An empty list means that every link is right."""
    wrong = [f"{name}: published.tsv has no line for it" for name in plugins if name not in published]
    for name, (version, tag, sha) in published.items():
        versions = found.get(name, {})
        if not versions:
            wrong.append(f"{name}: no release has its ZIP")
            continue
        newest = max(versions, key=number)
        if number(newest) > number(version):
            wrong.append(f"{name}: {newest} is published ({', '.join(versions[newest])}), published.tsv says {version}")
        tags = versions.get(version, {})
        if tag not in tags:
            wrong.append(f"{name}: {version} is not on the release {tag}")
        elif tags[tag] != sha:
            wrong.append(f"{name}: {version} on {tag} has the SHA-256 {tags[tag] or 'unknown'}, published.tsv says {sha}")
        known = KNOWN_OLD.get((name, version), set())
        if len({other for on, other in tags.items() if on not in known}) > 1:
            wrong.append(f"{name}: {version} is on {', '.join(tags)} with different contents")
    return wrong


def fetch(repo):
    """Every release of ``repo``, from GitHub's API. ``gh`` prints one JSON list per page."""
    text = subprocess.run(["gh", "api", "--paginate", f"repos/{repo}/releases?per_page=100"],
                          check=True, capture_output=True, text=True).stdout
    decoder, releases, at = json.JSONDecoder(), [], 0
    while at < len(text):
        page, at = decoder.raw_decode(text, at)
        releases += page
        while at < len(text) and text[at].isspace():
            at += 1
    return releases


def opens(url):
    """Whether the link leads to a file; only the headers are read."""
    try:
        with urllib.request.urlopen(urllib.request.Request(url, method="HEAD"), timeout=60) as answer:
            return answer.status == 200
    except OSError:
        return False


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--open", action="store_true", help="also ask for each link")
    parser.add_argument("--repo", default=render.REPO)
    args = parser.parse_args(argv)
    plugins = [row[0] for row in render.read_plugins(HERE / "plugins.tsv")]
    published = render.read_published(HERE / "published.tsv")
    wrong = problems(plugins, published, zips(fetch(args.repo)))
    if args.open:
        for name, (version, tag, _) in published.items():
            url = render.zip_url(name, version, tag)
            if not opens(url):
                wrong.append(f"{name}: the link doesn't open: {url}")
    for line in wrong:
        print("::error::" + line)
    print(f"{len(published)} plug-ins compared with GitHub's releases{' and their links opened' if args.open else ''}: "
          f"{len(wrong)} problems")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
