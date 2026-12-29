"""Tests of tools/release/check_version_steps.py (#2073): versions.txt against the last releases.

The cases the Uber TL asked for: #2064 itself (a wrong base, no "(released)" marker), a correct bump, a skip, and a
module released on its own after the core tag (Learning 1.15.0 after core 4.49.0), and a cut release branch that has no
tag yet (#2849). The last ones use a throwaway git repository with real tags and branches, as CI's depth-1 fetch has
them. Only the standard library and git.
"""

from __future__ import annotations

import contextlib
import io
import os
import subprocess
import sys
import tempfile
import unittest
from unittest import mock
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "tools" / "release"))
import check_version_steps as cvs  # noqa: E402


class ProductBranchTest(unittest.TestCase):
    """#2526: on release/<product>-<version> only the product's own components are checked."""

    def keep(self, branch, name):
        scope = cvs.branch_scope([branch])
        return True if scope is None else scope(name)

    def test_a_web_release_branch_checks_no_core_or_plugin_component(self):
        for name in ("unbbayes", "unbbayes.prs.mebn", "unbbayes.gui.mebn.prowl2rl", "unbbayes.model.umpst", "unbbayes.learning"):
            self.assertFalse(self.keep("release/web-1.1.0", name), name)

    def test_learning_keeps_its_own_and_plugins_keep_every_plugin(self):
        self.assertTrue(self.keep("release/learning-1.16.0", "unbbayes.learning.incrementalLearning"))
        self.assertFalse(self.keep("release/learning-1.16.0", "unbbayes.prs.mebn"))
        # #3279: MEBN Learning is released by itself, so a Learning release doesn't ship it
        for branch in ("release/learning-1.18.0", cvs.tag_branch("refs/tags/learning-v1.18.0")):
            self.assertTrue(self.keep(branch, "unbbayes.learning"), branch)
            self.assertFalse(self.keep(branch, "unbbayes.learning.mebn"), branch)
        self.assertTrue(self.keep("release/plugins-4.50.0", "unbbayes.prs.mebn"))
        self.assertFalse(self.keep("release/plugins-4.50.0", "unbbayes"))

    def test_mebn_and_mebn_learning_each_keep_their_plugin_alone(self):
        self.assertTrue(self.keep("release/mebn-1.23.2", "unbbayes.prs.mebn"))
        for name in ("unbbayes", "unbbayes.learning.mebn", "unbbayes.gui.mebn.ontology.protege"):
            self.assertFalse(self.keep("release/mebn-1.23.2", name), name)
        # #3279: a product's name may have a dash
        for branch in ("release/mebn-learning-0.3.0", cvs.tag_branch("refs/tags/mebn-learning-v0.3.0")):
            self.assertTrue(self.keep(branch, "unbbayes.learning.mebn"), branch)
            for name in ("unbbayes", "unbbayes.prs.mebn", "unbbayes.learning", "unbbayes.learning.incrementalLearning"):
                self.assertFalse(self.keep(branch, name), f"{branch}: {name}")

    def test_a_products_tag_is_read_as_its_branch(self):
        for tag, branch in (("refs/tags/mebn-v1.23.3", "release/mebn-1.23.3"), ("mebn-learning-v0.3.0", "release/mebn-learning-0.3.0"),
                            ("refs/tags/plugins-v4.51.0-p1", "release/plugins-4.51.0-p1"), ("refs/tags/v4.52.0", "v4.52.0"),
                            ("refs/heads/release/mebn-learning-0.3.0", "release/mebn-learning-0.3.0")):
            self.assertEqual(branch, cvs.tag_branch(tag), tag)

    def test_anything_else_is_checked_in_full(self):
        for branch in ("release/4.50.0", "release/4.50.0-commit", "release/475-core-4.37.56", "main", "feature/web-1.1.0", "", None, "release/newthing-1.0.0"):
            self.assertIsNone(cvs.branch_scope([branch]), branch)

    def test_the_first_product_branch_wins(self):
        self.assertIsNotNone(cvs.branch_scope(["feature/x", "release/web-1.1.0", "main"]))
        self.assertIsNone(cvs.branch_scope(["feature/x", "main"]))

    def test_a_forward_merge_into_main_keeps_the_full_check(self):
        """A pull request from release/web-1.1.0 into main has that head; the head is never read, so core's check still runs."""
        env = {"GITHUB_HEAD_REF": "release/web-1.1.0", "GITHUB_BASE_REF": "main", "GITHUB_REF_NAME": "123/merge"}
        self.assertIsNone(cvs.scope_from([], env))

    def test_scope_comes_from_the_flag_then_the_base_then_the_pushed_branch(self):
        self.assertIsNotNone(cvs.scope_from([], {"GITHUB_BASE_REF": "release/web-1.1.0"}))            # a PR into the product branch
        self.assertIsNotNone(cvs.scope_from([], {"GITHUB_BASE_REF": "", "GITHUB_REF_NAME": "release/web-1.1.0"}))   # a push to it
        self.assertIsNotNone(cvs.scope_from(["--branch", "release/web-1.1.0"], {"GITHUB_BASE_REF": "main"}))
        self.assertIsNone(cvs.scope_from([], {"GITHUB_REF_NAME": "main"}))


class StepRuleTest(unittest.TestCase):
    released = {"montecarlo": (1, 1, 3), "gibbs": (1, 3, 4), "lw": (1, 2, 1)}

    def test_the_2064_case_is_caught_without_any_marker(self):
        # main before #2067: the old running count, no "(released)" comment to trust
        current = cvs.read_versions("montecarlo 1.2.3   # 1.1.1 + 1 feature (#1807), 2 bugs (#552)\n"
                                    "gibbs      1.4.4   # 1.1.0 + 3 features\n"
                                    "lw         1.3.1   # 1.2.0 + 1 feature\n")
        bad = cvs.wrong_steps(current, self.released)
        self.assertEqual([b.split(":")[0] for b in bad], ["montecarlo", "gibbs", "lw"])
        self.assertIn("1.2.0 (a feature)", bad[0])

    def test_one_step_or_unchanged_passes(self):
        for nxt in ("1.1.3", "1.1.4", "1.2.0", "2.0.0"):
            self.assertEqual(cvs.wrong_steps({"montecarlo": nxt}, self.released), [], nxt)

    def test_a_skip_or_a_step_back_fails(self):
        for nxt in ("1.1.5", "1.2.1", "1.3.0", "2.0.1", "1.1.2", "1.0.9"):
            self.assertEqual(len(cvs.wrong_steps({"montecarlo": nxt}, self.released)), 1, nxt)
        self.assertIn("a step back", cvs.wrong_steps({"montecarlo": "1.1.2"}, self.released)[0])

    def test_new_components_and_non_versions_are_not_checked(self):
        self.assertEqual(cvs.wrong_steps({"brand.new": "0.3.0", "unbbayes.modules": "@core"}, self.released), [])

    def test_the_highest_released_number_wins(self):
        merged = cvs.merge_released({"a": "1.14.11", "b": "2.0.0"}, {"a": "1.15.0", "b": "1.9.9", "c": "1.0-SNAPSHOT"})
        self.assertEqual(merged, {"a": (1, 15, 0), "b": (2, 0, 0)})


def _pom(artifact: str, version: str) -> str:
    return (f'<project xmlns="http://maven.apache.org/POM/4.0.0"><groupId>org.unbbayes</groupId>'
            f"<artifactId>{artifact}</artifactId><version>{version}</version></project>\n")


class TagsTest(unittest.TestCase):
    """The git side, on a throwaway repository: core tag, then a Learning release of its own."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = Path(self.tmp.name)
        env = {"GIT_AUTHOR_NAME": "t", "GIT_AUTHOR_EMAIL": "t@invalid.example", "GIT_COMMITTER_NAME": "t",
               "GIT_COMMITTER_EMAIL": "t@invalid.example", "GIT_CONFIG_GLOBAL": os.devnull, "GIT_CONFIG_NOSYSTEM": "1"}
        self.env = {**os.environ, **env}
        self.run_git("init", "-q", "-b", "main")
        self.old_root = cvs.ROOT
        cvs.ROOT = self.repo

    def tearDown(self):
        cvs.ROOT = self.old_root
        self.tmp.cleanup()

    def run_git(self, *args, date="2026-12-10T12:00:00Z"):
        subprocess.run(["git", "-C", str(self.repo), *args], check=True, capture_output=True,
                       env={**self.env, "GIT_AUTHOR_DATE": date, "GIT_COMMITTER_DATE": date})

    def commit(self, files: dict[str, str], tag: str | None, date: str):
        for path, text in files.items():
            p = self.repo / path
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(text)
        self.run_git("add", "-A", date=date)
        self.run_git("commit", "-q", "-m", tag or "work", date=date)
        if tag:
            self.run_git("tag", "-a", tag, "-m", tag, date=date)

    def build_history(self):
        # core 4.49.0 ships Learning 1.14.11 (versions.txt at the tag) and Monte Carlo 1.1.3
        self.commit({cvs.VERSIONS: "unbbayes 4.49.0\nunbbayes.learning 1.14.11\nmontecarlo 1.1.3\n",
                     "modules/learning/pom.xml": _pom("unbbayes.learning", "1.14.12-SNAPSHOT")},
                    "v4.49.0", "2026-12-10T12:00:00Z")
        # a release candidate later is not a release
        self.commit({"modules/learning/pom.xml": _pom("unbbayes.learning", "1.99.0")}, "learning-v1.99.0-rc1",
                    "2026-12-11T12:00:00Z")
        # Learning 1.15.0 released on its own after the core tag: its release commit has a final pom version
        self.commit({"modules/learning/pom.xml": _pom("unbbayes.learning", "1.15.0")}, "learning-v1.15.0",
                    "2026-12-12T12:00:00Z")

    def test_a_module_released_on_its_own_counts(self):
        self.build_history()
        base, released = cvs.released_versions()
        self.assertEqual(base, "v4.49.0")
        self.assertEqual(released["unbbayes.learning"], (1, 15, 0))  # not 1.14.11, not the rc's 1.99.0
        # Learning 1.16.0 is one step from 1.15.0; from 1.14.11 alone it would have been a skip
        self.assertEqual(cvs.wrong_steps({"unbbayes.learning": "1.16.0", "montecarlo": "1.2.0"}, released), [])
        self.assertEqual(len(cvs.wrong_steps({"unbbayes.learning": "1.16.0"}, {"unbbayes.learning": (1, 14, 11)})), 1)

    def test_the_last_core_tag_is_the_highest_final_one(self):
        self.build_history()
        self.commit({cvs.VERSIONS: "unbbayes 4.50.0\n"}, "v4.50.0-rc1", "2026-12-13T12:00:00Z")
        self.assertEqual(cvs.last_core_tag(), "v4.49.0")

    def cut(self, branch: str, version: str):
        """A release branch from main whose MEBN pom has ``version``; main is checked out again afterwards."""
        self.run_git("checkout", "-q", "-b", branch)
        self.commit({"modules/mebn/pom.xml": _pom("unbbayes.prs.mebn", version), "cut.txt": branch}, None, "2026-12-15T12:00:00Z")
        self.run_git("checkout", "-q", "main")

    def mebn_steps(self) -> dict[str, bool]:
        """Next MEBN version on main -> whether the check accepts it."""
        _, released = cvs.released_versions()
        return {v: not cvs.wrong_steps({"unbbayes.prs.mebn": v}, released) for v in ("1.23.0", "1.23.1", "1.24.0", "1.25.0")}

    def build_mebn(self):
        """The #2849 case: the last core tag shipped MEBN 1.22.0."""
        self.commit({cvs.VERSIONS: "unbbayes 4.50.0\nunbbayes.prs.mebn 1.22.0\n",
                     "modules/mebn/pom.xml": _pom("unbbayes.prs.mebn", "1.23.0-SNAPSHOT")}, "v4.50.0", "2026-12-14T12:00:00Z")

    def test_a_cut_release_branch_counts_before_its_tag(self):
        self.build_mebn()
        self.assertEqual(self.mebn_steps(), {"1.23.0": True, "1.23.1": False, "1.24.0": False, "1.25.0": False})
        self.cut("release/mebn-1.23.0", "1.23.0")
        self.assertEqual(self.mebn_steps(), {"1.23.0": True, "1.23.1": True, "1.24.0": True, "1.25.0": False})
        # an abandoned release: its branch goes, and its number is free again
        self.run_git("branch", "-D", "release/mebn-1.23.0")
        self.assertFalse(self.mebn_steps()["1.23.1"])

    def test_a_branch_known_only_from_origin_counts(self):
        # as in CI, where the branches are fetched to refs/remotes/origin/release/*
        self.build_mebn()
        self.cut("release/mebn-1.23.0", "1.23.0")
        self.run_git("update-ref", "refs/remotes/origin/release/mebn-1.23.0", "release/mebn-1.23.0")
        self.run_git("branch", "-D", "release/mebn-1.23.0")
        self.assertTrue(self.mebn_steps()["1.23.1"])

    def test_a_snapshot_or_a_helper_branch_does_not_count(self):
        self.build_mebn()
        self.cut("release/mebn-1.23.0", "1.23.0-SNAPSHOT")      # cut, but its release commit isn't there yet
        self.cut("release/mebn-1.23.0-commit", "1.23.0")        # a PR's branch: its name isn't a release's
        self.assertFalse(self.mebn_steps()["1.23.1"])

    def run_main(self, *args, **github):
        """Runs ``main``; ``github`` are the GITHUB_ variables it sees, never those of the CI run around this test."""
        out = io.StringIO()
        env = {f"GITHUB_{name}": value for name, value in {"BASE_REF": "", "REF_NAME": "", **github}.items()}
        with mock.patch.dict(os.environ, env), contextlib.redirect_stdout(out):
            code = cvs.main(list(args))
        return code, out.getvalue()

    def carry(self, mebn: str, core: str = "4.51.0"):
        """MEBN 1.23.0 is tagged, 1.23.1 is final on its cut branch, and versions.txt names ``mebn`` and ``core``."""
        self.build_mebn()
        self.commit({"modules/mebn/pom.xml": _pom("unbbayes.prs.mebn", "1.23.0")}, "mebn-v1.23.0", "2026-12-14T13:00:00Z")
        self.cut("release/mebn-1.23.1", "1.23.1")
        self.commit({cvs.VERSIONS: f"unbbayes {core}\nunbbayes.prs.mebn {mebn}\n"}, None, "2026-12-16T12:00:00Z")

    def test_a_core_release_branch_may_carry_an_older_released_plugin(self):
        # #2856: 4.51.0 carries MEBN 1.23.0, and MEBN 1.23.1 is released before it
        self.carry("1.23.0")
        for target in ("release/4.51.0", "refs/tags/v4.51.0"):
            code, out = self.run_main("--branch", target)
            self.assertEqual(0, code, out)
            self.assertIn("note: unbbayes.prs.mebn: this core release carries 1.23.0; 1.23.1 is newer", out)

    def test_ci_names_the_branch_by_its_own_variables(self):
        # checks.yml passes no option: a pull request into the branch, a push to it, and its tag
        self.carry("1.23.0")
        for github in ({"BASE_REF": "release/4.51.0", "REF_NAME": "3007/merge"}, {"REF_NAME": "release/4.51.0"}, {"REF_NAME": "v4.51.0"}):
            self.assertEqual(0, self.run_main(**github)[0], github)
        # the merge back into main, and a flag that names main
        self.assertEqual(1, self.run_main(BASE_REF="main", REF_NAME="3100/merge")[0])
        self.assertEqual(1, self.run_main("--branch", "main", BASE_REF="release/4.51.0")[0])

    def test_a_product_branch_checks_only_its_own_components(self):
        # #2526 next to #2856: the older plug-in isn't the web's, so it isn't checked there, nor let through as carried
        self.carry("1.23.0")
        code, out = self.run_main("--branch", "release/web-1.1.0")
        self.assertEqual(0, code, out)
        self.assertIn("version-steps: 0 components of the release branch product", out)
        self.assertNotIn("this core release carries", out)

    PLUGINS_TARGETS = ("release/plugins-4.51.0-p1", "plugins-v4.51.0-p1", "refs/tags/plugins-v4.51.0-p1")

    def test_a_plugins_release_may_carry_an_older_released_mebn(self):
        # #3232: plugins-p4 was cut with MEBN 1.23.1, which it doesn't ship, and MEBN 1.23.3 was cut before p4 was merged
        self.carry("1.23.0")
        for target in self.PLUGINS_TARGETS:
            code, out = self.run_main("--branch", target)
            self.assertEqual(0, code, out)
            self.assertIn("note: unbbayes.prs.mebn: this plug-ins release carries 1.23.0; 1.23.1 is newer (#3232)", out)
        # in CI: a pull request into the branch
        self.assertEqual(0, self.run_main(BASE_REF="release/plugins-4.51.0-p1", REF_NAME="3443/merge")[0])

    def test_a_plugins_release_may_not_name_a_mebn_nobody_released(self):
        self.carry("1.22.9")
        for target in self.PLUGINS_TARGETS:
            code, out = self.run_main("--branch", target)
            self.assertEqual(1, code, out)
            self.assertIn("unbbayes.prs.mebn: next 1.22.9", out)

    def test_a_plugins_release_may_not_take_its_own_plugin_back(self):
        # both numbers of the plug-in were really released; only MEBN and Learning may be older
        self.carry("1.23.1")
        self.commit({"modules/msbn/pom.xml": _pom("unbbayes.prs.msbn", "1.2.1")}, "plugins-v4.50.0-p1", "2026-12-16T13:00:00Z")
        self.commit({"modules/msbn/pom.xml": _pom("unbbayes.prs.msbn", "1.2.2")}, "plugins-v4.50.0-p2", "2026-12-16T14:00:00Z")
        self.commit({cvs.VERSIONS: "unbbayes 4.51.0\nunbbayes.prs.mebn 1.23.1\nunbbayes.prs.msbn 1.2.1\n"}, None, "2026-12-16T15:00:00Z")
        for target in self.PLUGINS_TARGETS:
            code, out = self.run_main("--branch", target)
            self.assertEqual(1, code, out)
            self.assertIn("unbbayes.prs.msbn: next 1.2.1, but it last shipped 1.2.2", out)
        self.assertEqual(["unbbayes.learning.mebn", "unbbayes.prs.mebn"],
                         [n for n in ("unbbayes", "unbbayes.learning.mebn", "unbbayes.prs.mebn", "unbbayes.prs.msbn") if cvs.released_elsewhere(n)])

    def test_a_plugins_release_may_carry_an_older_plugin_that_it_does_not_ship(self):
        # #4274: plugins-4.54.1-p6 ships two samplers; MLN 1.0.9 was cut on plugins-4.54.0-p7 before p6 was merged
        self.carry("1.23.1")
        lines = "unbbayes 4.51.0\nunbbayes.prs.mebn 1.23.1\nunbbayes.prs.mln 1.0.8\nunbbayes.prs.msbn {}\n"
        self.commit({cvs.VERSIONS: lines.format("1.2.1")}, "v4.51.0", "2026-12-17T12:00:00Z")
        self.run_git("checkout", "-q", "-b", "release/plugins-4.50.0-p7")
        self.commit({"modules/mln/pom.xml": _pom("unbbayes.prs.mln", "1.0.9")}, None, "2026-12-17T13:00:00Z")
        self.run_git("checkout", "-q", "main")
        self.commit({cvs.VERSIONS: lines.format("1.2.2")}, None, "2026-12-17T14:00:00Z")
        for target in self.PLUGINS_TARGETS:
            code, out = self.run_main("--branch", target)
            self.assertEqual(0, code, out)
            self.assertIn("note: unbbayes.prs.mln: this plug-ins release carries 1.0.8; 1.0.9 is newer (#4274)", out)
        # main, and a plug-ins release of another core, whose tag has no such line
        for target in ("main", "release/plugins-4.50.0-p8"):
            code, out = self.run_main("--branch", target)
            self.assertEqual(1, code, out)
            self.assertIn("unbbayes.prs.mln: next 1.0.8, but it last shipped 1.0.9", out)
        # a plug-in that this release raises, to a number that another one has passed already
        self.commit({"modules/msbn/pom.xml": _pom("unbbayes.prs.msbn", "1.2.2")}, "plugins-v4.50.0-p1", "2026-12-17T15:00:00Z")
        self.commit({"modules/msbn/pom.xml": _pom("unbbayes.prs.msbn", "1.2.3")}, "plugins-v4.50.0-p2", "2026-12-17T16:00:00Z")
        code, out = self.run_main("--branch", "release/plugins-4.51.0-p1")
        self.assertEqual(1, code, out)
        self.assertIn("unbbayes.prs.msbn: next 1.2.2, but it last shipped 1.2.3", out)

    def test_a_mebn_patch_branch_checks_the_mebn_plugin_and_not_the_core(self):
        # MEBN 1.23.2 is cut from 1.23.1 (#3242): the core there is older than the newest one
        self.carry("1.23.0", core="4.49.0")
        code, out = self.run_main("--branch", "release/mebn-1.23.2")
        self.assertEqual(1, code, out)
        self.assertIn("unbbayes.prs.mebn: next 1.23.0", out)
        self.assertIn("a step back", out)
        self.assertNotIn("unbbayes: next", out)
        # neither is asked on MEBN Learning's branch (#3279); a product without a list gets the full check
        code, out = self.run_main("--branch", "release/mebn-learning-0.3.0")
        self.assertEqual(0, code, out)
        code, out = self.run_main("--branch", "release/newthing-1.0.0")
        self.assertEqual(1, code, out)
        self.assertIn("unbbayes: next 4.49.0", out)
        # one step up passes on the MEBN branch
        self.commit({cvs.VERSIONS: "unbbayes 4.49.0\nunbbayes.prs.mebn 1.23.2\n"}, None, "2026-12-16T13:00:00Z")
        code, out = self.run_main("--branch", "release/mebn-1.23.2")
        self.assertEqual(0, code, out)

    def test_a_number_that_was_wrong_before_only_warns(self):
        # #4110: MLN 1.0.9's release branch made the number on main a step back, and the whole merge queue stopped
        self.carry("1.23.0")
        base = cvs.git("rev-parse", "HEAD").strip()
        self.commit({"other.txt": "a change that has nothing to do with it"}, None, "2026-12-17T12:00:00Z")
        code, out = self.run_main("--branch", "main", "--base", base)
        self.assertEqual(0, code, out)
        self.assertIn("::warning file=tools/release/versions.txt::unbbayes.prs.mebn: next 1.23.0", out)
        self.assertIn("0 wrong, 1 wrong on the base already", out)
        self.assertEqual(1, self.run_main("--branch", "main")[0])  # the run on main itself, which has no base
        # who changes the number answers for it
        self.commit({cvs.VERSIONS: "unbbayes 4.51.0\nunbbayes.prs.mebn 1.22.9\n"}, None, "2026-12-18T12:00:00Z")
        self.assertEqual(1, self.run_main("--branch", "main", "--base", base)[0])

    def test_the_same_older_plugin_fails_anywhere_else(self):
        self.carry("1.23.0")
        for args in ((), ("--branch", "main"), ("--branch", "release/mebn-1.23.1"), ("--branch", "release/4.51.0-commit"),
                     ("--branch", "release/plugins-4.51.0-p1-commit")):
            code, out = self.run_main(*args)
            self.assertEqual(1, code, args)
            self.assertIn("a step back", out)

    def test_a_core_release_branch_may_not_name_a_version_nobody_released(self):
        self.carry("1.22.9")
        self.assertEqual(1, self.run_main("--branch", "release/4.51.0")[0])

    def test_the_core_itself_may_not_step_back(self):
        # 4.50.0 is tagged: its patch branch can't go back to 4.49.0, though a tag did release that number
        self.carry("1.23.1", core="4.49.0")
        self.commit({"pom.xml": _pom("unbbayes", "4.49.0")}, "learning-v1.15.0", "2026-12-17T12:00:00Z")
        for target in ("release/4.50.1", "main"):
            code, out = self.run_main("--branch", target)
            self.assertEqual(1, code, target)
            self.assertIn("unbbayes: next 4.49.0, but it last shipped 4.50.0", out)

    def test_a_patch_of_an_older_line_passes_when_a_newer_core_is_cut_or_tagged(self):
        # #3290: release/4.52.0 was cut while release/4.51.1 was open, and every pull request into 4.51.1 failed
        self.build_mebn()
        self.commit({"pom.xml": _pom("unbbayes", "4.51.0"), cvs.VERSIONS: "unbbayes 4.51.0\n"}, "v4.51.0", "2026-12-17T12:00:00Z")
        self.run_git("checkout", "-q", "-b", "release/4.52.0")
        self.commit({"pom.xml": _pom("unbbayes", "4.52.0"), cvs.VERSIONS: "unbbayes 4.52.0\n"}, None, "2026-12-18T12:00:00Z")
        self.run_git("checkout", "-q", "main")
        for tagged in (False, True):
            if tagged:
                self.run_git("tag", "-a", "v4.52.0", "-m", "v4.52.0", "release/4.52.0", date="2026-12-19T12:00:00Z")
            # before and after the version commit; then a skip, and a number nobody may take on this branch
            for core, code in (("4.51.0", 0), ("4.51.1", 0), ("4.51.2", 1), ("4.50.0", 1)):
                (self.repo / cvs.VERSIONS).write_text(f"unbbayes {core}\n")
                for target in ("release/4.51.1", "refs/tags/v4.51.1"):
                    got, out = self.run_main("--branch", target)
                    self.assertEqual(code, got, f"{core} on {target}, 4.52.0 tagged: {tagged}\n{out}")
            # main is where the newer core counts
            (self.repo / cvs.VERSIONS).write_text("unbbayes 4.51.1\n")
            self.assertEqual(1, self.run_main("--branch", "main")[0])

    def test_main_runs_on_the_repository(self):
        self.build_history()
        self.commit({cvs.VERSIONS: "unbbayes 4.49.0\nunbbayes.learning 1.16.0\nmontecarlo 1.2.3\n"}, None,
                    "2026-12-14T12:00:00Z")
        code, out = self.run_main()  # without GitHub's branch: on release/mcp-1.3.0 it narrows the check, and nothing is found (#2935)
        self.assertEqual(code, 1)  # Monte Carlo 1.1.3 -> 1.2.3 is the #2064 skip
        self.assertIn("::error file=tools/release/versions.txt::montecarlo: next 1.2.3", out)


if __name__ == "__main__":
    unittest.main()
