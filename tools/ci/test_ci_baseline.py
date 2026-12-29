"""Tests of ci_baseline.py (#2609): parsing surefire lines from job logs, percentiles, and the report, on fixture runs.

Run: python3 tools/ci/test_ci_baseline.py
"""
import contextlib
import csv
import importlib.util
import io
import json
import os
import pathlib
import re
import subprocess
import sys
import tempfile
import threading
import time
import unittest
import unittest.mock
import zipfile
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
        # a line as in Build 51629401768: LaTeX's own message came right behind the class
        stuck = LOG.replace("in unbbayes.learning.TanWithoutBSearchTest", "in unbbayes.learning.TanWithoutBSearchTestERROR: Can't use the class")
        self.assertNotEqual(LOG, stuck)
        self.assertEqual(got, cb.parse_surefire(stuck))
        self.assertEqual([
            ("unbbayes.learning", "unbbayes.learning.TanWithoutBSearchTest", 0.96, 1),
            ("unbbayes.learning", "unbbayes.learning.bench.DefaultLearnerShdTest", 2.182, 3),
            ("unbbayes.prs.prm.ru", "unbbayes.prm.PrmCompilerTest", 1234.5, 2),
        ], got)

    def test_a_parallel_build_takes_the_module_from_the_index_not_from_the_line_before(self):
        # `mvn -T 3` (the rest shard, #2617): two modules' lines interleave, so position says nothing
        log = ("[INFO] --- surefire:3.2.5:test (default-test) @ core ---\n"
               "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1 s -- in a.BeforeTest\n"
               "[INFO] Using the MultiThreadedBuilder implementation with a thread count of 3\n"
               "[INFO] --- surefire:3.2.5:test (default-test) @ one ---\n"
               "[INFO] --- surefire:3.2.5:test (default-test) @ two ---\n"
               "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2 s -- in a.OneTest\n"
               "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3 s -- in a.TwoTest\n"
               "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4 s -- in a.UnknownTest\n")
        got = cb.parse_surefire(log, index={"a.OneTest": "one", "a.TwoTest": "two"})
        self.assertEqual([("core", "a.BeforeTest", 1.0, 1), ("one", "a.OneTest", 2.0, 1), ("two", "a.TwoTest", 3.0, 1),
                          ("?", "a.UnknownTest", 4.0, 1)], got)

    def test_two_commands_side_by_side_take_the_module_from_the_source_tree(self):
        # build.yml's rest (#3628): the two commands write into one log, so the last "surefire" line may be the other command's.
        script = 'echo "Tested side by side: $BESIDE"\n'
        mixed = ("[INFO] --- surefire:3.5.4:test (default-test) @ mebn ---\n"
                 "[INFO] --- surefire:3.5.4:test (default-test) @ textmode ---\n"
                 "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 76.0 s -- in a.GoldenTest\n"
                 "[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 3.0 s -- in a.TextTest\n")
        index = {"a.GoldenTest": "mebn", "a.TextTest": "textmode"}
        self.assertEqual([("mebn", "a.GoldenTest", 76.0, 1), ("textmode", "a.TextTest", 3.0, 2)],
                         cb.parse_surefire(script + "Tested side by side: unbbayes.prs.mebn\n" + mixed, index))
        # the script's own text, which every shard's log shows, says nothing
        self.assertEqual(["textmode", "textmode"], [c[0] for c in cb.parse_surefire(script + mixed, index)])

    def test_the_step_that_tests_side_by_side_says_so(self):
        workflow = (pathlib.Path(__file__).resolve().parents[2] / ".github/workflows/build.yml").read_text(encoding="utf-8")
        line = 'echo "Tested side by side: $BESIDE"'
        self.assertEqual(1, workflow.count(line))
        self.assertLess(workflow.index(line), workflow.index('-pl "$BESIDE"'))
        self.assertIsNone(cb.PARALLEL_BUILD.search(line))
        self.assertIsNotNone(cb.PARALLEL_BUILD.search(line.replace("$BESIDE", "unbbayes.prs.mebn")))

    def test_the_module_index_reads_artifact_ids_and_test_classes_from_the_tree(self):
        with tempfile.TemporaryDirectory() as d:
            for folder, artifact, cls in (("m1", "art.one", "a/OneTest.java"), ("m2/cli", "art.cli", "b/c/CliTest.java"),
                                          ("m3", "art.three", "a/OneTest.java")):
                tests = Path(d, folder, "src", "test", "java")
                (tests / cls).parent.mkdir(parents=True)
                (tests / cls).write_text("class X {}", encoding="utf-8")
                Path(d, folder, "pom.xml").write_text(
                    f"<project><parent><artifactId>parent</artifactId></parent><artifactId>{artifact}</artifactId></project>",
                    encoding="utf-8")
            Path(d, "m4").mkdir()
            Path(d, "m4", "pom.xml").write_text("<project><artifactId>no.tests</artifactId></project>", encoding="utf-8")
            index = cb.module_index(d)
        # the parent's artifactId is not the module's; a class name two modules share is not guessed
        self.assertEqual({"b.c.CliTest": "art.cli", "a.OneTest": "?"}, index)

    def test_every_test_class_of_the_rest_shard_has_one_module_in_the_real_tree(self):
        index = cb.module_index()
        self.assertGreater(len(index), 300)
        self.assertEqual("unbbayes.prs.mebn", index["unbbayes.prs.mebn.golden.MebnExampleGoldenTest"])
        # helper classes that two modules both carry may be ambiguous; a class surefire would run must not be
        self.assertEqual([], sorted(c for c, m in index.items() if m == "?" and c.endswith(("Test", "Tests", "TestCase"))))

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
        self.assertIn("Baseline over 3 green Builds of main that ran the Linux tests", text)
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

    def test_csv_quotes_a_shard_name_that_holds_a_comma(self):
        """"newer-java (25, 27)" unquoted made 8 fields under a 7-column header."""
        agg = {"classes": {("newer-java (25, 27)", "unbbayes", "a.BTest"): [1.0, 2.0, 3.0]}}
        with tempfile.TemporaryDirectory() as d:
            p = os.path.join(d, "c.csv")
            cb.write_csv(agg, p)
            with open(p, encoding="utf-8", newline="") as f:
                rows = list(csv.reader(f))
            with open(p, encoding="utf-8") as f:
                self.assertIn('a.BTest,unbbayes,"newer-java (25, 27)",3,2.000,', f.read())
        self.assertEqual([7, 7], [len(r) for r in rows])
        self.assertEqual("newer-java (25, 27)", rows[1][2])

    def test_baseline_has_p50_p90_and_run_counts_per_job_and_class(self):
        b = cb.baseline(self.agg)
        self.assertEqual(3, b["runs"])
        self.assertEqual({"n": 3, "p50": 200.0, "p90": 280.0}, b["classes"]["rest|unbbayes.prs.prm.ru|unbbayes.prm.PrmCompilerTest"])
        self.assertEqual({"n": 3, "p50": 120.0, "p90": 120.0}, b["jobs"]["headless"])
        self.assertNotIn("learning-macos", b["jobs"])        # skipped in every run
        self.assertEqual(["p50", "p90"], sorted(b["wall"]))
        json.dumps(b)                                        # plain data only

    def test_baseline_of_no_runs_is_empty_not_an_error(self):
        b = cb.baseline(cb.summarize([]))
        self.assertEqual((0, None, {}, {}), (b["runs"], b["wall"], b["jobs"], b["classes"]))


def api_run(id_, event="push", branch="main", conclusion="success"):
    return {"id": id_, "event": event, "head_branch": branch, "conclusion": conclusion, "head_sha": "abc",
            "created_at": "2026-12-23T07:00:00Z", "updated_at": "2026-12-23T07:10:00Z"}


def skip_run_jobs():
    """The jobs of a push Build of main with the merge queue on: compat and the Mac jobs ran, every Linux shard skipped."""
    return [job(5, "compat", "2026-12-23T07:00:00Z", "2026-12-23T07:00:05Z", "2026-12-23T07:00:20Z"),
            job(6, "modules shard (markov-sbn) on Mac", "2026-12-23T07:00:00Z", "2026-12-23T07:00:30Z", "2026-12-23T07:05:00Z"),
            job(7, "modules shard (rest)", "2026-12-23T07:00:00Z", None, None, conclusion="skipped")]


class WhichRunsCountTest(unittest.TestCase):
    def test_events_and_branches(self):
        self.assertTrue(cb.counts(api_run(1)))
        self.assertTrue(cb.counts(api_run(1, "schedule")))
        self.assertTrue(cb.counts(api_run(1, "merge_group", "gh-readonly-queue/main/pr-2677-b6c0415")))
        self.assertFalse(cb.counts(api_run(1, "pull_request", "ci/2609-baseline")), "a PR's Build is not main")
        self.assertFalse(cb.counts(api_run(1, "push", "ci/2609-baseline")), "a push to another branch")
        self.assertFalse(cb.counts(api_run(1, "merge_group", "gh-readonly-queue/release/pr-1-a")), "another queue")
        self.assertFalse(cb.counts(api_run(1, conclusion="failure")))

    def test_a_skip_run_did_not_run_the_linux_tests(self):
        self.assertFalse(cb.ran_linux_tests(skip_run_jobs()), "a Mac shard alone is not the Linux tests")
        self.assertTrue(cb.ran_linux_tests(run(1, 10, "2026-12-23T07:05:00Z")["jobs"]))


class FakeGitHub:
    """Stands in for gh_json and gh_text: the listing, the job pages and the logs, and counts the calls."""

    def __init__(self, runs, jobs_of, page_size=100):
        self.runs, self.jobs_of, self.page_size, self.paths = runs, jobs_of, page_size, []
        self.missing = ()
        self.log = run(0, 42, "2026-12-23T07:05:00Z")["logs"]["2"] + "noise that is not kept\n"

    def json(self, path):
        self.paths.append(path)
        if "/actions/workflows/" in path:
            return {"workflow_runs": self.runs if "page=1" in path else []}
        run_id = int(path.split("/runs/")[1].split("/")[0])
        if re.search(r"/actions/runs/\d+$", path):
            return {"created_at": "2026-12-23T07:00:00Z"}
        page = int(path.split("page=")[-1])
        jobs = self.jobs_of[run_id]
        n = self.page_size
        return {"total_count": len(jobs), "jobs": jobs[(page - 1) * n:page * n]}

    def file(self, path, target):
        """All logs of a run as GitHub zips them: a file per job, and a folder with the steps of each."""
        self.paths.append(path)
        jobs = self.jobs_of[int(path.split("/runs/")[1].split("/")[0])]
        with zipfile.ZipFile(target, "w") as z:
            for n, j in enumerate(jobs):
                if j["conclusion"] != "skipped" and j["name"] not in self.missing:
                    z.writestr(f"{n}_{j['name']}.txt", self.log)
                    z.writestr(f"{j['name']}/1_Set up job.txt", "a step")

    def text(self, path):
        self.paths.append(path)
        return run(0, 42, "2026-12-23T07:05:00Z")["logs"]["2"] + "noise that is not kept\n"


class CollectTest(unittest.TestCase):
    def collect(self, fake, cache, runs=20):
        old = cb.gh_json, cb.gh_text, cb.gh_file
        cb.gh_json, cb.gh_text, cb.gh_file = fake.json, fake.text, fake.file
        try:
            with contextlib.redirect_stderr(io.StringIO()):
                return cb.collect(cache, runs) if isinstance(runs, int) else runs()
        finally:
            cb.gh_json, cb.gh_text, cb.gh_file = old

    def test_skip_runs_are_cached_but_not_reported_and_the_queue_counts(self):
        listed = [api_run(30), api_run(29, "merge_group", "gh-readonly-queue/main/pr-1-a"),
                  api_run(28, "pull_request", "feature"), api_run(27, "schedule")]
        jobs_of = {30: skip_run_jobs(), 29: run(29, 1, "2026-12-23T07:05:00Z")["jobs"],
                   27: run(27, 1, "2026-12-23T07:05:00Z")["jobs"]}
        fake = FakeGitHub(listed, jobs_of)
        with tempfile.TemporaryDirectory() as d:
            self.assertEqual(2, self.collect(fake, d))
            self.assertFalse(any("/runs/28/" in p for p in fake.paths), "a PR's run is never fetched")
            self.assertTrue(os.path.exists(os.path.join(d, "30", "jobs.json")), "the skip run's jobs are cached")
            self.assertFalse(any(f.endswith(".log") for f in os.listdir(os.path.join(d, "30"))), "and no log of it")
            with open(os.path.join(d, "29", "2.log"), encoding="utf-8") as f:
                self.assertNotIn("noise", f.read(), "only surefire lines are kept")
            loaded = cb.load(d, 20)
            self.assertEqual([27, 29], [r["id"] for r in loaded])
            self.assertEqual({"merge_group": 1, "schedule": 1}, cb.summarize(loaded)["events"])
            calls = len(fake.paths)
            self.assertEqual(2, self.collect(fake, d))
            self.assertEqual(calls + 1, len(fake.paths), "a second collect only lists: every run and log is cached")

    def test_a_run_that_is_listed_twice_counts_once(self):
        jobs = run(1, 1, "2026-12-23T07:05:00Z")["jobs"]
        fake = FakeGitHub([api_run(30), api_run(30), api_run(29)], {30: jobs, 29: jobs})
        with tempfile.TemporaryDirectory() as d:
            self.assertEqual(2, self.collect(fake, d, runs=2))
            self.assertEqual(["29", "30"], sorted(os.listdir(d)))

    def test_all_logs_of_a_run_come_in_one_call(self):
        fake = FakeGitHub([api_run(29)], {29: run(29, 1, "2026-12-23T07:05:00Z")["jobs"]})
        with tempfile.TemporaryDirectory() as d:
            self.assertEqual(1, self.collect(fake, d))
            self.assertEqual(1, len([p for p in fake.paths if p.endswith("/logs")]), fake.paths)
            self.assertEqual({"jobs.json", "1.log", "2.log"}, set(os.listdir(os.path.join(d, "29"))), "the zip is not kept")

    def test_a_job_that_the_zip_does_not_hold_is_fetched_alone(self):
        fake = FakeGitHub([api_run(29)], {29: run(29, 1, "2026-12-23T07:05:00Z")["jobs"]})
        fake.missing = ("headless",)
        with tempfile.TemporaryDirectory() as d:
            self.collect(fake, d)
            self.assertTrue(any(p.endswith("/jobs/1/logs") for p in fake.paths))
            self.assertTrue(os.path.exists(os.path.join(d, "29", "1.log")))

    def test_a_parallel_build_is_still_seen_as_one_in_the_kept_lines(self):
        text = cb.kept(["[INFO] Using the MultiThreadedBuilder implementation with a thread count of 3\n", "noise\n",
                        "[INFO] --- surefire:3.2.5:test (default-test) @ wrong.module ---\r\n",
                        "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 1 s -- in a.B\n"])
        self.assertEqual([("right.module", "a.B", 1.0, 1)], cb.parse_surefire(text, {"a.B": "right.module"}))

    def test_fetch_takes_any_run_and_says_when_no_test_ran(self):
        fake = FakeGitHub([], {7: run(7, 1, "2026-12-23T07:05:00Z")["jobs"], 8: skip_run_jobs()})
        with tempfile.TemporaryDirectory() as d:
            self.assertTrue(self.collect(fake, d, lambda: cb.fetch(7, os.path.join(d, "a"))))
            self.assertIn("2.log", os.listdir(os.path.join(d, "a")))
            calls = len(fake.paths)
            tests = [j for j in skip_run_jobs() if cb.job_times(j) and cb.TEST_JOBS.match(j["name"])]
            self.assertEqual(bool(tests), self.collect(fake, d, lambda: cb.fetch(8, os.path.join(d, "b"))))
            self.assertEqual(calls + 2 + bool(tests), len(fake.paths))
            with open(os.path.join(d, "a", "jobs.json"), encoding="utf-8") as f:
                self.assertEqual({"id": 7, "created_at": "2026-12-23T07:00:00Z"}, json.load(f)["run"])

    def test_stops_at_the_wanted_number_of_runs(self):
        listed = [api_run(i) for i in range(50, 40, -1)]
        fake = FakeGitHub(listed, {i: run(i, 1, "2026-12-23T07:05:00Z")["jobs"] for i in range(41, 51)})
        with tempfile.TemporaryDirectory() as d:
            self.assertEqual(3, self.collect(fake, d, runs=3))
            self.assertEqual(["48", "49", "50"], sorted(os.listdir(d)))

    def test_the_jobs_of_a_run_are_read_page_by_page(self):
        jobs = [job(i, f"modules shard (s{i})", "2026-12-23T07:00:00Z", "2026-12-23T07:00:01Z", "2026-12-23T07:00:02Z")
                for i in range(1, 6)]
        fake = FakeGitHub([], {9: jobs}, page_size=2)
        old = cb.gh_json
        cb.gh_json = fake.json
        try:
            got, pages = cb.all_jobs(9)
        finally:
            cb.gh_json = old
        self.assertEqual(([1, 2, 3, 4, 5], 3), ([j["id"] for j in got], pages))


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
            self.assertIn("Baseline over 2 green Builds of main that ran the Linux tests", out.getvalue())
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                self.assertEqual(0, cb.main(["report", "--cache", d, "--runs", "1"]))
            self.assertIn("Baseline over 1 green Builds of main that ran the Linux tests", out.getvalue())
            self.assertEqual([11], [r["id"] for r in cb.load(d, 1)], "the newest run is kept")

    def test_report_without_a_cache_fails(self):
        with tempfile.TemporaryDirectory() as d:
            err = io.StringIO()
            with contextlib.redirect_stderr(err):
                self.assertEqual(1, cb.main(["report", "--cache", os.path.join(d, "none")]))
            self.assertIn("run collect first", err.getvalue())


class Newest(unittest.TestCase):
    """Which Builds of main the guard's second look reads."""

    def pick(self, listing, shards, n=2, look_back=60):
        """`listing`: (id, ended at, the shards that ran[, branch]); the pull request's Build started at 12:00."""
        def job(name, ran=True):
            return {"id": 1, "name": name, "created_at": "2026-12-24T12:00:00Z", "started_at": "2026-12-24T12:00:05Z",
                    "completed_at": "2026-12-24T12:01:00Z", "conclusion": "success" if ran else "skipped", "status": "completed"}
        rows = [{"id": r[0], "event": "merge_group", "conclusion": "success", "updated_at": f"2026-12-24T{r[1]}:00Z",
                 "head_branch": r[3] if len(r) > 3 else "gh-readonly-queue/main/pr-1"} for r in listing]
        asked = []

        def gh(path):
            if "/jobs?" not in path:
                self.assertIn("event=merge_group&status=success", path)
                self.assertIn("created=%3C%3D2026-12-24T12:00:00Z", path)
                return {"workflow_runs": rows}
            rid = int(path.split("/runs/")[1].split("/")[0])
            asked.append(rid)
            jobs = [job("route")] + [job(f"modules shard ({s})") for s in next(r[2] for r in listing if r[0] == rid)]
            return {"jobs": jobs, "total_count": len(jobs)}
        real = cb.gh_json, cb.save_logs
        cb.gh_json, cb.save_logs = gh, lambda *a: 1
        try:
            with tempfile.TemporaryDirectory() as d:
                with open(os.path.join(d, "jobs.json"), "w", encoding="utf-8") as f:
                    # run again at 12:40: the jobs are new, the run and the main it tests are those of 12:00
                    again = dict(job("build"), created_at="2026-12-24T12:40:00Z")
                    json.dump({"run": {"id": 7, "created_at": "2026-12-24T12:00:00Z"}, "jobs": [again]}, f)
                got = [int(os.path.basename(x)) for x in cb.newest(d, shards, os.path.join(d, "main"), n, look_back)]
                self.assertEqual(sorted(got), sorted(int(x) for x in os.listdir(os.path.join(d, "main"))) if got else [])
                return got, asked
        finally:
            cb.gh_json, cb.save_logs = real

    def test_the_newest_that_ended_before_the_build_started_oldest_first(self):
        got, asked = self.pick([(1, "11:10", ["rest"]), (4, "12:30", ["rest"]), (2, "11:20", ["rest"]), (3, "11:30", ["rest"])], ["rest"])
        self.assertEqual([2, 3], got)
        self.assertNotIn(4, asked)

    def test_it_asks_for_one_block_of_builds_when_that_is_enough(self):
        runs = [(i, f"11:{i + 10}", ["rest"]) for i in range(1, 40)]
        got, asked = self.pick(runs, ["rest"])
        self.assertEqual([38, 39], got)
        self.assertEqual(sorted(range(40 - cb.AT_A_TIME, 40)), sorted(asked), "the newest block, and no Build further back")

    def test_it_goes_further_back_for_a_shard_that_the_newest_did_not_run(self):
        runs = [(1, "11:10", ["protege"]), (2, "11:20", ["rest"]), (3, "11:30", ["protege"]), (4, "11:40", ["rest"]), (5, "11:50", ["rest"])]
        self.assertEqual([1, 3, 4, 5], self.pick(runs, ["protege"])[0])
        self.assertEqual([4, 5], self.pick(runs, ["protege"], look_back=2)[0])

    def test_builds_without_tests_and_other_branches_don_t_count(self):
        runs = [(1, "11:10", ["rest"]), (2, "11:20", []), (3, "11:30", ["rest"], "gh-readonly-queue/release/pr-1")]
        self.assertEqual([1], self.pick(runs, ["rest"])[0])
        self.assertEqual([], self.pick([], ["rest"])[0])

    def logs(self, save, builds=4):
        """newest() with `save` in the place of save_logs, for that many Builds."""
        rows = [{"id": i, "event": "merge_group", "conclusion": "success", "updated_at": f"2026-12-24T11:{i + 10}:00Z",
                 "head_branch": "gh-readonly-queue/main/pr-1"} for i in range(builds)]
        jobs = [{"id": 1, "name": "build", "created_at": "2026-12-24T11:00:00Z", "started_at": "2026-12-24T11:00:05Z",
                 "completed_at": "2026-12-24T11:01:00Z", "conclusion": "success", "status": "completed"}]
        real = cb.gh_json, cb.save_logs
        cb.gh_json = lambda path: {"jobs": jobs, "total_count": 1} if "/jobs?" in path else {"workflow_runs": rows}
        cb.save_logs = save
        try:
            with tempfile.TemporaryDirectory() as d:
                with open(os.path.join(d, "jobs.json"), "w", encoding="utf-8") as f:
                    json.dump({"run": {"created_at": "2026-12-24T12:00:00Z"}, "jobs": []}, f)
                return cb.newest(d, ["build"], os.path.join(d, "main"), builds)
        finally:
            cb.gh_json, cb.save_logs = real

    def test_the_logs_come_side_by_side(self):
        # each waits until all four are being fetched: one after the other, the barrier breaks
        together = threading.Barrier(4, timeout=10)
        self.assertEqual(4, len(self.logs(lambda *a: together.wait())))

    def test_a_log_that_can_t_be_read_is_an_error_and_not_a_missing_build(self):
        def save(run_id, *_):
            if run_id == 2:
                raise subprocess.CalledProcessError(1, "gh")
        with self.assertRaises(subprocess.CalledProcessError):
            self.logs(save)


class TheTimeLimitEndsTheProgram(unittest.TestCase):
    """The guard's time limit is an exception in the main thread. Threads that still wait for GitHub must not keep the program alive, so this
    measures a real program until it has ended, with a `gh` that answers the lists and then hangs on every log."""

    GH = """#!/usr/bin/env python3
import json, sys, time
path = sys.argv[2]
if "/jobs?" in path:
    print(json.dumps({"total_count": 1, "jobs": [{"id": 1, "name": "build", "conclusion": "success", "steps": [],
                      "started_at": "2026-12-01T10:00:00Z", "completed_at": "2026-12-01T10:05:00Z"}]}))
elif "/runs?" in path or path.endswith("/runs"):
    print(json.dumps({"workflow_runs": [{"id": i, "event": "merge_group", "conclusion": "success", "updated_at": "2026-12-01T10:%02d:00Z" % i,
                      "created_at": "2026-12-01T09:00:00Z", "head_branch": "gh-readonly-queue/main/pr-1-a"} for i in range(1, 13)]}))
else:
    open(sys.argv[0] + ".asked", "a").write("x")
    time.sleep(60)
"""
    PROGRAM = """
import signal, sys
sys.path.insert(0, sys.argv[1])
import ci_baseline as cb
class Late(Exception): pass
def late(*_): raise Late()
signal.signal(signal.SIGALRM, late)
signal.setitimer(signal.ITIMER_REAL, 4)
try:
    cb.newest(sys.argv[2], ["build"], sys.argv[3])
except Late:
    print("late", len(cb.CALLS.running), cb.CALLS.stopped)
"""

    def test_it_ends_with_calls_that_hang(self):
        with tempfile.TemporaryDirectory() as d:
            gh, run, cache = os.path.join(d, "gh"), os.path.join(d, "run"), os.path.join(d, "cache")
            with open(gh, "w", encoding="utf-8") as f:
                f.write(self.GH)
            os.chmod(gh, 0o755)
            os.makedirs(run)
            with open(os.path.join(run, "jobs.json"), "w", encoding="utf-8") as f:
                json.dump({"run": {"id": 99, "created_at": "2026-12-02T10:00:00Z"}, "jobs": []}, f)
            start = time.monotonic()
            r = subprocess.run([sys.executable, "-c", self.PROGRAM, os.path.dirname(os.path.abspath(cb.__file__)), run, cache], capture_output=True,
                               text=True, timeout=50, env={**os.environ, "PATH": d + os.pathsep + os.environ["PATH"]})
            took = time.monotonic() - start
            self.assertEqual("late 0 False\n", r.stdout, r.stderr)
            self.assertTrue(os.path.exists(gh + ".asked"), "the logs were on their way")
            self.assertLess(took, 20, "the calls hang for 60 s")


class GhFile(unittest.TestCase):
    """A download that GitHub cuts off is tried once more."""

    def save(self, fails):
        calls = []

        def run(args, stdout):
            calls.append(args)
            stdout.write(b"half" if len(calls) <= fails else b"all of it")
            if len(calls) <= fails:
                raise subprocess.CalledProcessError(1, args)
        with tempfile.TemporaryDirectory() as d, unittest.mock.patch.object(cb.CALLS, "run", run):
            target = os.path.join(d, "logs.zip")
            try:
                cb.gh_file("x", target)
            finally:
                self.calls = len(calls)
            with open(target, "rb") as f:
                return f.read()

    def test_the_second_try_replaces_the_half_file(self):
        self.assertEqual(b"all of it", self.save(1))
        self.assertEqual(2, self.calls)

    def test_after_two_it_is_an_error(self):
        with self.assertRaises(subprocess.CalledProcessError):
            self.save(2)
        self.assertEqual(2, self.calls)


if __name__ == "__main__":
    unittest.main()
