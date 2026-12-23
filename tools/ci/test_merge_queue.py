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
            group = re.search(r"(?m)^  group: (.*)$", text(name)).group(1)
            self.assertRegex(group, r"\|\| github\.ref \}\}$", name)

    def test_a_queue_entry_runs_every_job_and_no_macos(self):
        build = text("build.yml")
        # the queue tests the merged result: `select` (a pull request) and `compat` (a push to main) do not run on
        # an entry, so their outputs are empty and the jobs that read them with != 'false' all run
        select = build[build.index("\n  select:\n"):build.index("\n  build:\n")]
        self.assertIn("\n    if: github.event_name == 'pull_request'\n", select)
        compat = build[build.index("\n  compat:\n"):build.index("\n  headless:\n")]
        self.assertIn("if: github.event_name == 'push' && github.ref == 'refs/heads/main'", compat)
        self.assertNotIn("merge_group", select + compat)
        # no macOS in the queue: the Mac jobs stay on pushes to main and the nightly run
        self.assertIn("(github.event_name == 'pull_request' || github.event_name == 'merge_group') && "
                      "fromJSON('[\"ubuntu-latest\",\"windows-latest\"]')", build)
        self.assertIn("github.event_name != 'pull_request' && github.event_name != 'merge_group' &&", build)

    def test_labels_passes_on_a_queue_entry_without_running_the_script(self):
        labels = text("pr-labels.yml")
        self.assertEqual(2, labels.count("if: github.event_name != 'merge_group'"))
        self.assertIn("if: github.event_name == 'merge_group'", labels)

    def test_the_web_gate_reads_the_queue_entrys_files(self):
        web = text("web.yml")
        self.assertIn('compare/$QUEUE_BASE...$QUEUE_HEAD', web)
        self.assertIn("-ge 300", web)


if __name__ == "__main__":
    unittest.main()
