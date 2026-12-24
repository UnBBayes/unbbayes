"""Pins how the push-triggered CI workflows queue (#1610, CI queue relief).

Rules, per workflow that runs on pushes to main:
  * pull requests and branches: one group per PR or ref, running runs are cancelled by a newer push;
  * main: ONE group named 'main' and cancel-in-progress false, so a run that has started is never cancelled, but of the
    runs waiting behind it only the newest is kept (a merge train of ten merges costs two runs, not ten);
  * release/**: a group per run (every release-branch commit is built);
  * tags: their own ref, never cancelled, and these workflows' tag triggers are not touched here.
Run: python3 -m unittest tools/ci/test_workflow_concurrency.py
"""
import pathlib
import re
import unittest

WF = pathlib.Path(__file__).resolve().parents[2] / ".github" / "workflows"
# Workflows whose group used to give main a group per run (no coalescing of waiting runs).
COALESCED = ["web", "python", "python-quick", "mcp-tests", "mcp-eval-tests", "mebn-learning"]


def group_and_cancel(name):
    text = (WF / f"{name}.yml").read_text()
    g = re.search(r"^concurrency:\n  group: (.+)\n  cancel-in-progress: (.+)$", text, re.M)
    assert g, f"{name}.yml has no top-level concurrency block"
    return g.group(1), g.group(2)


class ConcurrencyTest(unittest.TestCase):
    def test_main_pushes_share_one_group_and_are_never_cancelled(self):
        for name in COALESCED:
            group, cancel = group_and_cancel(name)
            self.assertIn("(github.ref == 'refs/heads/main' && 'main')", group, name)
            self.assertIn("github.ref != 'refs/heads/main'", cancel, name)        # false on main

    def test_release_branches_still_build_every_commit(self):
        for name in COALESCED:
            group, _ = group_and_cancel(name)
            self.assertIn("(startsWith(github.ref, 'refs/heads/release/') && github.run_id)", group, name)

    def test_pull_requests_get_a_group_per_pr(self):
        for name in COALESCED:
            group, _ = group_and_cancel(name)
            self.assertTrue(group.index("github.event.pull_request.number") < group.index("'main'"), name)


if __name__ == "__main__":
    unittest.main()
