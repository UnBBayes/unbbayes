"""Pins what the merge queue needs from the workflows (#1508).

The ruleset of main requires five checks: build, headless (build.yml), checks (checks.yml), image-gate (web.yml) and
labels (pr-labels.yml on a pull request, queue-labels.yml on a queue entry). In a merge queue GitHub runs them on a
`merge_group` event; a workflow that does not start on it never reports, and the queue waits until it times out.

What these tests cannot show is that GitHub starts a workflow on a queue run: pr-labels.yml had the trigger, passed
them, and was refused on the first real queue run (2026-12-23). Only a queue run shows that.
"""
import re
import unittest
from pathlib import Path

WORKFLOWS = Path(__file__).resolve().parents[2] / ".github" / "workflows"
REQUIRED = {"build.yml": ("build", "headless"), "checks.yml": ("checks",), "web.yml": ("image-gate",),
            "queue-labels.yml": ("labels",)}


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
            if name == "queue-labels.yml":                   # no group at all: nothing may cancel a required check
                self.assertIsNone(found)
                continue
            self.assertRegex(found.group(1), r"\|\| github\.ref \}\}$", name)

    def test_a_queue_entry_is_selected_from_its_own_change(self):
        build = text("build.yml")
        select = build[build.index("\n  select:\n"):build.index("\n  build:\n")]
        self.assertIn("\n    if: github.event_name == 'pull_request' || github.event_name == 'merge_group'\n", select)
        # the base is the entry directly ahead, and must be the commit GitHub names (#3341)
        self.assertIn('\n            base=(--base HEAD^1 --expect-base "$QUEUE_BASE_SHA" --head HEAD)\n', select)
        self.assertIn("QUEUE_BASE_SHA: ${{ github.event.merge_group.base_sha }}", select)
        self.assertIn("\n          fetch-depth: 2\n", select)
        # no macOS in the queue: the Mac jobs stay on pushes to main and the nightly run
        self.assertIn("(github.event_name == 'pull_request' || github.event_name == 'merge_group') && "
                      "fromJSON('[\"ubuntu-latest\",\"windows-latest\"]')", build)
        self.assertIn("github.event_name != 'pull_request' && github.event_name != 'merge_group' &&", build)

    def test_the_queues_labels_check_is_its_own_workflow_with_that_one_trigger(self):
        # pr-labels.yml (pull_request_target) is refused on a queue run, so it must not carry the trigger again,
        # and the queue's workflow must never run on a pull request, where it would pass in place of the real check
        self.assertEqual({"pull_request_target"}, triggers("pr-labels.yml"))
        self.assertEqual({"merge_group"}, triggers("queue-labels.yml"))
        queue = text("queue-labels.yml")
        self.assertIn("\npermissions: {}\n", queue)
        self.assertNotIn("checkout", "\n".join(l for l in queue.splitlines() if not l.lstrip().startswith("#")))
        self.assertNotIn("merge_group", "\n".join(l for l in text("pr-labels.yml").splitlines() if not l.lstrip().startswith("#")))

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


class MainPushTest(unittest.TestCase):
    """Step 3 (#1508): with the queue on, a push to main skips Build unless a pom.xml changed (new Maven caches to save)."""

    def test_skip_needs_the_switch_a_known_base_and_no_pom_change(self):
        import main_push
        self.assertEqual("skip", main_push.decide("on", "abc123def", ["core/src/A.java", "docs/x.md"])[0])
        self.assertEqual("skip", main_push.decide("on", "abc123def", [])[0])
        for queue in ("", "off", "ON", "true", None):                     # only the exact word switches it on
            self.assertEqual("run", main_push.decide(queue, "abc123def", ["docs/x.md"])[0], queue)
        self.assertEqual("run", main_push.decide("on", "", ["docs/x.md"])[0])   # no base: what changed is unknown
        for pom in ("pom.xml", "modules/pom.xml", "modules/unbbayes.prs.mebn/pom.xml"):
            verdict, why = main_push.decide("on", "abc123def", ["docs/x.md", pom])
            self.assertEqual("run", verdict, pom)
            self.assertIn(pom, why)
        self.assertEqual("skip", main_push.decide("on", "abc123def", ["docs/pom.xml.md", "x/notpom.xml"])[0])

    def test_only_a_skip_is_written_to_the_output_file(self):
        import io, main_push, os, sys, tempfile
        from contextlib import redirect_stdout
        for queue, expected in (("on", "build=skip\n"), ("", "")):
            with tempfile.TemporaryDirectory() as d:
                out = os.path.join(d, "out")
                open(out, "w").close()
                stdin, sys.stdin = sys.stdin, io.StringIO("docs/x.md\n")
                try:
                    with redirect_stdout(io.StringIO()):
                        self.assertEqual(0, main_push.main(["--queue", queue, "--base", "abc", "--github-output", out]))
                finally:
                    sys.stdin = stdin
                self.assertEqual(expected, open(out).read(), queue)

    LINUX = ("build", "headless", "newer-java", "modules-shard", "modules", "plugins")
    MAC = ("route", "modules-shard-mac", "learning-macos")

    @staticmethod
    def heads():
        build = text("build.yml")
        jobs = re.split(r"\n  (?=[a-z][a-z0-9-]*:\n)", build[build.index("\njobs:"):])[1:]
        return {job.split(":", 1)[0]: job.split("\n    steps:", 1)[0] for job in jobs}

    def test_the_jobs_the_queue_already_ran_wait_for_the_answer(self):
        """A job that does not read compat's `build` output would still run on a push the queue already built."""
        heads = self.heads()
        self.assertEqual(set(self.LINUX) | set(self.MAC) | {"launchers", "select", "compat",
                          "nightly-report", "coverage-map", "modules-released-core", "save-core"}, set(heads))
        self.assertNotIn("compat", heads["save-core"])   # also on such a push: it saves the new core for the shards (#3627)
        for name in ("nightly-report", "coverage-map", "modules-released-core"):    # on the schedule, never in the queue
            self.assertIn("github.event_name == 'schedule'", heads[name], name)
        for name in self.LINUX:
            head = heads[name]
            self.assertIn("needs.compat.outputs.build != 'skip'", head, name)
            self.assertRegex(head, r"needs: (compat|\[[^\]]*\bcompat\b[^\]]*\])", name)
            self.assertRegex(head, r"!cancelled\(\)|always\(\)", name)      # compat is skipped on every other event

    def test_macos_runs_on_every_push_to_main_queue_or_not(self):
        """The Mac jobs run neither in the queue nor on pull requests: the push to main is their only per-merge run (#2678)."""
        heads = self.heads()
        for name in self.MAC:                                               # route feeds the Mac shards
            self.assertNotIn("needs.compat.outputs.build", heads[name], name)
        launchers = heads["launchers"]
        self.assertNotIn("needs.compat.outputs.build != 'skip'", launchers)
        self.assertIn("needs.compat.outputs.build == 'skip' && fromJSON('[ \"macos-15-intel\" ]')", launchers)   # macOS alone on a skip

    def test_the_base_is_the_newest_push_build_that_passed(self):
        """A pom.xml push whose Build failed must not become the base: the complete cache would wait for the nightly."""
        build = text("build.yml")
        step = build[build.index("- name: Does this push to main need a Build at all"):build.index("\n  headless:\n")]
        self.assertIn('select(.conclusion == "success")', step)
        self.assertNotIn('"failure"', step)

    def test_the_switch_is_the_repository_variable_and_the_nightly_is_untouched(self):
        build = text("build.yml")
        self.assertIn("MERGE_QUEUE: ${{ vars.MERGE_QUEUE }}", build)
        self.assertIn("build: ${{ steps.queue.outputs.build }}", build)
        compat = build[build.index("\n  compat:\n"):build.index("\n  headless:\n")]
        # never on `schedule`: compat runs only on a push (main; release branches and tags since #2612)
        self.assertIn("if: >-\n      github.event_name == 'push' &&\n", compat)
        step = compat[compat.index("- name: Does this push to main need a Build at all"):]
        # and the merge-queue skip only on main: a release push never takes `build: skip`
        self.assertIn("if: github.ref == 'refs/heads/main'", step[:step.index("run: |")])
        self.assertIn("continue-on-error: true", step)                       # a failing step leaves the output empty: run
