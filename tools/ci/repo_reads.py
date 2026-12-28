"""A pytest plugin: fails when a test opens a file of this repository that the bridge jar check's ``paths`` don't name (#3992).

Some tests of mebn-learning need Java and run only in the build of the bridge jar, which a pull request starts through
``mebn-learning-bridge-check.yml``. A page of the docs that such a test read wasn't in that file's ``paths``: a change to the page
passed every check and broke the test on the release branch. A test that starts to read another file changes itself, so this build runs
and says what to add.

It sees what Python opens and the files it gives to a program such as Java. It doesn't see what a program opens by itself: name such a
file in ``paths`` by hand, like the .owl beside a .ubf.

Use: ``PYTHONPATH=../../tools/ci uv run pytest -p repo_reads tests/...``
"""
import os
import subprocess
import sys
from pathlib import Path

from test_workflow_paths import matches, pr_patterns

REPO = str(Path(__file__).resolve().parents[2]) + os.sep
WORKFLOW = "mebn-learning-bridge-check.yml"
_opened = set()
_missing = []


def _note(name, folder=""):
    if isinstance(name, (str, bytes, os.PathLike)):
        path = os.path.abspath(os.path.join(folder, os.fsdecode(name)))
        if path.startswith(REPO):
            _opened.add(path[len(REPO):].replace(os.sep, "/"))


def _hook(event, args):
    if event == "open":
        _note(args[0])
    elif event == "subprocess.Popen":
        _, given, folder, _ = args
        for a in [given] if isinstance(given, (str, bytes, os.PathLike)) else given:
            _note(a, os.fsdecode(folder or ""))


sys.addaudithook(_hook)


def unnamed():
    """The tracked files that were opened or given to a program so far and that no pattern of the workflow names."""
    tracked = subprocess.run(["git", "-C", REPO, "ls-files", "-z"], stdout=subprocess.PIPE, check=True).stdout.decode("utf-8")
    patterns = pr_patterns(WORKFLOW)
    return sorted(f for f in _opened & set(tracked.split("\0")) if not matches(patterns, f))


def pytest_sessionfinish(session):
    _missing[:] = unnamed()
    if _missing and not session.exitstatus:
        session.exitstatus = 1


def pytest_terminal_summary(terminalreporter):
    if _missing:
        terminalreporter.section("files that don't start this build", red=True)
        terminalreporter.line("These tests read them, but a change to them alone wouldn't run these tests. "
                              "Add them to `paths` in .github/workflows/%s:" % WORKFLOW)
        for f in _missing:
            terminalreporter.line("  " + f)
