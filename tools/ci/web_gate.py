#!/usr/bin/env python3
"""The Web workflow's path decision and its always-reporting gate (#1733, #2839).

Run in web.yml:

    python3 tools/ci/web_gate.py affected < changed-files.txt   # prints web=true|false
    python3 tools/ci/web_gate.py gate                           # exits 1 when the gate fails

Why: a required check must report on every PR. web.yml used to filter its ``pull_request`` trigger by
path, so on a PR that cannot affect the web server (docs, python/, modules/...) the workflow never
started and its ``image`` check never reported; a required check that never reports blocks the merge.
Now the workflow always starts, the ``changes`` job decides with ``affected``, the heavy jobs run only
when it says ``web=true``, and the ``image-gate`` job always reports through ``gate``.

**The gate reads every web job, not only the image (#2839).** ``image-gate`` is the one required check of
this workflow, and GitHub merges on required checks only. While it read just ``changes`` and ``image``, the
``server`` job could fail in the merge queue and the pull request still merged: #2821 did, and the server's
tests were red on main. So the gate also takes the results of ``server``, ``client``, ``e2e`` and ``openapi``
and fails when one of them failed or was cancelled.

**One path list.** ``affected`` reads the patterns from web.yml's ``push`` trigger, the same list the
PR trigger used to carry (tools/ci/test_workflow_paths.py pins its decisions), with GitHub's matching:
patterns in order, ``*`` stops at ``/``, ``**`` does not, and a later ``!`` pattern removes a file. The
workflow runs when ANY changed file matches.
"""
from __future__ import annotations

import json
import os
import re
import sys
from pathlib import Path

WEB_YML = Path(__file__).resolve().parents[2] / ".github" / "workflows" / "web.yml"

#: GitHub's "list pull request files" API stops at 3000 files; a list that long may be cut, so run.
API_FILE_LIMIT = 3000


def section_items(text: str, header: str, key: str) -> list[str]:
    """The ``- 'x'`` items under ``<header>:`` ... ``<key>:`` of a workflow's ``on:`` block."""
    out, state = [], 0
    for line in text.splitlines():
        if state == 0 and re.match(r"^  %s:\s*$" % header, line):
            state = 1
        elif state == 1 and re.match(r"^  \S", line):
            break
        elif state == 1 and re.match(r"^    %s:\s*$" % key, line):
            state = 2
        elif state == 2:
            m = re.match(r"^      - '(.+)'\s*$", line)
            if not m:
                break
            out.append(m.group(1))
    return out


def glob_to_re(pattern: str) -> re.Pattern[str]:
    """GitHub's path glob as a regular expression: ``**/`` any folders, ``**`` anything, ``*`` no ``/``."""
    out, i = "", 0
    while i < len(pattern):
        if pattern.startswith("**/", i):
            out += "(?:.*/)?"
            i += 3
        elif pattern.startswith("**", i):
            out += ".*"
            i += 2
        elif pattern[i] == "*":
            out += "[^/]*"
            i += 1
        elif pattern[i] == "?":
            out += "[^/]"
            i += 1
        else:
            out += re.escape(pattern[i])
            i += 1
    return re.compile("^" + out + "$")


def matches(patterns: list[str], path: str) -> bool:
    """Whether ``path`` is in: the last pattern that matches it decides, and ``!`` means out."""
    matched = False
    for p in patterns:
        negative = p.startswith("!")
        if glob_to_re(p[1:] if negative else p).match(path):
            matched = not negative
    return matched


def web_patterns(text: str | None = None) -> list[str]:
    """web.yml's path list (its ``push`` trigger's ``paths:``)."""
    patterns = section_items(text if text is not None else WEB_YML.read_text(encoding="utf-8"), "push", "paths")
    if not patterns:
        raise SystemExit("web.yml has no push paths: the Web path list is missing")
    return patterns


def affected(files: list[str], patterns: list[str]) -> bool:
    """Whether a PR with these changed files can affect the web server.

    An empty list (the API answered nothing) or one at the API's limit (it may be cut) counts as yes:
    when in doubt, build.
    """
    files = [f for f in files if f]
    if not files or len(files) >= API_FILE_LIMIT:
        return True
    return any(matches(patterns, f) for f in files)


#: The web jobs the gate reads besides ``image``, in the order a failure is reported.
OTHER_JOBS = ("server", "client", "e2e", "openapi")


def gate(changes: str, web: str, image: str, draft: bool, others: dict[str, str] | None = None) -> tuple[bool, str]:
    """The gate's verdict and why, from the results of the ``changes`` job and of the web jobs.

    The other jobs are judged before the image, so that a failed test is named even when the image also
    failed. For them ``success`` and ``skipped`` pass: each has its own ``if`` (``openapi`` runs on pull
    requests only, ``server`` and ``e2e`` wait on a draft), and a job that did not apply is not a failure.
    Anything else fails, an empty result included: a job the workflow forgot to pass in must not pass.

    Args:
        changes: the ``changes`` job's result (``success``, ``failure``, ``cancelled``, ``skipped``).
        web: its ``web`` output (``true`` or ``false``).
        image: the ``image`` job's result.
        draft: whether the run is for a draft PR (``image`` waits for ready for review; a draft cannot
            merge, and marking it ready runs the workflow again, so this run's gate is not the last).
        others: job name to result for the other web jobs (``OTHER_JOBS``); ``None`` reads none of them.
    """
    if changes != "success":
        return False, f"the changes job did not succeed ({changes}), so nobody knows whether the image was needed"
    if web == "false":
        return True, "nothing in this PR can affect the web server: no image to build"
    bad = [f"{job} ({result or 'no result'})" for job, result in (others or {}).items() if result not in ("success", "skipped")]
    if bad:
        return False, "a web job did not succeed: " + ", ".join(bad)
    if image == "success":
        return True, "the image built and passed its smoke test" + (", and no web job failed" if others else "")
    if image == "skipped" and draft:
        return True, "a draft PR: the image builds when the PR is marked ready for review"
    return False, f"the image job did not succeed ({image})"


def _draft_from_event() -> bool:
    """Whether the event payload is a draft pull request (GITHUB_EVENT_PATH)."""
    path = os.environ.get("GITHUB_EVENT_PATH")
    if not path or not Path(path).is_file():
        return False
    event = json.loads(Path(path).read_text(encoding="utf-8"))
    return bool((event.get("pull_request") or {}).get("draft"))


def main(argv: list[str]) -> int:
    if argv[1:2] == ["affected"]:
        files = [line.strip() for line in sys.stdin]
        print("web=" + ("true" if affected(files, web_patterns()) else "false"))
        return 0
    if argv[1:2] == ["gate"]:
        others = {job: os.environ.get(job.upper(), "") for job in OTHER_JOBS}
        ok, why = gate(os.environ.get("CHANGES", ""), os.environ.get("WEB", ""), os.environ.get("IMAGE", ""),
                       _draft_from_event(), others)
        print(("pass: " if ok else "fail: ") + why)
        return 0 if ok else 1
    print(__doc__.split("\n\n")[1], file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
