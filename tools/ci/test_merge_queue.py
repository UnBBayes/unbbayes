"""Pins what the merge queue needs from the workflows (#1508).

The ruleset of main requires five checks: build, headless (build.yml), checks (checks.yml), image-gate (web.yml) and
labels (pr-labels.yml). In a merge queue GitHub runs them on a `merge_group` event; a workflow that does not start on
it never reports, and the queue waits until it times out.
"""
import re
import unittest
from pathlib import Path

WORKFLOWS = Path(__file__).resolve().parents[2] / ".github" / "workflows"
REQUIRED = {"build.yml": ("build", "headless"), "checks.yml": ("checks",), "web.yml": ("image-gate",),
            "pr-labels.yml": ("labels",)}


def text(name):
    return (WORKFLOWS / name).read_text(encoding="utf-8")


def triggers(name):
    """The top-level keys of the workflow's `on:` block."""
    block = re.search(r"^on:\n(.*?)^\S", text(name), re.S | re.M).group(1)
    return set(re.findall(r"^  ([a-z_]+):", block, re.M))


class MergeQueueTest(unittest.TestCase):
    def test_every_required_workflow_starts_on_a_queue_entry(self):
        for name, jobs in REQUIRED.items():
            self.assertIn("merge_group", triggers(name), name)
            for job in jobs:
                self.assertRegex(text(name), r"(?m)^  %s:\n" % re.escape(job), "%s has no job %s" % (name, job))

    def test_two_queue_entries_never_share_a_concurrency_group(self):
        # an entry has no pull request number: a group that ends in the number alone would be one group for the whole
        # queue, and with cancel-in-progress one entry would cancel the required check of another
        for name in REQUIRED:
            found = re.search(r"(?m)^  group: (.*)$", text(name))
            if name == "pr-labels.yml":                      # it has no group at all: see the test on its cancelled runs
                self.assertIsNone(found)
                continue
            self.assertRegex(found.group(1), r"\|\| github\.ref \}\}$", name)

    def test_a_queue_entry_is_selected_from_its_diff_with_the_tip_of_main(self):
        build = text("build.yml")
        select = build[build.index("\n  select:\n"):build.index("\n  build:\n")]
        self.assertIn("\n    if: github.event_name == 'pull_request' || github.event_name == 'merge_group'\n", select)
        # the base is the branch the queue merges into, so the diff holds the pull requests ahead in the queue too
        self.assertIn('origin "+$QUEUE_BASE_REF:refs/remotes/origin/queue-base"', select)
        self.assertIn("base=(--base refs/remotes/origin/queue-base --head HEAD)", select)
        self.assertIn("QUEUE_BASE_REF: ${{ github.event.merge_group.base_ref }}", select)
        # no macOS in the queue: the Mac jobs stay on pushes to main and the nightly run
        self.assertIn("(github.event_name == 'pull_request' || github.event_name == 'merge_group') && "
                      "fromJSON('[\"ubuntu-latest\",\"windows-latest\"]')", build)
        self.assertIn("github.event_name != 'pull_request' && github.event_name != 'merge_group' &&", build)

    def test_labels_passes_on_a_queue_entry_without_running_the_script(self):
        labels = text("pr-labels.yml")
        self.assertEqual(2, labels.count("if: github.event_name != 'merge_group'"))
        self.assertIn("if: github.event_name == 'merge_group'", labels)

    def test_no_run_of_the_required_labels_check_is_ever_cancelled(self):
        """A cancelled run of a required check counts as failed: a relabel blocked #2697 until the runs were re-run."""
        labels = text("pr-labels.yml")
        settings = "\n".join(line for line in labels.splitlines() if not line.lstrip().startswith("#"))
        self.assertNotIn("concurrency", settings)            # a group cancels waiting runs even with cancel-in-progress: false
        self.assertNotIn("cancel-in-progress", settings)
        # and no run judges a stale payload: the script gets a token to read the labels as they are now
        self.assertIn("  pull-requests: read\n", labels)
        self.assertIn("          GH_TOKEN: ${{ github.token }}\n        run: python3 tools/ci/pr_labels.py\n", labels)

    def test_the_web_gate_reads_the_queue_entrys_files(self):
        web = text("web.yml")
        self.assertIn('compare/$QUEUE_BASE...$QUEUE_HEAD', web)
        self.assertIn("-ge 300", web)


if __name__ == "__main__":
    unittest.main()
