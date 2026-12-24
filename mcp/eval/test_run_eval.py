"""Tests for run_eval.py's learning path (#1092): the arms that use data go through the MCP
server's learning tools (load_data, learn_network, fit_cpts), and state names are no longer renamed.

    python3 -m unittest discover -s mcp/eval -p 'test_run_eval.py'

The first class needs no Java. The second starts the real server and EvalKit, so it runs only when
mcp/target/unbbayes-mcp.jar and a Learning jar with the learning tools (1.15.0 or later, for
example modules/unbbayes.learning/target's) exist; it is skipped otherwise.
"""
import glob
import hashlib
import json
import os
import shutil
import subprocess
import tempfile
import unittest
import zipfile
from unittest import mock

import report
import run_eval


class WithoutJava(unittest.TestCase):

    def test_state_renames_are_gone(self):
        # the issue's exit criterion: the eval runs with the networks' own state names
        self.assertFalse(hasattr(run_eval, "STATE_RENAMES"))

    def test_learning_server_puts_the_learning_jar_on_the_class_path(self):
        cmd = run_eval.server_command("/root", learning=True)
        cp = cmd[cmd.index("-cp") + 1].split(os.pathsep)
        self.assertEqual([run_eval.JAR, run_eval.LEARNING_JAR], cp)
        # -jar would ignore -cp, so the main class is named
        self.assertNotIn("-jar", cmd)
        self.assertEqual(["unbbayes.mcp.McpMain", "--root", "/root"], cmd[-3:])

    def test_plain_server_is_unchanged(self):
        self.assertEqual(["java", "-Djava.awt.headless=true", "-jar", run_eval.JAR, "--root", "/root"],
                         run_eval.server_command("/root"))

    def test_default_learning_jar_prefers_the_one_built_here(self):
        with tempfile.TemporaryDirectory() as repo:
            target = os.path.join(repo, "modules", "unbbayes.learning", "target")
            os.makedirs(target)
            for name in ("unbbayes.learning-1.15.0-SNAPSHOT.jar", "unbbayes.learning-1.15.0-SNAPSHOT-sources.jar"):
                open(os.path.join(target, name), "w").close()
            with mock.patch.object(run_eval, "REPO", repo):
                self.assertEqual(os.path.join(target, "unbbayes.learning-1.15.0-SNAPSHOT.jar"),
                                 run_eval.default_learning_jar())
                os.remove(os.path.join(target, "unbbayes.learning-1.15.0-SNAPSHOT.jar"))
                # only a sources jar: fall back to the installed one
                self.assertTrue(run_eval.default_learning_jar().endswith("unbbayes.learning-1.4.10.jar"))

    def test_rel_is_relative_to_the_learning_server_root(self):
        with mock.patch.object(run_eval, "WORK", "/w"):
            self.assertEqual(os.path.join("nets", "a.net"), run_eval.Learner.rel("/w/nets/a.net"))
            self.assertEqual("child-100.tsv", run_eval.Learner.rel("/w/child-100.tsv"))

    def test_varied_columns_leaves_out_a_column_with_one_value(self):
        with tempfile.TemporaryDirectory() as work:
            data = os.path.join(work, "alarm-100.tsv")
            with open(data, "w") as f:
                f.write("A\tAnaphylaxis\tB\nyes\tfalse\tlow\nno\tfalse\thigh\n")
            out, constant = run_eval.Learner.varied_columns(data)
            self.assertEqual(["Anaphylaxis"], constant)
            with open(out) as f:
                self.assertEqual("A\tB\nyes\tlow\nno\thigh\n", f.read())
            # every column varies: the file itself, no copy
            with open(data, "w") as f:
                f.write("A\tB\nyes\tlow\nno\thigh\n")
            self.assertEqual((data, []), run_eval.Learner.varied_columns(data))

    def test_a_cached_bnlearn_copy_with_renamed_states_stops_the_run(self):
        # a work/ folder from before #1092 holds a copy whose states were renamed; using it would
        # mix two spellings of the same states, so the run stops instead
        with tempfile.TemporaryDirectory() as work:
            nets = os.path.join(work, "nets")
            os.makedirs(nets)
            with open(os.path.join(nets, "true-child.net"), "w") as f:
                f.write('node Age { states = ("days0to3" "days4to10" "days11to30"); }\n')
            with mock.patch.object(run_eval, "WORK", work), mock.patch.object(run_eval, "NETS", nets):
                with self.assertRaisesRegex(RuntimeError, "delete"):
                    run_eval.fetch_bnlearn("child")

    def test_a_cached_copy_as_published_is_used_without_a_download(self):
        with tempfile.TemporaryDirectory() as work:
            nets = os.path.join(work, "nets")
            os.makedirs(nets)
            raw = b"net { }\n"
            with open(os.path.join(nets, "true-child.net"), "wb") as f:
                f.write(raw)
            pinned = dict(run_eval.BNLEARN_SHA256, child=hashlib.sha256(raw).hexdigest())
            with mock.patch.object(run_eval, "NETS", nets), mock.patch.object(run_eval, "BNLEARN_SHA256", pinned), \
                    mock.patch.object(run_eval.urllib.request, "urlopen", side_effect=AssertionError("downloaded")):
                self.assertEqual(os.path.join(nets, "true-child.net"), run_eval.fetch_bnlearn("child"))

class HybridReportTest(unittest.TestCase):

    def test_errors_and_counts(self):
        data = {"key": "data|asia", "model": None, "net": "asia", "runs": [
            {"arm": arm, "n": n, "mean_error": e} for n in report.SIZES
            for arm, e in (("data-k2-random-order", 0.3), ("data-k2-random-order", 0.1), ("data-hill-climbing-bic", 0.15),
                           ("true-structure-fit", 0.005))]}
        reply = lambda rep, own, hybrid: {"key": "k", "model": "m", "net": "asia", "rep": rep, "runs": [
            {"arm": "knowledge", "mean_error": own, "models": ["m-1"], "cost_usd": 0.5}] + (
            [] if own is None else [{"arm": "hybrid-fit", "n": n, "mean_error": hybrid} for n in report.SIZES])}
        rows = [data, reply(1, 0.2, 0.01), reply(2, 0.4, 0.02), reply(3, None, None)]
        cell = report.hybrid_errors(rows)["m"]["asia"]
        self.assertEqual((3, 1), (cell["runs"], cell["failed"]))
        self.assertAlmostEqual(0.3, cell["own"])
        self.assertAlmostEqual(0.015, cell["hybrid", 100])
        self.assertAlmostEqual(0.15, cell["data", 100])                 # K2's mean is 0.2; hill climbing is better
        self.assertEqual((1, 0, 0), report.against([cell], ("hybrid", 100), ("data", 100)))
        self.assertEqual((0, 1, 0), report.against([cell], ("hybrid", 100), ("ceiling", 100)))
        text = "\n".join(report.hybrid_tables(rows, []))
        self.assertIn("## m (`m-1`)", text)
        self.assertIn("3 replies, 1 without a usable network, $1.50", text)
        self.assertIn("| asia | 2 | 0.300 | 0.015 | 0.150 | 0.005 |", text)


class PlanOnlyTest(unittest.TestCase):
    """--plan-only (#1009): no API key, a limit, and nothing recorded for a call that failed. No model is called."""

    def test_the_login(self):
        with mock.patch.dict(os.environ, {"ANTHROPIC_API_KEY": "x", "CLAUDE_CODE_USE_BEDROCK": "1", "HOME": "/h"}):
            plan = run_eval.PlanOnly(6)
        self.assertEqual("/h", plan.env["HOME"])
        self.assertFalse([k for k in plan.env if k.startswith(("ANTHROPIC", "CLAUDE"))])
        for status, good in (({"loggedIn": True, "authMethod": "claude.ai"}, True), ({"loggedIn": False}, False),
                             ({"loggedIn": True, "authMethod": "claude.ai", "apiKeySource": "helper"}, False),
                             ({"loggedIn": True, "authMethod": "api_key"}, False)):
            with mock.patch.object(subprocess, "run", return_value=mock.Mock(stdout=json.dumps(status))):
                if good:
                    plan.check_login()
                else:
                    self.assertRaises(run_eval.Stop, plan.check_login)

    def test_the_limit(self):
        plan = run_eval.PlanOnly(1.0, spent=0.4)
        reply = {"type": "result", "result": "{}", "total_cost_usd": 0.7}
        self.assertAlmostEqual(0.6, plan.left())
        plan.count([reply])
        self.assertRaisesRegex(run_eval.Stop, "limit of .1.00", plan.left)

    def test_extra_usage_and_errors_stop_every_later_call(self):
        reply = {"type": "result", "result": "{}", "total_cost_usd": 0.1}
        for events in ([{"type": "rate_limit_event", "rate_limit_info": {"isUsingOverage": True}}, reply],
                       [dict(reply, is_error=True)], []):
            plan = run_eval.PlanOnly(6)
            self.assertRaises(run_eval.Stop, plan.count, events)
            self.assertRaises(run_eval.Stop, plan.left)

    def test_a_reply_is_kept_and_used_again(self):
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.object(run_eval, "REPLIES", os.path.join(folder, "r.jsonl")), \
                mock.patch.object(run_eval, "build_prompt", return_value="p"), \
                mock.patch.object(run_eval, "run_model", return_value={"text": "{\"nodes\": []}", "models": ["m-1"]}) as called:
            for _ in range(2):
                r = run_eval.knowledge_reply("claude:m-1", "asia", {}, 2)
                self.assertEqual(("claude:m-1|asia|r2", "{\"nodes\": []}", ["m-1"]), (r["key"], r["text"], r["models"]))
            self.assertEqual(1, called.call_count)

    def test_a_failed_reply_is_kept_but_asked_again(self):
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.object(run_eval, "REPLIES", os.path.join(folder, "r.jsonl")), \
                mock.patch.object(run_eval, "build_prompt", return_value="p"), \
                mock.patch.object(run_eval, "run_model", side_effect=[{"error": "timeout"}, {"text": "{}"}]) as called:
            replies = [run_eval.knowledge_reply("claude:m-1", "asia", {}, 1) for _ in range(3)]
            self.assertEqual(["timeout", None, None], [r["error"] for r in replies])
            self.assertEqual(2, called.call_count)
            with open(run_eval.REPLIES) as f:
                self.assertEqual(2, len(f.readlines()))


class FakeMcp:
    """Stands in for the learning server: records every call, answers learn_network with no arcs."""

    calls = []

    def __init__(self, *args, **kwargs):
        pass

    def call(self, tool, args):
        FakeMcp.calls.append((tool, args))
        return {"ok": True, "data": {"arcs": []} if tool == "learn_network" else {}}

    def close(self):
        pass


class EveryWeightZeroArmIsNearMle(unittest.TestCase):
    """#2451: every arm fitted without a prior sends EvalKit's 1e-6 per cell; hybrid-fit keeps its prior."""

    def setUp(self):
        FakeMcp.calls = []
        self.work = tempfile.mkdtemp(prefix="eval-2451-")
        self.data = os.path.join(self.work, "two-100.tsv")
        with open(self.data, "w") as f:
            f.write("A\tB\nyes\tlow\nno\thigh\n")
        desc = {"nodes": [{"name": "A", "states": ["yes", "no"], "parents": []},
                          {"name": "B", "states": ["low", "high"], "parents": []}]}
        self.task = {"file": os.path.join(self.work, "true-two.net"), "desc": desc, "data": {"100": self.data},
                     "queries": []}
        self.patches = [mock.patch.object(run_eval, "WORK", self.work),
                        mock.patch.object(run_eval, "Mcp", FakeMcp),
                        mock.patch.object(run_eval, "kit", lambda *a: desc if a[0] == "describe" else {}),
                        mock.patch.object(run_eval, "build_network", lambda *a: []),
                        mock.patch.object(run_eval, "query_errors", lambda *a: [0.0])]
        for p in self.patches:
            p.start()

    def tearDown(self):
        for p in self.patches:
            p.stop()
        shutil.rmtree(self.work, ignore_errors=True)

    def fits(self):
        return [args for tool, args in FakeMcp.calls if tool == "fit_cpts"]

    def test_the_constant_is_evalkits(self):
        self.assertEqual(1e-6, run_eval.EVAL_PSEUDOCOUNT)

    def test_the_data_arms_and_the_ceiling_send_it(self):
        out = run_eval.run_build_data("two", self.task, seeds=(1, 2))
        self.assertEqual(["data-k2-random-order", "data-k2-random-order", "data-hill-climbing-bic",
                          "true-structure-fit"], [r["arm"] for r in out])
        # one refit per learned network, and the ceiling's own fit
        self.assertEqual([{"prior_weight": 0, "pseudocount": 1e-6}] * 4, self.fits())

    def test_hybrid_k2_order_refits_with_it_and_hybrid_fit_keeps_its_prior(self):
        learner = run_eval.Learner()
        learner.fit(self.task["file"], self.data, os.path.join(self.work, "h.net"), run_eval.HYBRID_PRIOR_WEIGHT)
        learner.learn(self.data, self.task["file"], os.path.join(self.work, "k2.net"), "K2", ["A", "B"])
        # a prior keeps every row defined: fit_cpts refuses a pseudocount next to one
        self.assertEqual([{"prior_weight": 10}, {"prior_weight": 0, "pseudocount": 1e-6}], self.fits())


def learning_jar_has_the_tools():
    """True when the Learning jar provides the learning tools (a DataLearner service)."""
    try:
        with zipfile.ZipFile(run_eval.LEARNING_JAR) as z:
            return "META-INF/services/unbbayes.actions.DataLearner" in z.namelist()
    except (OSError, zipfile.BadZipFile):
        return False


HAVE_SERVER = (shutil.which("java") is not None and os.path.exists(run_eval.JAR)
               and glob.glob(os.path.join(os.path.dirname(run_eval.JAR), "lib", "*.jar")) != []
               and learning_jar_has_the_tools())

# Child's age states as bnlearn publishes them, which the eval used to rename (#742)
AGE = ["0-3_days", "4-10_days", "11-30_days"]


@unittest.skipUnless(HAVE_SERVER, "needs java, mcp/target/unbbayes-mcp.jar with its lib/ and a Learning jar "
                                  "with the learning tools (1.15.0 or later)")
class ThroughTheLearningTools(unittest.TestCase):
    """A two-node network with Child's awkward state names, sampled, refitted and learned."""

    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.mkdtemp(prefix="eval-1092-")
        cls.patches = [mock.patch.object(run_eval, "WORK", cls.tmp),
                       mock.patch.object(run_eval, "NETS", os.path.join(cls.tmp, "nets"))]
        for p in cls.patches:
            p.start()
        os.makedirs(run_eval.NETS)
        spec = [("Age", "the newborn's age", AGE, [], [[0.6, 0.3, 0.1]]),
                ("Sick", "the baby is sick", ["yes", "no"], ["Age"], [[0.9, 0.1], [0.5, 0.5], [0.1, 0.9]])]
        mcp = run_eval.Mcp(run_eval.NETS)
        try:
            cls.truth, _ = run_eval.synthetic_network(mcp, spec, "true-ages")
        finally:
            mcp.close()
        cls.data = os.path.join(cls.tmp, "ages-2000.tsv")
        run_eval.kit("sample", cls.truth, 2000, 42, cls.data)
        cls.learner = run_eval.Learner()

    @classmethod
    def tearDownClass(cls):
        cls.learner.close()
        for p in cls.patches:
            p.stop()
        shutil.rmtree(cls.tmp, ignore_errors=True)

    def states(self, path):
        return {n["name"]: n["states"] for n in run_eval.kit("describe", path)["nodes"]}

    def test_the_sample_keeps_the_published_state_names(self):
        with open(self.data) as f:
            values = {line.split("\t")[0] for line in list(f)[1:] if line.strip()}
        self.assertEqual(set(AGE), values)

    def test_fit_with_the_true_tables_as_prior_lands_near_the_truth(self):
        out = self.learner.fit(self.truth, self.data, os.path.join(self.tmp, "fitted.net"), 10)
        self.assertEqual(AGE, self.states(out)["Age"])
        errors = run_eval.query_errors(out, run_eval.make_queries(self.truth, run_eval.kit("describe", self.truth), 4, 1))
        # 2,000 rows and a correct prior: every answer close to the truth
        self.assertLess(max(errors), 0.05)

    def test_the_true_structure_fit_matches_evalkits_fit(self):
        # #2451, the real path: the ceiling arm through fit_cpts (pseudocount 1e-6) and EvalKit's own
        # fit (counts + 1e-6, the pre-#1092 estimator) give the same tables on the same rows
        ours = self.learner.fit(self.truth, self.data, os.path.join(self.tmp, "oracle.net"), 0)
        theirs = os.path.join(self.tmp, "evalkit.net")
        run_eval.kit("fit", self.truth, self.data, theirs, 0)
        cells = 0
        for a, b in zip(run_eval.kit("describe", ours)["nodes"], run_eval.kit("describe", theirs)["nodes"]):
            self.assertEqual(a["name"], b["name"])
            for row_a, row_b in zip(a["cpt"], b["cpt"]):
                self.assertEqual(row_a["given"], row_b["given"])
                for x, y in zip(row_a["p"], row_b["p"]):
                    self.assertAlmostEqual(x, y, delta=1e-9)
                    cells += 1
        self.assertEqual(3 + 6, cells)

    def test_k2_in_causal_order_finds_the_arc_and_keeps_every_state(self):
        out = os.path.join(self.tmp, "k2.net")
        arcs = self.learner.learn(self.data, self.truth, out, "K2", ["Age", "Sick"])
        self.assertEqual([["Age", "Sick"]], arcs)
        self.assertEqual({"Age": AGE, "Sick": ["yes", "no"]}, self.states(out))
        self.assertEqual(0, run_eval.kit("compare", self.truth, out)["shd"])

    def test_a_column_with_one_value_stays_as_an_unconnected_node(self):
        # learn_network refuses a one-state column (Alarm's Anaphylaxis in 100 rows); the search
        # runs without it and the node keeps its true states, unconnected
        only = os.path.join(self.tmp, "young-only.tsv")
        with open(self.data) as f:
            rows = [line for line in f if line.strip()]
        with open(only, "w") as f:
            f.writelines([rows[0]] + [r for r in rows[1:] if r.startswith("0-3_days")][:200])
        out = os.path.join(self.tmp, "young.net")
        arcs = self.learner.learn(only, self.truth, out, "K2", ["Age", "Sick"])
        self.assertEqual([], arcs)
        self.assertEqual({"Age": AGE, "Sick": ["yes", "no"]}, self.states(out))

    def test_learning_keeps_a_state_the_data_never_shows(self):
        # 30 rows with no "11-30_days": learn_network alone would drop that state, and every query
        # about it would fail; the tables are fitted on the true states instead
        small = os.path.join(self.tmp, "no-old.tsv")
        with open(self.data) as f:
            rows = [line for line in f if line.strip()]
        kept = [rows[0]] + [r for r in rows[1:] if not r.startswith("11-30_days")][:30]
        with open(small, "w") as f:
            f.writelines(kept)
        out = os.path.join(self.tmp, "small.net")
        self.learner.learn(small, self.truth, out, "HillClimbing")
        self.assertEqual(AGE, self.states(out)["Age"])


if __name__ == "__main__":
    unittest.main()
