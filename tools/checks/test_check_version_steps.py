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
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "tools" / "release"))
import check_version_steps as cvs  # noqa: E402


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

    def run_main(self, *args):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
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
            code, out = self.run_main("--target", target)
            self.assertEqual(0, code, out)
            self.assertIn("note: unbbayes.prs.mebn: this core release carries 1.23.0; 1.23.1 is newer", out)

    def test_the_same_older_plugin_fails_anywhere_else(self):
        self.carry("1.23.0")
        for args in ((), ("--target", "main"), ("--target", "release/mebn-1.23.1"), ("--target", "release/4.51.0-commit")):
            code, out = self.run_main(*args)
            self.assertEqual(1, code, args)
            self.assertIn("a step back", out)

    def test_a_core_release_branch_may_not_name_a_version_nobody_released(self):
        self.carry("1.22.9")
        self.assertEqual(1, self.run_main("--target", "release/4.51.0")[0])

    def test_the_core_itself_may_not_step_back(self):
        # 4.50.0 is tagged: its patch branch can't go back to 4.49.0, though a tag did release that number
        self.carry("1.23.1", core="4.49.0")
        self.commit({"pom.xml": _pom("unbbayes", "4.49.0")}, "learning-v1.15.0", "2026-12-17T12:00:00Z")
        for target in ("release/4.50.1", "main"):
            code, out = self.run_main("--target", target)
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
                    got, out = self.run_main("--target", target)
                    self.assertEqual(code, got, f"{core} on {target}, 4.52.0 tagged: {tagged}\n{out}")
            # main is where the newer core counts
            (self.repo / cvs.VERSIONS).write_text("unbbayes 4.51.1\n")
            self.assertEqual(1, self.run_main("--target", "main")[0])

    def test_main_runs_on_the_repository(self):
        self.build_history()
        self.commit({cvs.VERSIONS: "unbbayes 4.49.0\nunbbayes.learning 1.16.0\nmontecarlo 1.2.3\n"}, None,
                    "2026-12-14T12:00:00Z")
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            code = cvs.main()
        self.assertEqual(code, 1)  # Monte Carlo 1.1.3 -> 1.2.3 is the #2064 skip
        self.assertIn("::error file=tools/release/versions.txt::montecarlo: next 1.2.3", out.getvalue())


if __name__ == "__main__":
    unittest.main()
