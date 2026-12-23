#!/usr/bin/env python3
"""Does a push to main need the Build workflow to run its jobs? (#1508, merge queue)

With the merge queue on, the commit a push puts on main was already built and tested as a queue entry
(`merge_group`), so Build on that push tests nothing new. The one thing only a run on main can do is save the
Maven caches: they are keyed by the hash of every pom.xml, and pull requests and queue entries can read a cache
only when it was saved from main. So the answer is:

  skip  the queue is on (--queue on), the base commit is known, and no pom.xml changed since it
  run   anything else: the queue is not on, the base is unknown, or a pom.xml changed (new caches to save)

Every doubt answers `run` (fail safe): this script decides only when to spend less.

    git diff --name-only BASE HEAD | python3 tools/ci/main_push.py --queue "$MERGE_QUEUE" --base BASE [--github-output FILE]

The changed paths come on standard input, one per line. With --github-output, `build=skip` is appended to that
file for a skip and nothing for a run, so the workflow's jobs, which test `!= 'skip'`, run on an empty value.
"""
import argparse
import sys


def is_pom(path):
    """True for a Maven project file anywhere in the tree: each one is part of every cache key."""
    return path == "pom.xml" or path.endswith("/pom.xml")


def decide(queue, base, changed):
    """('skip' | 'run', reason). queue: the repository variable's value; base: the compared commit or ''; changed: paths."""
    if (queue or "").strip() != "on":
        return "run", "the merge queue switch (repository variable MERGE_QUEUE) is not 'on'"
    if not (base or "").strip():
        return "run", "no base commit to compare with, so what changed is unknown"
    poms = sorted(p for p in changed if is_pom(p))
    if poms:
        return "run", "pom.xml changed, so the Maven caches have a new key to save: " + ", ".join(poms[:5]) + (" ..." if len(poms) > 5 else "")
    return "skip", "the merge queue built and tested this commit, and no pom.xml changed since %s, so there is no cache to save" % base[:8]


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--queue", default="", help="the value of the repository variable MERGE_QUEUE")
    ap.add_argument("--base", default="", help="the commit the changed paths were compared with; empty when unknown")
    ap.add_argument("--github-output", default=None)
    a = ap.parse_args(argv)
    changed = [line.strip() for line in sys.stdin if line.strip()]
    verdict, why = decide(a.queue, a.base, changed)
    print("### Build on this push to main: %s" % verdict)
    print(why)
    if verdict == "skip" and a.github_output:
        with open(a.github_output, "a") as out:
            out.write("build=skip\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
