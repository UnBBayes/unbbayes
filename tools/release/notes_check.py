#!/usr/bin/env python3
"""Report bug fixes merged since a component's last tag that have no line in its RELEASE.txt (#1101).

Why: release 4.48.85 shipped with 12 fixes missing from the BUG LIST (#1000), because nothing compared
what was merged with what the notes said. This check does, before the tag:

1. It lists the commits between the last tag and the release commit that touch the component
   (``git log <since>..<to> -- <paths>``) and collects every ``#n`` their messages mention.
2. It asks GitHub what each number is. An issue counts as itself; a pull request counts as the
   issues it closes ("Fixes #n" in its body, GitHub's ``closingIssuesReferences``).
3. A *fix* is one of those issues that is closed and carries the ``bug`` label (``--label``).
4. The fix is *listed* when its number is a Request ID of a row of the component's RELEASE.txt at
   ``<to>`` (a row of the release-notes table, ``<number>\\t<ids>\\t...``), in this release's section
   or an earlier one. An earlier section counts because a commit after the tag may follow up a fix
   that already shipped, and because a fixes-only release cut from its own branch (Learning 1.14.12)
   leaves its fixes' main-line commits inside the range. A release-note fragment of the component that
   isn't assembled yet (``release-notes/<component>/``, #2797) lists its issues too.
5. A fix named in another component's RELEASE.txt instead (a commit that touched two modules) is
   printed for information and does not fail the check.

Every other fix is reported, with the commits that mention it, and the exit code is 1.
A fix that rightly has no line (tests, the build or the docs only: README.txt's "Changes to tests,
the build or the docs are not counted") is named with ``--ignore N:reason``, so the reason is on
record in the release issue instead of the fix going unseen.

Usage (from the repository root)::

    # the core: its code is src/, its notes RELEASE.txt
    python3 tools/release/notes_check.py --since v4.49.0
    # a plug-in: its notes are <module>/RELEASE.txt and its code the module folder
    python3 tools/release/notes_check.py --since learning-v1.15.0 \\
        --notes modules/unbbayes.learning/RELEASE.txt
    # say why a fix has no line
    python3 tools/release/notes_check.py --since v4.49.0 --ignore "1924:flaky test only"

It needs ``git`` and, for step 2, ``gh`` signed in (read access is enough). Written for Python 3.9,
the macOS system Python, with no third-party modules.
"""

import argparse
import json
import re
import subprocess
import sys

REPO = "UnBBayes/unbbayes"

# A row of a RELEASE.txt table: "<number>TAB<request ids>TAB...". The ids are GitHub issue numbers,
# separated by commas ("444, 918"); older rows may have none. Header rows ("Number\tRequest ID") and
# prose never start with a digit and a tab.
_ROW = re.compile(r"^\d+\t([^\t]*)\t", re.MULTILINE)

# "#123" in a commit message: an issue or a pull request of this repository. "owner/repo#123" names
# another repository, so a word character or slash right before the "#" rules it out.
_REF = re.compile(r"(?<![\w/])#(\d+)\b")

# GitHub answers at most this many aliased lookups per GraphQL query without complaint.
_BATCH = 50


def run(args, cwd=None):
    """Run a command and return its standard output as text; raise on a non-zero exit."""
    return subprocess.run(args, cwd=cwd, check=True, capture_output=True, text=True).stdout


def notes_ids(text):
    """Return the set of issue numbers named as Request IDs in the table rows of a RELEASE.txt text."""
    ids = set()
    for match in _ROW.finditer(text or ""):
        ids.update(int(n) for n in re.findall(r"\d+", match.group(1)))
    return ids


def show(ref, path, cwd=None):
    """Return the text of ``path`` at ``ref``, or "" when the file did not exist there."""
    try:
        return run(["git", "show", "%s:%s" % (ref, path)], cwd=cwd)
    except subprocess.CalledProcessError:
        return ""


# A pending release-note fragment: release-notes/<component>/<issue>.<type>[.<word>].md, and its "also: 3049" line (#2797).
_FRAGMENT = re.compile(r"release-notes/([^/]+)/(\d+)\.(?:feature|fix|breaking)(?:\.[^/]+)?\.md")
_ALSO = re.compile(r"^also:(.*)$", re.MULTILINE)


def fragment_ids(to, cwd=None):
    """Return ``{component: {issue number, ...}}`` of the release-note fragments at ``to``."""
    ids = {}
    for path in run(["git", "ls-tree", "-r", "--name-only", to, "--", "release-notes"], cwd=cwd).splitlines():
        match = _FRAGMENT.fullmatch(path)
        if match:
            also = " ".join(_ALSO.findall(show(to, path, cwd)))
            ids.setdefault(match.group(1), set()).update([int(match.group(2))] + [int(n) for n in re.findall(r"\d+", also)])
    return ids


def component_of(to, notes, cwd=None):
    """Return the artifactIds of the poms at ``to`` in the folder of ``notes``, and in the ones just below it (the SBN plug-in's
    notes are in its parent's folder): the components whose fragments belong to ``notes``."""
    folder = notes.rpartition("/")[0]
    if not folder:
        return {"unbbayes"}
    paths = run(["git", "ls-tree", "-r", "--name-only", to, "--", folder], cwd=cwd).splitlines()
    poms = [p for p in paths if p.rpartition("/")[2] == "pom.xml" and p.count("/") <= folder.count("/") + 2]
    found = set()
    for pom in poms:
        text = re.sub(r"<(parent|dependencies|build|dependencyManagement)>.*?</\1>", "", show(to, pom, cwd), flags=re.S)
        found.update(re.findall(r"<artifactId>\s*([^<\s]+)", text)[:1])
    return found


def other_notes(to, notes, cwd=None):
    """Return ``{issue number: [path, ...]}`` for the Request IDs of every RELEASE.txt at ``to``
    other than ``notes``: where a fix the component's notes lack is listed instead."""
    files = run(["git", "ls-tree", "-r", "--name-only", to], cwd=cwd).split()
    where = {}
    for path in files:
        if path.rpartition("/")[2] == "RELEASE.txt" and path != notes:
            for number in notes_ids(show(to, path, cwd)):
                where.setdefault(number, []).append(path)
    return where


def commit_refs(since, to, paths, cwd=None):
    """Return ``{number: [short sha, ...]}`` for every ``#n`` in the messages of the commits that
    touch ``paths`` between ``since`` and ``to``, merge commits included (a pull request's merge
    commit is often the only one that names it)."""
    out = run(["git", "log", "--format=%h%x00%B%x1e", "%s..%s" % (since, to), "--"] + list(paths), cwd=cwd)
    refs = {}
    for record in out.split("\x1e"):
        if "\x00" not in record:
            continue
        sha, body = record.strip().split("\x00", 1)
        for number in sorted({int(n) for n in _REF.findall(body)}):
            refs.setdefault(number, []).append(sha)
    return refs


def github_lookup(numbers, repo=REPO):
    """Ask GitHub what each number is; return ``{number: [issue, ...]}``.

    Each issue is a dict ``{"number", "title", "closed", "labels"}``. A number that is an issue maps
    to itself; a pull request maps to the issues it closes; a number GitHub doesn't know maps to [].
    Uses ``gh api graphql`` in batches of ``_BATCH`` aliased ``issueOrPullRequest`` lookups.
    """
    owner, name = repo.split("/")
    issue_fields = "number title state labels(first: 30) { nodes { name } }"
    found = {}
    numbers = sorted(numbers)
    for start in range(0, len(numbers), _BATCH):
        chunk = numbers[start:start + _BATCH]
        parts = [
            "n%d: issueOrPullRequest(number: %d) { __typename "
            "... on Issue { %s } "
            "... on PullRequest { closingIssuesReferences(first: 20) { nodes { %s } } } }"
            % (n, n, issue_fields, issue_fields)
            for n in chunk
        ]
        query = 'query { repository(owner: "%s", name: "%s") { %s } }' % (owner, name, " ".join(parts))
        # A number that isn't an issue or pull request makes GitHub add an error but still answer the
        # rest, and gh then exits non-zero: read the data either way.
        proc = subprocess.run(["gh", "api", "graphql", "-f", "query=" + query], capture_output=True, text=True)
        try:
            data = json.loads(proc.stdout)["data"]["repository"]
        except (ValueError, KeyError, TypeError):
            raise SystemExit("gh api graphql failed: %s" % (proc.stderr.strip() or proc.stdout[:300]))
        for n in chunk:
            node = data.get("n%d" % n)
            if not node:
                found[n] = []
            elif node["__typename"] == "PullRequest":
                found[n] = [_issue(i) for i in node["closingIssuesReferences"]["nodes"]]
            else:
                found[n] = [_issue(node)]
    return found


def _issue(node):
    """Turn a GraphQL issue node into the plain dict ``github_lookup`` returns."""
    return {
        "number": node["number"],
        "title": node["title"],
        "closed": node["state"] == "CLOSED",
        "labels": sorted(label["name"] for label in node["labels"]["nodes"]),
    }


def missing_fixes(refs, lookup, listed, label="bug", ignore=None):
    """Return the unlisted fixes, sorted by issue number.

    ``refs`` is ``commit_refs``'s map, ``lookup`` maps each of its numbers to issues (as
    ``github_lookup``), ``listed`` is the set of Request IDs in the component's notes. Each result
    is the issue dict plus ``"commits"``, the shas that mention it (directly or through a pull
    request). Issues in ``ignore`` (a dict number -> reason) are left out.
    """
    ignore = ignore or {}
    fixes = {}
    for number, shas in refs.items():
        for issue in lookup.get(number, []):
            if not issue["closed"] or label not in issue["labels"]:
                continue
            entry = fixes.setdefault(issue["number"], dict(issue, commits=[]))
            entry["commits"].extend(s for s in shas if s not in entry["commits"])
    return [fixes[n] for n in sorted(fixes) if n not in listed and n not in ignore]


def default_paths(notes):
    """The folders whose commits count for the component of ``notes``: ``src`` for the core's
    root RELEASE.txt, else the folder the RELEASE.txt is in (a plug-in's module)."""
    folder = notes.rpartition("/")[0]
    return [folder] if folder else ["src"]


def parse_ignore(values):
    """Turn ``["1924:flaky test only", ...]`` into ``{1924: "flaky test only"}``."""
    out = {}
    for value in values or []:
        number, _, reason = value.partition(":")
        if not number.strip().lstrip("#").isdigit() or not reason.strip():
            raise SystemExit("--ignore takes NUMBER:reason, got %r" % value)
        out[int(number.strip().lstrip("#"))] = reason.strip()
    return out


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--since", required=True, help="the component's last release tag, e.g. v4.49.0")
    parser.add_argument("--to", default="HEAD", help="the release commit (default HEAD)")
    parser.add_argument("--notes", default="RELEASE.txt", help="the component's RELEASE.txt (default: the core's)")
    parser.add_argument("--path", action="append", help="folders whose commits count (default: see default_paths)")
    parser.add_argument("--label", default="bug", help="the label that marks a fix (default bug)")
    parser.add_argument("--ignore", action="append", metavar="N:REASON", help="a fix that rightly has no line, and why")
    parser.add_argument("--repo", default=REPO, help="GitHub repository (default %s)" % REPO)
    args = parser.parse_args(argv)

    paths = args.path or default_paths(args.notes)
    ignore = parse_ignore(args.ignore)
    refs = commit_refs(args.since, args.to, paths)
    listed = notes_ids(show(args.to, args.notes))
    if not listed:
        raise SystemExit("%s has no release-notes rows at %s: check --notes and --to" % (args.notes, args.to))
    pending = fragment_ids(args.to)
    own = component_of(args.to, args.notes)
    listed = listed.union(*(ids for name, ids in pending.items() if name in own))
    lookup = github_lookup(refs, args.repo) if refs else {}
    unlisted = missing_fixes(refs, lookup, listed, args.label, ignore)
    elsewhere = other_notes(args.to, args.notes)
    for name, ids in pending.items():
        if name not in own:
            for number in ids:
                elsewhere.setdefault(number, []).append("release-notes/" + name)
    missing = [fix for fix in unlisted if fix["number"] not in elsewhere]

    print("Notes check: %s..%s, %s, commits under %s" % (args.since, args.to, args.notes, ", ".join(paths)))
    print("  issue and PR numbers in those commits: %d" % len(refs))
    for number, reason in sorted(ignore.items()):
        print("  ignored #%d: %s" % (number, reason))
    for fix in unlisted:
        if fix["number"] in elsewhere:
            print("  listed elsewhere #%d in %s: %s" % (fix["number"], ", ".join(elsewhere[fix["number"]]), fix["title"]))
    if not missing:
        print("OK: every closed '%s' issue those commits name has a line in %s." % (args.label, args.notes))
        return 0
    print("MISSING: %d fix(es) with no line in %s at %s:" % (len(missing), args.notes, args.to))
    for fix in missing:
        print("  #%d  %s  (commits %s)" % (fix["number"], fix["title"], ", ".join(fix["commits"])))
    print("Add a BUG LIST line for each (and raise the version), or re-run with --ignore N:reason.")
    return 1


if __name__ == "__main__":
    sys.exit(main())
