#!/usr/bin/env python3
"""Decides whether a run of .github/workflows/docs.yml deploys the site (#1859, #3129).

* A published release, of any product, builds and checks only. The Docs site workflow (docs-site.yml) starts when that run
  ends and deploys the composed site. Until #3129 a core or docs release put its own tag's tree online first, so for some
  minutes, or until the next deploy if Docs site failed, the site lacked the other products' newer pages.
* A manual run (``workflow_dispatch``) with a ``tag`` deploys that tag's tree: the way out when Docs site itself is broken.
* Nothing else deploys.

Usage in the workflow, after the checkout::

    python3 tools/mkdocs/docs_deploy.py --event "$EVENT" --tag "$DEPLOY_TAG"

It prints ``deploy=true|false`` (appended to ``$GITHUB_OUTPUT`` when set) and the reason on stderr. Pure logic is in
``decide`` so the rule is tested (test_docs_deploy.py).
"""
import argparse
import os
import sys


def decide(event, tag):
    """(deploy, reason) for `event` ("release" or "workflow_dispatch") of `tag`."""
    if not tag:
        return False, "no release tag: a check-only run"
    if event == "workflow_dispatch":
        return True, f"manual run with tag {tag}: its own tree goes online until the Docs site run that follows"
    if event == "release":
        return False, f"{tag} is a published release: this run builds and checks only, and Docs site deploys (#3129)"
    return False, f"event {event} never deploys"


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--event", required=True)
    ap.add_argument("--tag", default="")
    a = ap.parse_args(argv)
    deploy, why = decide(a.event, a.tag)
    print(f"deploy={'true' if deploy else 'false'}")
    print(f"docs deploy: {why}", file=sys.stderr)
    out = os.environ.get("GITHUB_OUTPUT")
    if out:
        with open(out, "a") as f:
            f.write(f"deploy={'true' if deploy else 'false'}\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
