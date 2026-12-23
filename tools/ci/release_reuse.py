#!/usr/bin/env python3
"""Can a push to a release branch or a release tag reuse a green Build instead of testing again? (#2612, #1508)

A release branch gets commits that only change version numbers: the release commit (`set_versions.py`, which turns
1.16.0-SNAPSHOT into 1.16.0) and its reverts. A release tag is then pushed on a commit its release branch has
already built. Each such push ran the whole Build again, 12 to 115 minutes, to test code that a green run had
already tested. This script finds that run: the nearest first-parent ancestor of HEAD (HEAD itself included) that
had a successful Build on a push to a release branch or a release tag, and whose tree differs from HEAD's only in
version lines, exactly the lines `tools/release/set_versions.py` writes:

  pom.xml                                  <version>V</version>: the project's own, or that of a <dependency> or
                                           <parent> on an UnBBayes module (an artifactId in tools/release/versions.txt)
  plugin.xml                               version="V" on the <plugin> element, and a library path NAME-V.jar whose
                                           NAME is an UnBBayes module
  src/main/resources/application.properties  version=V

where V is a version number (digits and dots, an optional qualifier such as -SNAPSHOT). Anything else, a file added,
removed or renamed, another file, another line, a line added or removed, a property such as
<unbbayes.core.release>, or the version of a third-party dependency, Maven plugin or bundled jar (#2612 review: a
release branch may get such a bump, and it must be tested), means no reuse. Every doubt answers `run` (fail safe):
this script decides only when to spend less.

    gh run list --workflow Build --event push --status success --limit 200 --json headSha,headBranch,databaseId,url \\
      | python3 tools/ci/release_reuse.py --head HEAD [--depth 30] [--self RUN_ID] [--github-output FILE]
            [--ref-pattern '^ci-probe/']    # a probe branch: reuse only probe runs (and never on a release push)

With --github-output, `release_reuse=<run id>` is appended for a reuse and nothing otherwise, so the workflow's jobs,
which test `== ''`, run on an empty value.
"""
import argparse
import difflib
import json
import re
import subprocess
import sys

# what a release push is: a release branch, or one of the release tags Build runs on
RELEASE_REF = re.compile(r"^(release/.+|v\d.*|(mcp|web|learning|plugins|assistant)-v\d.*)$")
# --ref-pattern may only narrow the fast path to probe branches (ci-probe/...), which fire no release workflow: a probe
# exercises this code without a release ref, and its runs never count for a release push (RELEASE_REF excludes them)
PROBE_PREFIX = "^ci-probe/"

_V = r"\d+(?:\.\d+)+(?:-[A-Za-z0-9.]+)?"
# each pattern masks the version in one kind of line set_versions writes; group 1 and 2 are kept
_MASKS = {
    "pom.xml": [re.compile(r"^(\s*<version>)" + _V + r"(</version>\s*)$")],
    "plugin.xml": [re.compile(r"(<plugin\s[^>]*?\bversion=\")" + _V + r"(\")"),
                   re.compile(r"(<library\s[^>]*?\bpath=\"[^\"]*?-)" + _V + r"(\.jar\")")],
    "application.properties": [re.compile(r"^(version=)" + _V + r"(\s*)$")],
}


def kind(path):
    """The kind of file whose version lines may differ, or None."""
    if path == "pom.xml" or path.endswith("/pom.xml"):
        return "pom.xml"
    if path.endswith("/plugin.xml"):
        return "plugin.xml"
    if path == "src/main/resources/application.properties":
        return "application.properties"
    return None


def mask(line, k):
    """The line with the version set_versions writes replaced by a marker, or None when it holds no such version."""
    for pattern in _MASKS[k]:
        masked, n = pattern.subn(lambda m: m.group(1) + "<V>" + m.group(2), line)
        if n:
            return masked
    return None


VERSIONS_FILE = "tools/release/versions.txt"
_COMMENTS = re.compile(r"<!--.*?-->", re.S)
_TAG = re.compile(r"<(/?)([A-Za-z_][\w.:-]*)\b[^>]*?(/?)>")
_ARTIFACT_ID = re.compile(r"<artifactId>\s*([^<\s]+)\s*</artifactId>")


def read_modules(text):
    """The artifactIds of tools/release/versions.txt: the UnBBayes modules whose versions set_versions writes."""
    modules = set()
    for line in (text or "").splitlines():
        line = line.split("#", 1)[0].split()
        if line:
            modules.add(line[0])
    return modules


def pom_version_owners(text):
    """{line index: (element, artifactId)} for each <version> line of a pom: the element the version belongs to
    (project, parent, dependency, plugin, ...) and that element's artifactId (None if it has none)."""
    text = _COMMENTS.sub(lambda m: re.sub(r"[^\n]", " ", m.group(0)), text)
    starts = [0] + [i + 1 for i, c in enumerate(text) if c == "\n"]
    stack, owners = [], {}

    def line_of(pos):
        lo, hi = 0, len(starts) - 1
        while lo < hi:
            mid = (lo + hi + 1) // 2
            if starts[mid] <= pos:
                lo = mid
            else:
                hi = mid - 1
        return lo

    for m in _TAG.finditer(text):
        closing, name, empty = m.group(1), m.group(2), m.group(3)
        if empty:
            continue
        if closing:
            while stack and stack.pop()["name"] != name:
                pass
            continue
        if name == "artifactId" and stack:
            found = _ARTIFACT_ID.match(text, m.start())
            if found and stack[-1].get("artifactId") is None:
                stack[-1]["artifactId"] = found.group(1)
        if name == "version" and stack:
            owners[line_of(m.start())] = stack[-1]
        stack.append({"name": name, "artifactId": None})
    return {i: (frame["name"], frame["artifactId"]) for i, frame in owners.items()}


def written_by_release(owner, modules):
    """Whether set_versions writes the <version> of this owner: the project's own, or a dependency or parent on an
    UnBBayes module. A third-party dependency, a Maven plugin or anything else is not."""
    element, artifact = owner
    return element == "project" or (element in ("dependency", "parent") and artifact in modules)


_LIBRARY = re.compile(r"<library\s[^>]*?\bpath=\"(?:[^\"]*/)?([^\"/]*?)-" + _V + r"\.jar\"")


def library_written_by_release(line, modules):
    """A plugin.xml line with a library path: set_versions renames only NAME-V.jar of an UnBBayes module."""
    found = _LIBRARY.search(line)
    return found is None or found.group(1) in modules


def version_only(path, old, new, modules=()):
    """(True, '') when the two texts of one file differ only in version lines the release commit writes; else
    (False, why). modules: the UnBBayes artifactIds (read_modules), whose dependency versions and jars it writes."""
    k = kind(path)
    if k is None:
        return False, "%s is not a file whose version lines the release commit writes" % path
    modules = set(modules)
    a, b = old.splitlines(), new.splitlines()
    owners_a = owners_b = None
    for op, i1, i2, j1, j2 in difflib.SequenceMatcher(None, a, b, autojunk=False).get_opcodes():
        if op == "equal":
            continue
        if op != "replace" or i2 - i1 != j2 - j1:
            return False, "%s: lines added or removed (line %d)" % (path, i1 + 1)
        for i, j in zip(range(i1, i2), range(j1, j2)):
            x, y = a[i], b[j]
            mx, my = mask(x, k), mask(y, k)
            if mx is None or my is None or mx != my:
                return False, "%s: line %d changes more than a version: %r" % (path, i + 1, y.strip()[:80])
            if k == "pom.xml":
                if owners_a is None:
                    owners_a, owners_b = pom_version_owners(old), pom_version_owners(new)
                for owner in (owners_a.get(i, ("?", None)), owners_b.get(j, ("?", None))):
                    if not written_by_release(owner, modules):
                        return False, ("%s: line %d is the version of %s %s, which the release commit does not write"
                                       % (path, i + 1, owner[0], owner[1] or "(no artifactId)"))
            elif k == "plugin.xml":
                if not (library_written_by_release(x, modules) and library_written_by_release(y, modules)):
                    return False, ("%s: line %d renames a library that is not an UnBBayes module: %r"
                                   % (path, i + 1, y.strip()[:80]))
    return True, ""


def git(*args):
    return subprocess.run(["git", *args], check=True, capture_output=True, text=True).stdout


def tree_differs_only_in_versions(base, head):
    """(True, '') when the trees of the two commits differ only in version lines; else (False, why)."""
    out = git("diff", "--no-renames", "--name-status", base, head)
    try:
        modules = read_modules(git("show", "%s:%s" % (head, VERSIONS_FILE)))
    except subprocess.CalledProcessError:
        modules = set()  # no versions file, no module known: only the project's own and the plugin's own version
    for row in out.splitlines():
        status, path = row.split("\t", 1)
        if status != "M":
            return False, "%s %s (only modified files may differ)" % (status, path)
        if kind(path) is None:
            return False, "%s changed, and it is not a file whose version lines the release commit writes" % path
        ok, why = version_only(path, git("show", "%s:%s" % (base, path)), git("show", "%s:%s" % (head, path)),
                               modules)
        if not ok:
            return False, why
    return True, ""


def ref_pattern(pattern=None):
    """The pattern of the head branches whose runs may be reused: the release refs, or a ci-probe/ pattern."""
    if not pattern:
        return RELEASE_REF
    if not pattern.startswith(PROBE_PREFIX):
        raise ValueError("--ref-pattern must start with %s, got %r" % (PROBE_PREFIX, pattern))
    return re.compile(pattern)


def green_release_runs(runs, self_id=None, pattern=None):
    """{sha: run} for the successful release-branch and release-tag push runs, the newest run first per commit."""
    refs = ref_pattern(pattern)
    found = {}
    for run in runs:
        if str(run.get("databaseId")) == str(self_id or ""):
            continue
        if refs.match(run.get("headBranch") or "") and run.get("headSha"):
            found.setdefault(run["headSha"], run)
    return found


def decide(head, runs, depth=30, self_id=None, pattern=None):
    """(run or None, report lines). Walks HEAD's first-parent ancestors, HEAD itself first."""
    green = green_release_runs(runs, self_id, pattern)
    report = []
    if not green:
        return None, ["no green Build on a release branch or tag to reuse: everything runs"]
    for sha in git("rev-list", "--first-parent", "--max-count=%d" % depth, head).split():
        run = green.get(sha)
        if run is None:
            continue
        ok, why = tree_differs_only_in_versions(sha, head)
        if ok:
            report.append("reuse: %s differs from %s only in version lines, and its Build passed: %s"
                          % (head[:8] if len(head) >= 8 else head, sha[:8], run.get("url") or run.get("databaseId")))
            return run, report
        report.append("not %s (green run %s): %s" % (sha[:8], run.get("databaseId"), why))
    report.append("no green release Build within %d first-parent commits differs only in version lines: everything runs"
                  % depth)
    return None, report


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--head", default="HEAD")
    p.add_argument("--depth", type=int, default=30, help="first-parent commits to look back (default 30)")
    p.add_argument("--self", dest="self_id", default="", help="this run's id, never reused")
    p.add_argument("--github-output", help="append release_reuse=<run id> on a reuse")
    p.add_argument("--ref-pattern", default="", help="probe only: the head branches to reuse, starting with ^ci-probe/")
    a = p.parse_args(argv)
    try:
        runs = json.load(sys.stdin)
        head = git("rev-parse", a.head).strip()
        run, report = decide(head, runs, a.depth, a.self_id, a.ref_pattern)
    except Exception as e:  # fail safe: any doubt runs everything
        run, report = None, ["could not decide (%s): everything runs" % e]
    print("\n".join(report))
    if run is not None and a.github_output:
        with open(a.github_output, "a") as f:
            f.write("release_reuse=%s\n" % run["databaseId"])
    return 0


if __name__ == "__main__":
    sys.exit(main())
