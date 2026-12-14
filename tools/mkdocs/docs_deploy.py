#!/usr/bin/env python3
"""Decides whether a run of .github/workflows/docs.yml deploys the site (#1859).

The live site shows the tree of whichever tag deployed last. A release cut from an older commit (mcp-v*, web-v*, a core
patch from an old line) used to roll the site back to that commit's pages (2026-12-14: mcp-v1.1.0 deployed a tree without
the 4.49.0 pages). The rule now:

* a published ``docs-v*`` release deploys (it is cut on purpose from a reviewed commit of main or release/*; the workflow
  checks that before this step);
* a published core ``v*`` release deploys only when no ``docs-v*`` tag of the same or a newer version exists. Its own tree
  predates its pages when a docs release follows (versioning section 8); once a docs release exists, the core tag's tree is
  older and must not replace it;
* every other published release (``web-v*``, ``mcp-v*``, ``learning-v*``, ``plugins-v*``, ``assistant-v*``, ...) builds and
  checks only;
* a manual run (``workflow_dispatch``) with a ``tag`` deploys that tag: the rollback and redeploy path.

Usage in the workflow, after the checkout (full history, so the tags are there)::

    python3 tools/mkdocs/docs_deploy.py --event "$EVENT" --tag "$DEPLOY_TAG"

It prints ``deploy=true|false`` (appended to ``$GITHUB_OUTPUT`` when set) and the reason on stderr. Pure logic is in
``decide`` so the rule is tested (test_docs_deploy.py).
"""
import argparse
import os
import re
import subprocess
import sys

NUM = re.compile(r"(\d+(?:\.\d+)*)")


def version(tag):
    """The numeric version in a tag (``v4.49.0`` -> (4, 49, 0), ``docs-v4.49.0`` -> (4, 49, 0), ``v5.0.0-rc1`` -> (5, 0, 0)), or None."""
    m = NUM.search(tag.split("v", 1)[1]) if "v" in tag else None
    return tuple(int(x) for x in m.group(1).split(".")) if m else None


def decide(event, tag, docs_tags):
    """(deploy, reason) for `event` ("release" or "workflow_dispatch") of `tag`, given the existing ``docs-v*`` tags."""
    if not tag:
        return False, "no release tag: a check-only run"
    if event == "workflow_dispatch":
        return True, f"manual run with tag {tag}: redeploy or rollback"
    if event != "release":
        return False, f"event {event} never deploys"
    if tag.startswith("docs-v"):
        return True, f"{tag} is a docs release"
    if re.match(r"^v\d", tag):
        mine = version(tag)
        newer = sorted(t for t in docs_tags if mine is not None and (version(t) or ()) >= mine)
        if newer:
            return False, f"{tag}'s tree predates its docs release {newer[0]}; the site must not go back to it"
        return True, f"{tag} is a core release and no docs-v tag of its version or newer exists"
    return False, f"{tag} is not a docs release or a core release: it builds and checks only (the site keeps the pages of the last docs or core release)"


def git_docs_tags():
    out = subprocess.run(["git", "tag", "--list", "docs-v*"], capture_output=True, text=True, check=True).stdout
    return out.split()


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--event", required=True)
    ap.add_argument("--tag", default="")
    ap.add_argument("--docs-tags", help="space-separated docs-v* tags instead of reading them from git (tests)")
    a = ap.parse_args(argv)
    tags = a.docs_tags.split() if a.docs_tags is not None else git_docs_tags()
    deploy, why = decide(a.event, a.tag, tags)
    print(f"deploy={'true' if deploy else 'false'}")
    print(f"docs deploy: {why}", file=sys.stderr)
    out = os.environ.get("GITHUB_OUTPUT")
    if out:
        with open(out, "a") as f:
            f.write(f"deploy={'true' if deploy else 'false'}\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
