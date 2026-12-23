"""Tests of ci_baseline.py (#2609): parsing surefire lines from job logs, percentiles, and the report, on fixture runs.

Run: python3 tools/ci/test_ci_baseline.py
"""
import contextlib
import importlib.util
import io
import json
import os
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('ci_baseline', HERE / 'ci_baseline.py')
cb = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cb)

LOG = """2026-12-23T07:49:45.2798491Z [INFO] --- surefire:3.2.5:test (default-test) @ unbbayes ---
2026-12-23T07:49:45.3000000Z [INFO] Tests are skipped.
2026-12-23T07:50:01.0000000Z [INFO] --- surefire:3.2.5:test (default-test) @ unbbayes.learning ---
2026-12-23T07:50:22.0733259Z [INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.960 s -- in unbbayes.learning.TanWithoutBSearchTest
2026-12-23T07:50:24.2685498Z [INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.182 s -- in unbbayes.learning.bench.DefaultLearnerShdTest
2026-12-23T07:51:00.0000000Z [INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
2026-12-23T07:51:10.0000000Z [INFO] --- surefire:3.2.5:test (default-test) @ unbbayes.prs.prm.ru ---
2026-12-23T07:52:10.0000000Z [ERROR] Tests run: 2, Failures: 1, Errors: 0, Skipped: 0, Time elapsed: 1,234.5 s <<< FAILURE! -- in unbbayes.prm.PrmCompilerTest
"""


def job(id_, name, created, started, completed, conclusion="success"):
    return {"id": id_, "name": name, "created_at": created, "started_at": started, "completed_at": completed,
            "conclusion": conclusion}


def run(id_, rest_secs, last_end):
    """A run with a rest shard whose one class took rest_secs, a headless job, and a skipped job."""
    log = ("[INFO] --- surefire:3.2.5:test (default-test) @ unbbayes.prs.prm.ru ---\n"
           f"[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: {rest_secs} s -- in unbbayes.prm.PrmCompilerTest\n")
    return {"id": id_, "logs": {"2": log}, "jobs": [
        job(1, "headless", "2026-12-23T07:00:00Z", "2026-12-23T07:00:10Z", "2026-12-23T07:02:10Z"),
        job(2, "modules shard (rest)", "2026-12-23T07:00:00Z", "2026-12-23T07:01:00Z", last_end),
        job(3, "learning-macos", "2026-12-23T07:00:00Z", None, None, conclusion="skipped"),
    ]}


class ParseTest(unittest.TestCase):
    def test_classes_with_their_module(self):
        got = cb.parse_surefire(LOG)
        self.assertEqual([
            ("unbbayes.learning", "unbbayes.learning.TanWithoutBSearchTest", 0.96, 1),
            ("unbbayes.learning", "unbbayes.learning.bench.DefaultLearnerShdTest", 2.182, 3),
            ("unbbayes.prs.prm.ru", "unbbayes.prm.PrmCompilerTest", 1234.5, 2),
        ], got)

    def test_module_totals_and_skipped_lines_are_not_classes(self):
        # "Tests run: 4 ..." without "-- in" is a module total, and "Tests are skipped." names no class
        self.assertEqual(3, len(cb.parse_surefire(LOG)))

    def test_surefire_2_ends_with_a_single_dash(self):
        # surefire 2.22 (the SBN modules) writes "- in", surefire 3 writes "-- in"
        self.assertEqual([("unbbayes.prs.sbn.cli", "unbbayes.prs.sbn.MainTest", 197.906, 11)], cb.parse_surefire(
            "[INFO] --- surefire:2.22.0:test (default-test) @ unbbayes.prs.sbn.cli ---\n"
            "[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 197.906 s - in unbbayes.prs.sbn.MainTest\n"))

    def test_a_class_before_any_module_line(self):
        self.assertEqual("?", cb.parse_surefire(
            "Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1.0 s -- in a.B")[0][0])


class PercentileTest(unittest.TestCase):
    def test_interpolates(self):
        self.assertEqual(None, cb.percentile([], 50))
        self.assertEqual(7, cb.percentile([7], 90))
        self.assertEqual(2.5, cb.percentile([1, 2, 3, 4], 50))
        self.assertAlmostEqual(9.1, cb.percentile(list(range(1, 11)), 90))

    def test_shard_names(self):
        self.assertEqual("rest", cb.shard_of("modules shard (rest)"))
        self.assertEqual("rest (Mac)", cb.shard_of("modules shard (rest) on Mac"))
        self.assertEqual("headless", cb.shard_of("headless"))


class SummaryTest(unittest.TestCase):
    def setUp(self):
        self.runs = [run(10, 100, "2026-12-23T07:05:00Z"), run(11, 300, "2026-12-23T07:09:00Z"),
                     run(12, 200, "2026-12-23T07:01:30Z")]
        self.agg = cb.summarize(self.runs)

    def test_jobs_queue_wall_and_last(self):
        self.assertEqual([10, 10, 10], self.agg["jobs"]["headless"]["queue"])
        self.assertEqual([240, 480, 30], self.agg["jobs"]["modules shard (rest)"]["wall"])
        self.assertNotIn("learning-macos", self.agg["jobs"], "a skipped job is not a run")
        # the rest shard ended last in runs 10 and 11, headless in run 12
        self.assertEqual({"modules shard (rest)": 2, "headless": 1}, dict(self.agg["last"]))

    def test_classes_modules_and_shards(self):
        key = ("rest", "unbbayes.prs.prm.ru", "unbbayes.prm.PrmCompilerTest")
        self.assertEqual([100, 300, 200], self.agg["classes"][key])
        self.assertEqual([100, 300, 200], self.agg["modules"][("rest", "unbbayes.prs.prm.ru")])
        self.assertEqual([100, 300, 200], self.agg["shards"]["rest"])

    def test_report_tables(self):
        text = cb.report(self.agg, top=5)
        self.assertIn("Baseline over 3 green push Builds", text)
        self.assertIn("| modules shard (rest) | 3 | 240 | 432 | 60 | 60 | 4.0 | 2 |", text)
        self.assertIn("| PrmCompilerTest | unbbayes.prs.prm.ru | rest | 3 | 200 | 280 | 300 | 80 |", text)
        self.assertIn("### What makes up shard rest (p50 sum of classes 200 s)", text)
        self.assertIn("| PrmCompilerTest | unbbayes.prs.prm.ru | 3 | 200 | 100% | 80 |", text)
        self.assertIn("| runner-minutes (sum of job wall times) |", text)

    def test_runs_wall_and_runner_seconds(self):
        # run 10: jobs queued at 07:00:00, the rest shard ends 07:05:00; headless 120 s + rest 240 s of runner time
        self.assertEqual((300, 360, 2), self.agg["runs"][0])

    def test_an_aggregator_is_never_last_to_finish(self):
        r = run(13, 50, "2026-12-23T07:05:00Z")
        r["jobs"].append(job(4, "modules", "2026-12-23T07:05:00Z", "2026-12-23T07:05:05Z", "2026-12-23T07:05:20Z"))
        self.assertEqual({"modules shard (rest)": 1}, dict(cb.summarize([r])["last"]))

    def test_a_class_from_an_older_layout_is_left_out_of_the_shard(self):
        runs = [run(10, 100, "2026-12-23T07:05:00Z"), run(11, 100, "2026-12-23T07:05:00Z"), run(12, 100, "2026-12-23T07:05:00Z")]
        runs[0]["logs"]["2"] += "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 900 s -- in old.MovedTest\n"
        text = cb.report(cb.summarize(runs))
        self.assertIn("1 class(es) that ran in this shard in under half of its 3 runs", text)
        self.assertIn("p50 sum of classes 100 s", text)

    def test_csv(self):
        with tempfile.TemporaryDirectory() as d:
            p = os.path.join(d, "c.csv")
            cb.write_csv(self.agg, p)
            with open(p, encoding="utf-8") as f:
                lines = f.read().splitlines()
        self.assertEqual("class,module,shard,runs,p50,p90,max", lines[0])
        self.assertEqual("unbbayes.prm.PrmCompilerTest,unbbayes.prs.prm.ru,rest,3,200.000,280.000,300.000", lines[1])


class CacheTest(unittest.TestCase):
    def test_report_reads_the_cache_and_needs_no_network(self):
        with tempfile.TemporaryDirectory() as d:
            for r in [run(10, 100, "2026-12-23T07:05:00Z"), run(11, 300, "2026-12-23T07:09:00Z")]:
                folder = os.path.join(d, str(r["id"]))
                os.makedirs(folder)
                with open(os.path.join(folder, "jobs.json"), "w", encoding="utf-8") as f:
                    json.dump({"run": {"id": r["id"]}, "jobs": r["jobs"]}, f)
                with open(os.path.join(folder, "2.log"), "w", encoding="utf-8") as f:
                    f.write(r["logs"]["2"])
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                self.assertEqual(0, cb.main(["report", "--cache", d]))
            self.assertIn("Baseline over 2 green push Builds", out.getvalue())
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                self.assertEqual(0, cb.main(["report", "--cache", d, "--runs", "1"]))
            self.assertIn("Baseline over 1 green push Builds", out.getvalue())
            self.assertEqual([11], [r["id"] for r in cb.load(d, 1)], "the newest run is kept")

    def test_report_without_a_cache_fails(self):
        with tempfile.TemporaryDirectory() as d:
            err = io.StringIO()
            with contextlib.redirect_stderr(err):
                self.assertEqual(1, cb.main(["report", "--cache", os.path.join(d, "none")]))
            self.assertIn("run collect first", err.getvalue())


if __name__ == "__main__":
    unittest.main()
