"""Tests of time_guard.py (#2686): the comparison with main's baseline, the verdict, and the table, on small fixtures.

Run: python3 tools/ci/test_time_guard.py
"""
import contextlib
import importlib.util
import io
import json
import os
import tempfile
import time
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('time_guard', HERE / 'time_guard.py')
tg = importlib.util.module_from_spec(spec)
spec.loader.exec_module(tg)

with open(HERE / 'time-guard.json', encoding='utf-8') as f:
    T = json.load(f)

K = "rest|unbbayes.prs.prm.ru|a.SlowTest"


# Classes that take the same time everywhere, so that the guard knows the speed of the runner in these fixtures.
SHARDS = ("rest", "protege", "headless", "compat", "build", "newer-java (25, 27)", "newer-java (25)")


def steady(classes, entry):
    out = dict(classes)
    for s in SHARDS:
        if sum(k.startswith(s + "|") for k in classes) < 5:
            out.update({f"{s}|m|steady.S{i}": entry for i in range(5)})
    return out


def base(classes=None, jobs=None, wall=(280, 295)):
    return {"runs": 20, "wall": {"p50": wall[0], "p90": wall[1]},
            "classes": steady(classes if classes is not None else {K: {"n": 20, "p50": 40.0, "p90": 48.0}},
                              {"n": 20, "p50": 2.0, "p90": 2.2}),
            "jobs": jobs if jobs is not None else {"modules shard (rest)": {"n": 20, "p50": 200.0, "p90": 230.0},
                                                   "headless": {"n": 20, "p50": 100.0, "p90": 110.0}}}


def cur(classes=None, jobs=None, wall=250):
    return {"wall": wall, "classes": steady(classes or {}, 2.0), "jobs": jobs or {}}


def kinds(flags):
    return [(f["kind"], f["name"], f["fails"]) for f in flags]


class Thresholds(unittest.TestCase):
    """The Uber TL decides these values (#2686, changed in #3666); a change to it is a change to the rule."""

    def test_the_ruled_values(self):
        self.assertEqual({"over_p90_ratio": 1.25, "over_p90_seconds": 5}, T["class"])
        self.assertEqual(10, T["min_runs"])
        self.assertEqual(10, T["new_class_seconds"])
        self.assertEqual({"over_p50_ratio": 1.2, "over_p50_seconds": 30}, T["job"])
        self.assertEqual({"over_p90_times": 3, "over_seconds": 120}, T["job_unknown_speed"])
        self.assertEqual({"builds": 10, "at_least": 5, "look_back": 60, "over_ratio": 1.25, "over_seconds": 5, "time_limit_seconds": 120},
                         T["main_newest"])
        self.assertEqual((300, 300, False), (T["job_limit_seconds"], T["run_wall_seconds"], T["run_wall_fails"]))
        self.assertEqual(["modules shard (rest)", "newer-java", "plugins"], T["known_debt_jobs"])
        self.assertEqual((["markov-sbn"], "ci-time:accepted"), (T["never_fails"], T["accepted_label"]))


class ClassFlags(unittest.TestCase):
    def test_noise_inside_the_margin_passes(self):
        # 47 s: under p90 (48 s). 59 and 60 s: over p90, but not by more than 25%.
        for now in (47.0, 59.0, 60.0):
            self.assertEqual([], tg.compare(base(), cur({K: now}), T), now)

    def test_a_real_regression_flags(self):
        flags = tg.compare(base(), cur({K: 61.0}), T)
        self.assertEqual([("class", K, True)], kinds(flags))
        self.assertEqual((61.0, 40.0, 48.0), (flags[0]["now"], flags[0]["p50"], flags[0]["p90"]))
        self.assertIn("25%", flags[0]["why"])

    def test_a_tiny_class_needs_five_seconds_too(self):
        b = base({K: {"n": 20, "p50": 1.0, "p90": 1.2}})
        self.assertEqual([], tg.compare(b, cur({K: 5.9}), T))       # 4.9x p90, but under p90 + 5 s
        self.assertEqual(1, len(tg.compare(b, cur({K: 6.5}), T)))

    def test_all_three_conditions_are_needed(self):
        # far over p50, but main's own p90 is higher: main varies that much already
        b = base({K: {"n": 20, "p50": 40.0, "p90": 70.0}})
        self.assertEqual([], tg.compare(b, cur({K: 61.0}), T))

    def test_a_new_class_over_ten_seconds_flags(self):
        flags = tg.compare(base(), cur({"rest|m|a.NewTest": 10.5, "rest|m|a.QuickTest": 9.9}), T)
        self.assertEqual([("new-class", "rest|m|a.NewTest", True)], kinds(flags))

    def test_a_class_that_moved_to_another_shard_is_not_new(self):
        self.assertEqual([], tg.compare(base(), cur({K.replace("rest|", "optimizer|"): 41.0}), T))

    def test_a_class_must_be_slow_in_every_job_that_runs_it(self):
        two = {s + "|unbbayes|a.CoreTest": {"n": 20, "p50": 6.0, "p90": 8.0} for s in ("build", "headless")}
        one_slow = {"build|unbbayes|a.CoreTest": 30.0, "headless|unbbayes|a.CoreTest": 7.0}
        self.assertEqual([], tg.compare(base(two), cur(one_slow), T))
        flags = tg.compare(base(two), cur({"build|unbbayes|a.CoreTest": 30.0, "headless|unbbayes|a.CoreTest": 25.0}), T)
        self.assertEqual([("class", "build|unbbayes|a.CoreTest", True)], kinds(flags), "one flag, where it is slowest")
        self.assertIn("all 2 jobs", flags[0]["why"])

    def test_a_slow_runner_is_taken_out_of_the_times(self):
        names = [f"rest|m|a.T{i}" for i in range(6)]
        b = base({n: {"n": 20, "p50": 20.0, "p90": 22.0} for n in names},
                 {"modules shard (rest)": {"n": 20, "p50": 200.0, "p90": 230.0}})
        slow_runner = {n: 30.0 for n in names}                # everything takes 1.5 times as long, so the job does too
        self.assertEqual([], tg.compare(b, cur(slow_runner, {"modules shard (rest)": 290.0}), T))
        flags = tg.compare(b, cur(dict(slow_runner, **{names[0]: 60.0})), T)
        self.assertEqual([("class", names[0], True)], kinds(flags), "a class slower than its runner explains still shows")

    def test_without_a_known_speed_a_flag_is_only_reported(self):
        k = "optimizer|m|a.OneBigTest"                        # the only class of its job: is it slow, or its runner?
        b = base({k: {"n": 20, "p50": 100.0, "p90": 140.0}}, {"modules shard (optimizer)": {"n": 20, "p50": 180.0, "p90": 219.0}})
        flags = tg.compare(b, cur({k: 181.0}, {"modules shard (optimizer)": 260.0}), T)
        self.assertEqual({("class", k, False), ("job", "modules shard (optimizer)", False)}, set(kinds(flags)))
        over = [f for f in tg.compare(b, cur({}, {"modules shard (optimizer)": 320.0}), T) if f["kind"] == "job-limit"]
        self.assertEqual([("job-limit", "modules shard (optimizer)", False)], kinds(over), "the 300 s line too")
        self.assertIn("speed of the runner", over[0]["why"])

    def test_a_job_that_is_slower_as_a_whole_is_named_in_the_table(self):
        c = cur()
        c["classes"] = {k: v * (1.4 if k.startswith("rest|") else 1) for k, v in c["classes"].items()}
        self.assertEqual([], tg.compare(base({}), c, T))
        self.assertIn("rest **1.4**, ", tg.markdown(base({}), c, [], "x"))

    def test_a_fast_runner_makes_no_time_look_slow(self):
        names = [f"rest|m|a.T{i}" for i in range(6)]
        b = base({n: {"n": 20, "p50": 20.0, "p90": 22.0} for n in names})
        self.assertEqual([], tg.compare(b, cur(dict({n: 10.0 for n in names}, **{names[0]: 20.0})), T))

    def test_a_thin_baseline_flags_nothing(self):
        b = base({K: {"n": 9, "p50": 40.0, "p90": 48.0}})
        self.assertEqual([], tg.compare(b, cur({K: 400.0}), T))

    def test_a_missing_baseline_flags_nothing_not_even_new_classes(self):
        for b in (None, {}, {"runs": 0, "wall": None, "jobs": {}, "classes": {}}):
            self.assertEqual([], tg.compare(b, cur({K: 400.0}, {"headless": 290.0}), T))

    def test_markov_sbn_is_reported_but_never_fails(self):
        k = "markov-sbn|m|a.MarkovEngineTest"
        flags = tg.compare(base({k: {"n": 20, "p50": 100.0, "p90": 110.0}}), cur({k: 300.0}), T)
        self.assertEqual([("class", k, False)], kinds(flags))


class JobFlags(unittest.TestCase):
    def test_noise_inside_the_margin_passes(self):
        # 229: under p90. 235: over p90, under +20%. 240 = 1.2 x 200: not above it.
        for now in (229.0, 235.0, 240.0):
            self.assertEqual([], tg.compare(base(), cur(jobs={"modules shard (rest)": now}), T), now)

    def test_a_slower_job_flags(self):
        flags = tg.compare(base(), cur(jobs={"headless": 141.0}), T)
        self.assertEqual([("job", "headless", True)], kinds(flags))

    def test_thirty_seconds_is_needed_too(self):
        b = base(jobs={"compat": {"n": 20, "p50": 15.0, "p90": 18.0}})
        self.assertEqual([], tg.compare(b, cur(jobs={"compat": 44.0}), T))
        self.assertEqual(1, len(tg.compare(b, cur(jobs={"compat": 46.0}), T)))

    def test_a_job_over_300_is_reported_and_fails_unless_known_debt(self):
        b = base(jobs={})
        flags = tg.compare(b, cur(jobs={"modules shard (rest)": 480.0, "newer-java (25, 27)": 320.0, "plugins": 301.0,
                                        "modules shard (protege)": 305.0, "build": 300.0}), T)
        self.assertEqual({("job-limit", "modules shard (rest)", False), ("job-limit", "newer-java (25, 27)", False),
                          ("job-limit", "plugins", False), ("job-limit", "modules shard (protege)", True)}, set(kinds(flags)))
        self.assertIn("known debt", [f for f in flags if f["name"] == "plugins"][0]["why"])

    def test_a_job_that_is_over_300_on_main_too_does_not_fail_on_that_line(self):
        b = base(jobs={"modules shard (learning-mebn)": {"n": 20, "p50": 260.0, "p90": 302.0}})
        self.assertEqual([("job-limit", "modules shard (learning-mebn)", False)],
                         kinds(tg.compare(b, cur(jobs={"modules shard (learning-mebn)": 307.0}), T)))

    def test_a_job_far_over_main_fails_on_a_runner_of_unknown_speed(self):
        name = "modules shard (optimizer)"
        far = lambda b, now, job=name: [f for f in kinds(tg.compare(b, cur(jobs={job: now}), T)) if f[0] == "job-far-over"]
        b = base(jobs={name: {"n": 20, "p50": 180.0, "p90": 219.0}})
        self.assertEqual([], far(b, 657.0), "3 times is not over 3 times")
        self.assertEqual([("job-far-over", name, True)], far(b, 658.0))
        small = base(jobs={name: {"n": 20, "p50": 20.0, "p90": 30.0}})
        self.assertEqual([], far(small, 120.0), "a small job needs 120 s too")
        self.assertEqual([("job-far-over", name, True)], far(small, 121.0))
        self.assertEqual([], far(base(jobs={name: {"n": 9, "p50": 20.0, "p90": 30.0}}), 200.0), "too few runs on main")
        self.assertEqual([], far(base(jobs={"headless": {"n": 20, "p50": 20.0, "p90": 30.0}}), 200.0, "headless"),
                         "with a known speed the finer rule decides")
        quiet = "modules shard (markov-sbn)"
        self.assertEqual([("job-far-over", quiet, False)], far(base(jobs={quiet: {"n": 20, "p50": 20.0, "p90": 30.0}}), 200.0, quiet))

    def test_a_job_that_main_does_not_have_fails_on_the_300_line_on_any_runner(self):
        name = "modules shard (brand-new)"
        b = base(jobs={f"modules shard ({x})": {"n": 20, "p50": 200.0, "p90": 230.0} for x in ("rest", "protege")})
        flags = tg.compare(b, cur(jobs={name: 700.0}), T)
        self.assertEqual([("job-limit", name, True)], kinds(flags))
        self.assertIn("doesn't have this job yet", flags[0]["why"])
        self.assertEqual([], tg.compare(b, cur(jobs={name: 300.0}), T))
        none = tg.compare({"runs": 0, "jobs": {}, "classes": {}}, cur(jobs={name: 700.0}), T)
        self.assertEqual([("job-limit", name, False)], kinds(none), "without a baseline every job would look new")
        thin = tg.compare(base(jobs={name: {"n": 3, "p50": 200.0, "p90": 210.0}}), cur(jobs={name: 700.0}), T)
        self.assertEqual([("job-limit", name, False)], kinds(thin), "main has it, in too few runs to say more")

    def test_a_shard_that_moved_to_the_mac_is_not_a_new_job(self):
        name = "modules shard (rest) on Mac"
        shards = {f"modules shard ({x})": {"n": 20, "p50": 200.0, "p90": 230.0} for x in ("rest", "protege")}
        flags = tg.compare(base(jobs=shards), cur(jobs={name: 430.0}), T)
        self.assertEqual([("job-limit", name, False)], kinds(flags))
        self.assertIn("moved to the Mac", flags[0]["why"])
        # once main has 10 runs of it there, the ordinary rules apply
        shards[name] = {"n": 10, "p50": 100.0, "p90": 110.0}
        there = [f"rest (Mac)|m|a.T{i}" for i in range(5)]
        b = base({k: {"n": 10, "p50": 2.0, "p90": 2.2} for k in there}, shards)
        self.assertIn(("job", name, True), kinds(tg.compare(b, cur({k: 2.0 for k in there}, {name: 190.0}), T)))

    def test_known_debt_gets_no_reprieve_from_the_job_flag(self):
        # the TL's ruling: rest is excused from the 300 s line, not from getting slower than main
        b = base(jobs={"modules shard (rest)": {"n": 20, "p50": 400.0, "p90": 450.0}})
        flags = tg.compare(b, cur(jobs={"modules shard (rest)": 520.0}), T)
        self.assertEqual({("job", "modules shard (rest)", True), ("job-limit", "modules shard (rest)", False)}, set(kinds(flags)))

    def test_a_renamed_matrix_label_is_still_compared(self):
        b = base(jobs={"newer-java (25, 27)": {"n": 20, "p50": 200.0, "p90": 220.0}})
        self.assertEqual([("job", "newer-java (25)", True)], kinds(tg.compare(b, cur(jobs={"newer-java (25)": 290.0}), T)))
        # but two shards never stand in for each other
        b = base(jobs={"modules shard (rest)": {"n": 20, "p50": 20.0, "p90": 22.0},
                       "modules shard (protege)": {"n": 20, "p50": 20.0, "p90": 22.0}})
        self.assertEqual([], tg.compare(b, cur(jobs={"modules shard (new)": 290.0}), T))

    def test_markov_sbn_job_never_fails(self):
        b = base(jobs={"modules shard (markov-sbn)": {"n": 20, "p50": 130.0, "p90": 160.0}})
        self.assertEqual([("job", "modules shard (markov-sbn)", False)],
                         kinds(tg.compare(b, cur(jobs={"modules shard (markov-sbn)": 280.0}), T)))


class SecondLook(unittest.TestCase):
    """The nightly baseline doesn't know a slow test that got into main today; main's newest Builds do."""
    REST = "modules shard (rest)"

    def look(self, now, before, name=K, speed=1.0, jobs=None):
        """The flags for class `name` at `now` seconds, when main's newest Builds had it at `before` (None: not there)."""
        c = cur({name: now})
        c["classes"] = {k: v if k == name else v * speed for k, v in c["classes"].items()}
        flags = tg.compare(base(), c, T)
        self.assertEqual([True], [f["fails"] for f in flags], "the first look flags it")
        builds = None if before is None else [
            {"wall": 1, "jobs": jobs or {self.REST: 200.0}, "classes": {} if s is None else {name: s}} for s in before]
        return tg.second_look(flags, tg.speeds(c, base()["classes"], 10), builds, T)[0]

    def test_a_slow_class_that_the_pull_request_brings_may_fail(self):
        self.assertTrue(self.look(80.0, [40.0] * 10)["fails"])
        self.assertTrue(self.look(17.0, [None] * 10, "rest|m|a.BrandNewTest")["fails"], "main never ran it")

    def test_one_that_it_inherits_is_only_reported(self):
        f = self.look(80.0, [40.0] * 9 + [78.0])
        self.assertFalse(f["fails"])
        self.assertIn("main already has this, up to 78 s", f["why"])
        self.assertFalse(self.look(17.0, [None] * 9 + [15.0], "rest|m|a.NewOnMainTest")["fails"], "in main since one Build")

    def test_one_that_is_on_main_and_gets_slower_again_may_fail(self):
        self.assertTrue(self.look(120.0, [40.0] * 5 + [78.0] * 5)["fails"])
        self.assertFalse(self.look(97.0, [78.0] * 10)["fails"], "25% above main's slowest is not over it")
        self.assertTrue(self.look(98.0, [78.0] * 10)["fails"])
        self.assertFalse(self.look(15.0, [10.0] * 10, "rest|m|a.NewOnMainTest")["fails"], "five seconds are needed too")

    def test_the_runner_s_speed_is_taken_out_here_too(self):
        self.assertTrue(self.look(120.0, [78.0] * 10)["fails"])
        self.assertFalse(self.look(120.0, [78.0] * 10, speed=1.3)["fails"])

    def test_only_the_ten_newest_that_ran_the_job_count(self):
        self.assertTrue(self.look(80.0, [78.0] + [40.0] * 10)["fails"], "an older one was slow, and it is fixed since")

    def test_without_enough_builds_a_flag_is_only_reported(self):
        self.assertIn("could not be read", self.look(80.0, None)["why"])
        for builds, jobs in (([], None), ([40.0] * 4, None), ([None] * 10, {"modules shard (protege)": 200.0})):
            f = self.look(80.0, builds, jobs=jobs)
            self.assertFalse(f["fails"])
            self.assertIn("of main's newest Builds ran this job", f["why"])
        self.assertTrue(self.look(80.0, [40.0] * 5)["fails"])

    def test_jobs_get_the_second_look_too(self):
        flags = tg.compare(base(), cur(jobs={"headless": 160.0}), T)
        build = lambda s: {"wall": 1, "jobs": {"headless": s}, "classes": {}}
        self.assertTrue(tg.second_look(flags, {"headless": 1.0}, [build(110.0)] * 10, T)[0]["fails"])
        self.assertFalse(tg.second_look(flags, {"headless": 1.0}, [build(110.0)] * 9 + [build(150.0)], T)[0]["fails"])

    def test_a_job_that_is_new_can_t_be_in_main_s_builds(self):
        name = "modules shard (brand-new)"
        b = base(jobs={f"modules shard ({x})": {"n": 20, "p50": 200.0, "p90": 230.0} for x in ("rest", "protege")})
        flags = tg.compare(b, cur(jobs={name: 700.0}), T)
        main = {"wall": 1, "jobs": {self.REST: 200.0, "modules shard (protege)": 200.0}, "classes": {}}
        self.assertTrue(tg.second_look(flags, {}, [main] * 5, T)[0]["fails"])
        self.assertFalse(tg.second_look(flags, {}, [main] * 4, T)[0]["fails"])
        self.assertFalse(tg.second_look(flags, {}, [main] * 9 + [{**main, "jobs": {**main["jobs"], name: 650.0}}], T)[0]["fails"])

    def test_a_flag_that_only_reports_keeps_its_own_reason(self):
        f = {"kind": "run", "name": "wall time of the run", "now": 400, "p50": 1, "p90": 2, "fails": False, "why": "x"}
        self.assertEqual([f], tg.second_look([f], {}, None, T))


class RunAndVerdict(unittest.TestCase):
    def test_a_class_name_does_not_break_the_table(self):
        self.assertEqual("rest · unbbayes.prs.prm.ru · a.SlowTest", tg.shown(K))

    def test_wall_time_over_budget_is_reported_only(self):
        flags = tg.compare(base(), cur(wall=436.0), T)
        self.assertEqual([("run", "wall time of the run", False)], kinds(flags))
        self.assertEqual([], tg.compare(base(), cur(wall=300.0), T))

    def test_wall_time_fails_once_the_file_says_so(self):
        self.assertTrue(tg.compare(base(), cur(wall=301.0), dict(T, run_wall_fails=True))[0]["fails"])

    def test_report_only_passes_whatever_fired(self):
        flags = tg.compare(base(), cur({K: 61.0}), T)
        code, line = tg.verdict(flags, [], T, enforce=False)
        self.assertEqual(0, code)
        self.assertIn("would fail", line)

    def test_enforcing_fails_and_the_label_lets_it_through(self):
        flags = tg.compare(base(), cur({K: 61.0}), T)
        self.assertEqual(1, tg.verdict(flags, ["gate:auto"], T, enforce=True)[0])
        code, line = tg.verdict(flags, ["gate:auto", "ci-time:accepted"], T, enforce=True)
        self.assertEqual(0, code)
        self.assertIn("accepted", line)

    def test_enforcing_passes_on_flags_that_may_not_fail(self):
        flags = tg.compare(base(), cur(jobs={"plugins": 350.0}, wall=400.0), T)
        self.assertEqual(2, len(flags))
        self.assertEqual(0, tg.verdict(flags, [], T, enforce=True)[0])

    def test_the_largest_excess_comes_first(self):
        flags = tg.compare(base(), cur({K: 61.0}, {"headless": 241.0}), T)
        self.assertEqual(["headless", K], [f["name"] for f in flags])


SUREFIRE = ("[INFO] --- surefire:3.2.5:test (default-test) @ unbbayes.prs.prm.ru ---\n"
            "[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: {} s -- in a.SlowTest\n")


class CommandLine(unittest.TestCase):
    def run_cli(self, secs, baseline=True, extra=()):
        with tempfile.TemporaryDirectory() as d:
            run = os.path.join(d, "run")
            os.mkdir(run)
            jobs = [{"id": 7, "name": "modules shard (rest)", "conclusion": "success", "created_at": "2026-12-23T07:00:00Z",
                     "started_at": "2026-12-23T07:00:10Z", "completed_at": "2026-12-23T07:03:30Z"},
                    {"id": 8, "name": "learning-macos", "conclusion": "skipped", "created_at": "2026-12-23T07:00:00Z",
                     "started_at": None, "completed_at": None}]
            with open(os.path.join(run, "jobs.json"), "w", encoding="utf-8") as f:
                json.dump({"jobs": jobs}, f)
            with open(os.path.join(run, "7.log"), "w", encoding="utf-8") as f:
                f.write(SUREFIRE.format(secs))
                f.write("\n[INFO] --- surefire:3.2.5:test (default-test) @ m ---\n")
                f.writelines("[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.0 s -- in "
                             f"steady.S{i}\n" for i in range(5))
            b = os.path.join(d, "baseline.json")
            if baseline:
                with open(b, "w", encoding="utf-8") as f:
                    json.dump(base(), f)
            summary = os.path.join(d, "summary.md")
            out, err = io.StringIO(), io.StringIO()
            with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
                code = tg.main(["--baseline", b, "--run", run, "--summary", summary, *extra])
            with open(summary, encoding="utf-8") as f:
                return code, out.getvalue(), f.read(), err.getvalue()

    def test_a_regression_is_in_the_table_and_report_only_exits_zero(self):
        code, out, summary, _ = self.run_cli(61)
        self.assertEqual(0, code)
        self.assertEqual(out, summary)
        self.assertIn("| class | `rest · unbbayes.prs.prm.ru · a.SlowTest` | 61 s | 40 s | 48 s |", out)
        self.assertIn("wall time **210 s**", out)                    # 07:00:00 queued to 07:03:30 done
        self.assertIn("report-only now", out)
        self.assertIn("rest **1.0**", out)

    def look(self, secs, newest, extra=("--enforce",)):
        """run_cli with --newest; `newest`: the class's seconds in main's newest Builds, or the error that reading them gives."""
        def fake(run, shards, cache, n, look_back):
            self.assertEqual((["rest"], 10, 60), (shards, n, look_back))
            if isinstance(newest, Exception):
                raise newest
            return newest
        real = tg.cb.newest, tg.load_run, tg.current
        tg.cb.newest = fake
        tg.load_run = lambda d: d if isinstance(d, float) else real[1](d)
        tg.current = lambda r: {"wall": 1, "jobs": {"modules shard (rest)": 200.0}, "classes": {K: r}} if isinstance(r, float) else real[2](r)
        try:
            return self.run_cli(secs, extra=["--newest", "x", *extra])
        finally:
            tg.cb.newest, tg.load_run, tg.current = real

    def test_enforce_exits_one_and_the_label_zero(self):
        self.assertEqual(1, self.look(61, [40.0] * 10)[0])
        self.assertEqual(0, self.look(61, [40.0] * 10, ["--enforce", "--labels", "gate:tl, ci-time:accepted"])[0])

    def test_what_main_already_has_stays_in_the_table_and_passes(self):
        code, out, _, _ = self.look(61, [40.0] * 9 + [60.0])
        self.assertEqual(0, code)
        self.assertRegex(out, r"a\.SlowTest` \| 61 s .*main already has this, up to 60 s in its newest Builds\) \| no \|")

    def test_newest_builds_that_can_t_be_read_never_fail_a_pull_request(self):
        for error in (tg.subprocess.CalledProcessError(1, "gh"), tg.zipfile.BadZipFile("x"), KeyError("jobs"), OSError("x"), ValueError("x")):
            code, out, _, err = self.look(61, error)
            self.assertEqual(0, code)
            self.assertIn("could not be read", out)
            self.assertIn(type(error).__name__, err)

    def test_a_call_that_hangs_ends_at_the_time_limit(self):
        t = {**T, "main_newest": {**T["main_newest"], "time_limit_seconds": 0.2}}
        flag = {"kind": "class", "name": K, "now": 80.0, "fails": True, "why": "x"}
        real, alarm = tg.cb.newest, tg.signal.getsignal(tg.signal.SIGALRM)
        tg.cb.newest = lambda *a: tg.subprocess.run(["sleep", "30"], check=True)
        err, start = io.StringIO(), time.monotonic()
        try:
            with contextlib.redirect_stderr(err):
                self.assertIsNone(tg.read_newest([flag], "run", "cache", t))
        finally:
            tg.cb.newest = real
        self.assertLess(time.monotonic() - start, 20)
        self.assertIn("TimeoutError: not done after 0.2 s", err.getvalue())
        self.assertEqual((0.0, 0.0), tg.signal.getitimer(tg.signal.ITIMER_REAL), "no alarm is left behind")
        self.assertEqual(alarm, tg.signal.getsignal(tg.signal.SIGALRM))

    def test_enforcing_without_the_second_look_is_refused(self):
        with self.assertRaises(SystemExit), contextlib.redirect_stderr(io.StringIO()):
            tg.main(["--baseline", "b", "--run", "r", "--enforce"])

    def test_no_call_is_made_when_nothing_may_fail(self):
        real, tg.cb.newest = tg.cb.newest, lambda *a: self.fail("asked GitHub for nothing")
        try:
            self.assertEqual(0, self.run_cli(41, extra=["--newest", "x", "--enforce"])[0])
        finally:
            tg.cb.newest = real

    def test_a_quiet_run_says_so(self):
        code, out, _, _ = self.run_cli(41)
        self.assertEqual(0, code)
        self.assertIn("Nothing got slower than the margins allow.", out)

    def test_a_missing_baseline_passes_and_says_so(self):
        code, out, _, err = self.run_cli(900, baseline=False, extra=["--enforce", "--newest", "x"])
        self.assertEqual(0, code)
        self.assertIn("No baseline to compare with", out)
        self.assertIn("no usable baseline", err)


if __name__ == '__main__':
    unittest.main()
