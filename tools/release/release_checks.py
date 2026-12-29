#!/usr/bin/env python3
"""Run the release checks, on a release with the scripts of main (#3279).

A release branch keeps the scripts it was cut with, and those don't know the releases made since: ``release/mcp-1.3.0``
(#3145) and ``release/mebn-1.23.2`` (#3273) were red until someone copied main's scripts there. So on a release branch or
tag, and in a pull request into a release branch, this script fetches main's newest commit and runs the
``release_checks.py`` of that commit on this tree. Anywhere else it runs the checks beside it.

    python3 tools/release/release_checks.py tree --target "$TARGET"            # build.yml, job `build`
    python3 tools/release/release_checks.py pull-request --target "$TARGET" [--base HEAD^1]   # checks.yml, job `checks`

- ``tree``: RELEASE.txt and the poms agree with versions.txt, released sections are unchanged, every fragment can be
  assembled. On a release, also: every shipped version has its section, and the modules are built with the right core.
- ``pull-request``: each next version is one step from the released one; with ``--base``, the change edits no frozen
  section and its fragments name issues that exist.

``--target`` is the branch or tag that is checked, or the branch a pull request goes into. All checks of a command run, and
each failed one is named at the end. Needs git, and ``gh`` with a token for what GitHub is asked.

**If main can't be fetched, the run fails.** It never goes back to the branch's own copy.

**A pin.** If a change on main turns a release branch red by mistake, its captain can hold the branch at an older commit with
``tools/release/checks-commit.txt``: the commit's 40 digits on the first line, the reason on the second. The commit must be on
main; GitHub is asked, because CI has no history. A tag can't get a pin: fix main, then run the failed job again, which
fetches main again. The pin belongs to its branch, so the checks refuse the file anywhere else.

**What older branches rely on.** This file on a release branch is as old as the branch, and it starts main's copy with the
command line of ``start_from_main``. Main must keep accepting each one ever used: ``test_release_checks.py`` lists them.
"""

import argparse
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
FOLDER = "tools/release"
VERSIONS = FOLDER + "/versions.txt"
PIN = FOLDER + "/checks-commit.txt"
EXCEPTIONS = FOLDER + "/frozen-notes-exceptions.txt"


class Stop(Exception):
    """The checks can't be run; the message says why."""


def on_release(target):
    """True for a release branch or any tag, as CI names them: ``release/4.52.0`` (a pull request's base branch),
    ``refs/heads/release/4.52.0``, ``refs/tags/v4.52.0``."""
    return re.match(r"(?:refs/heads/)?release/.|refs/tags/.", target) is not None


def git(root, *args):
    """The output of ``git`` in ``root``, or ``Stop`` with git's own message."""
    done = subprocess.run(["git", "-C", str(root), *args], capture_output=True, text=True)
    if done.returncode:
        raise Stop(f"git {' '.join(args)}: {done.stderr.strip()}")
    return done.stdout


def fetch(root, *refspecs):
    """Fetch from origin, one commit deep in CI. Never with ``--depth`` anywhere else, not even in a clone that is shallow
    already: it would cut the history of every ref it fetches, for every worktree of that clone."""
    depth = ["--depth=1"] if os.environ.get("GITHUB_ACTIONS") == "true" else []
    git(root, "fetch", "--quiet", "--no-tags", *depth, "origin", *refspecs)


# ---------------------------------------------------------------- main's copy

def read_pin(root):
    """``(commit, reason)`` of the branch's pin, or None without one."""
    path = root / PIN
    if not path.is_file():
        return None
    lines = [line.strip() for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]
    if len(lines) != 2 or not re.fullmatch(r"[0-9a-f]{40}", lines[0]):
        raise Stop(f"{PIN}: expected two lines, a commit of main (40 digits) and the reason")
    return lines[0], lines[1]


def is_on_main(root, commit, repo):
    """Whether GitHub says that ``commit`` is main's newest commit or one before it."""
    done = subprocess.run(["gh", "api", f"repos/{repo}/compare/main...{commit}?per_page=1", "--jq", ".status"],
                          cwd=str(root), capture_output=True, text=True)
    if done.returncode:
        raise Stop(f"{PIN}: can't ask GitHub whether {commit} is on main: {done.stderr.strip()}")
    return done.stdout.strip() in ("behind", "identical")


def main_commit(root, repo):
    """``(commit, reason)`` of the scripts to run: main's newest commit and None, or the pin. The commit is fetched."""
    pin = read_pin(root)
    if pin and not is_on_main(root, pin[0], repo):
        raise Stop(f"{PIN}: {pin[0]} isn't a commit of main")
    fetch(root, pin[0] if pin else "refs/heads/main")
    return pin or (git(root, "rev-parse", "FETCH_HEAD").strip(), None)


def take_out(root, commit, folder):
    """Write ``tools/release`` as it is at ``commit`` into ``folder``; return the path of its ``release_checks.py``."""
    archive = Path(folder) / "release.zip"
    git(root, "archive", "--format=zip", f"--output={archive}", commit, FOLDER)
    with zipfile.ZipFile(archive) as files:
        files.extractall(folder)
    script = Path(folder) / FOLDER / "release_checks.py"
    if not script.is_file():
        raise Stop(f"{commit} has no {FOLDER}/release_checks.py")
    return script


def summary(text):
    """Add ``text`` to the job's summary on GitHub."""
    path = os.environ.get("GITHUB_STEP_SUMMARY")
    if path:
        with open(path, "a", encoding="utf-8") as out:
            out.write(text + "\n")


def start_from_main(root, args):
    """Run the checks with the scripts of main; return their exit code."""
    commit, reason = main_commit(root, args.repo)
    print(f"Release checks from main at {commit}", flush=True)
    if reason:
        line = f"The release checks are pinned to {commit}: {reason}"
        print(f"::warning file={PIN}::{line}", flush=True)
        summary(f"**{line}** (`{PIN}`)")
    with tempfile.TemporaryDirectory() as folder:
        script = take_out(root, commit, folder)
        command = [args.command, "--here", "--root", str(root), "--target", args.target, "--repo", args.repo]
        if args.command == "pull-request" and args.base:
            command += ["--base", args.base]
        return subprocess.run([sys.executable, str(script), *command]).returncode


# ---------------------------------------------------------------- the checks

def newest_core_tag(root):
    """The newest final ``v*`` tag on origin."""
    listing = git(root, "ls-remote", "--tags", "--refs", "origin", "refs/tags/v*")
    tags = re.findall(r"refs/tags/(v\d+(?:\.\d+)*)$", listing, re.M)
    if not tags:
        raise Stop("origin has no final v* tag")
    return max(tags, key=lambda tag: [int(part) for part in tag[1:].split(".")])


def tree_checks(root, args):
    """``[(name, command)]`` of ``tree``. Fetches the newest core tag."""
    tag = newest_core_tag(root)
    fetch(root, f"+refs/tags/{tag}:refs/tags/{tag}")
    about = ["--target", args.target, "--repo", args.repo]
    checks = [("notes", versions("--check-notes")),
              ("poms", versions("--check-poms")),
              ("frozen notes", versions("--check-frozen", "--tag", tag, *about)),
              ("fragments", fragments("--target", args.target))]
    if on_release(args.target):
        # on main and in other pull requests versions.txt may name the next patch, which has no section until its release
        checks.append(("shipped notes", versions("--check-shipped-notes", *about)))
        checks.append(("core version", versions("--check-core-version", "--target", args.target)))
    return checks


def pull_request_checks(root, args):
    """``[(name, command)]`` of ``pull-request``. Fetches every tag and release branch: the checks read their files and
    dates, never their history."""
    fetch(root, "+refs/tags/*:refs/tags/*", "+refs/heads/release/*:refs/remotes/origin/release/*")
    branch = re.sub(r"^refs/(?:heads|tags)/", "", args.target)
    checks = [("version steps", ["check_version_steps.py", "--root", ".", "--branch", branch,
                                 *(["--base", args.steps_base] if args.steps_base and not on_release(args.target) else [])])]
    if args.base:
        about = ["--base", args.base, "--repo", args.repo]
        checks += [("frozen notes", versions("--check-frozen-pr", "--target", args.target, *about)),
                   ("fragments", fragments("--target", args.target, *about))]
    return checks


def versions(*args):
    # the exceptions are about this tree's notes, so they are the tree's own
    return ["set_versions.py", VERSIONS, "--root", ".", "--exceptions", EXCEPTIONS, *args]


def fragments(*args):
    return ["fragments.py", "--root", ".", "check", *args]


def run_all(root, checks):
    """Run each check in ``root``, with the scripts beside this one; return the names of those that failed."""
    failed = []
    for name, (script, *args) in checks:
        print(f"--- {name}", flush=True)
        if subprocess.run([sys.executable, str(HERE / script), *args], cwd=str(root)).returncode:
            print(f"::error title=Release checks::{name} failed (the lines above say why)", flush=True)
            failed.append(name)
    return failed


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    commands = parser.add_subparsers(dest="command", required=True)
    for name in ("tree", "pull-request"):
        p = commands.add_parser(name)
        p.add_argument("--target", required=True, help="the branch or tag checked, or the branch a pull request goes into")
        p.add_argument("--repo", default="UnBBayes/unbbayes")
        p.add_argument("--root", default=HERE.parents[1], type=Path, help="the tree to check (default: this script's)")
        p.add_argument("--here", action="store_true", help="run the checks beside this script, on a release too")
        if name == "pull-request":
            p.add_argument("--base", help="the ref the pull request starts from")
            p.add_argument("--steps-base", help="the ref a change into main starts from: a wrong version step that is there already only warns")
    args = parser.parse_args(argv)
    root = args.root.resolve()
    try:
        if on_release(args.target) and not args.here:
            return start_from_main(root, args)
        if not on_release(args.target) and (root / PIN).exists():
            raise Stop(f"{PIN} belongs to a release branch only; delete it here")
        checks = tree_checks(root, args) if args.command == "tree" else pull_request_checks(root, args)
        failed = run_all(root, checks)
    except Stop as stop:
        print(f"::error title=Release checks::{stop}")
        return 1
    print(f"release checks ({args.command}): " + (f"failed: {', '.join(failed)}" if failed else f"all {len(checks)} passed"))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
