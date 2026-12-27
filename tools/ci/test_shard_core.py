"""Which core the module shards test on (UnBBayes#2684, #3186): the rules, the Maven argument, the check and the wiring."""
import contextlib
import io
import pathlib
import re
import subprocess
import tempfile
import unittest

import shard_core
from shard_core import OWN, PINNED, choose

ROOT = pathlib.Path(__file__).resolve().parents[2]
BUILD = ROOT / ".github" / "workflows" / "build.yml"
MAIN = "refs/heads/main"


class ChooseTest(unittest.TestCase):

    def choice(self, *args):
        return choose(*args)[0]

    def test_a_pull_request_that_changes_a_module_keeps_the_pinned_core(self):
        for files in (["modules/unbbayes.prs.mebn/src/main/java/A.java"], ["modules/pom.xml"], ["src/A.java", "modules/x/README.md"]):
            self.assertEqual(PINNED, self.choice("pull_request", "refs/pull/1/merge", "main", files), files)

    def test_any_other_pull_request_uses_the_branch_core(self):
        for files in (["src/main/java/A.java"], ["docs/a.md"], ["tools/ci/shard_core.py"], ["web/modules/a.ts"]):
            self.assertEqual(OWN, self.choice("pull_request", "refs/pull/1/merge", "main", files), files)

    def test_the_merge_queue_uses_the_branch_core_whatever_changed(self):
        self.assertEqual(OWN, self.choice("merge_group", "refs/heads/gh-readonly-queue/main/pr-1", MAIN, ["modules/a/pom.xml"]))
        self.assertEqual(OWN, self.choice("merge_group", "refs/heads/gh-readonly-queue/main/pr-1", MAIN, None))

    def test_main_nightly_releases_and_tags_keep_the_pinned_core(self):
        for event, ref in (("push", MAIN), ("schedule", MAIN), ("push", "refs/heads/release/4.51.0"), ("push", "refs/tags/v4.51.0"),
                           ("workflow_dispatch", MAIN), ("", "")):
            self.assertEqual(PINNED, self.choice(event, ref, "", ["src/A.java"]), event + ref)

    def test_a_release_branch_as_the_base_keeps_the_pinned_core(self):
        self.assertEqual(PINNED, self.choice("pull_request", "refs/pull/1/merge", "release/4.51.0", ["src/A.java"]))
        self.assertEqual(PINNED, self.choice("merge_group", "refs/heads/gh-readonly-queue/x", "refs/heads/release/4.51.0", None))

    def test_what_is_not_known_keeps_the_pinned_core(self):
        self.assertEqual(PINNED, self.choice("pull_request", "refs/pull/1/merge", "main", None))
        self.assertEqual(PINNED, self.choice("pull_request", "refs/pull/1/merge", "main", []))
        self.assertEqual(PINNED, self.choice("pull_request", "refs/pull/1/merge", "", ["src/A.java"]))


class DiffTest(unittest.TestCase):

    def test_a_file_moved_out_of_modules_counts_and_an_unreadable_diff_is_none(self):
        with tempfile.TemporaryDirectory() as d:
            def git(*args):
                subprocess.run(["git", "-C", d, "-c", "user.name=t", "-c", "user.email=t@example.org", "-c", "commit.gpgsign=false"]
                               + list(args), check=True, capture_output=True)
            git("init", "-q")
            (pathlib.Path(d) / "modules").mkdir()
            (pathlib.Path(d) / "modules" / "a.txt").write_text("the same text\n" * 20)
            git("add", "-A")
            git("commit", "-q", "-m", "one")
            git("mv", "modules/a.txt", "b.txt")
            git("commit", "-q", "-m", "two")
            self.assertEqual({"modules/a.txt", "b.txt"}, set(shard_core.changed_files(d, "HEAD^1", "HEAD")))
            self.assertIsNone(shard_core.changed_files(d, "HEAD^7", "HEAD"))


POM = """<project xmlns="http://maven.apache.org/POM/4.0.0"><version>1</version><properties>
<unbbayes.core.release>4.49.0</unbbayes.core.release></properties><dependencies><dependency><groupId>org.unbbayes</groupId>
<artifactId>unbbayes</artifactId><version>%s</version></dependency></dependencies></project>"""
REPORT = '<testsuite name="org.example.ATest" failures="0" errors="0"><properties><property name="surefire.test.class.path" value="%s"/></properties></testsuite>'
JAR = "/home/runner/.m2/repository/org/unbbayes/unbbayes/%s/unbbayes-%s.jar"


class CheckTest(unittest.TestCase):

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = pathlib.Path(folder.name)
        (self.root / "pom.xml").write_text("<project><version>4.51.0-SNAPSHOT</version></project>")

    def module(self, name, pom, *classpaths):
        reports = self.root / "modules" / name / "target" / "surefire-reports"
        reports.mkdir(parents=True)
        (self.root / "modules" / name / "pom.xml").write_text(pom)
        for i, cp in enumerate(classpaths):
            (reports / ("TEST-%d.xml" % i)).write_text(REPORT % cp)

    def test_the_argument_names_the_root_version_only_for_the_branch_core(self):
        self.assertEqual("-Dunbbayes.core.release=4.51.0-SNAPSHOT", shard_core.maven_args(self.root, OWN))
        self.assertEqual("", shard_core.maven_args(self.root, PINNED))
        self.assertEqual("", shard_core.maven_args(self.root, ""))

    def test_the_check_wants_the_chosen_core(self):
        old = "/x/classes:" + JAR % ("4.49.0", "4.49.0") + ":" + (JAR % ("4.51.0-SNAPSHOT", "4.51.0-SNAPSHOT")).replace(".jar", "-tests.jar")
        self.module("a", POM % "${unbbayes.core.release}", old, old)
        self.assertEqual((["a: tested on core 4.49.0"], True), shard_core.check(self.root, "", ["a"]))
        lines, ok = shard_core.check(self.root, OWN, ["a"])
        self.assertFalse(ok)
        self.assertIn("expected the tests to run on core 4.51.0-SNAPSHOT, found 4.49.0", lines[0])

    def test_mixed_or_missing_cores_fail(self):
        self.module("mixed", POM % "${unbbayes.core.release}", JAR % ("4.49.0", "4.49.0"), JAR % ("4.50.0", "4.50.0"))
        self.module("none", POM % "${unbbayes.core.release}", "/x/classes")
        self.assertFalse(shard_core.check(self.root, PINNED, ["mixed"])[1])
        self.assertFalse(shard_core.check(self.root, PINNED, ["none"])[1])

    def test_modules_that_are_not_pinned_or_ran_no_test_are_no_failure(self):
        self.module("free", POM % "4.51.0-SNAPSHOT", "/x/classes")
        self.module("quiet", POM % "${unbbayes.core.release}")
        self.assertEqual((["quiet: no test ran"], True), shard_core.check(self.root, PINNED, ["free", "quiet"]))
        lines, ok = shard_core.check(self.root, OWN, ["free", "quiet"])
        self.assertTrue(ok)
        self.assertEqual(["quiet: no test ran (if it did not compile, that was on core 4.51.0-SNAPSHOT, not on its pinned 4.49.0)"], lines)

    def fail(self, name, report, kind):
        path = self.root / "modules" / name / "target" / "surefire-reports" / ("TEST-%d.xml" % report)
        path.write_text(path.read_text().replace(kind + '="0"', kind + '="2"'))

    def test_a_failure_on_the_branch_core_names_both_cores_and_the_classes(self):
        for kind in ("failures", "errors"):
            with self.subTest(kind):
                name = "red-" + kind
                self.module(name, POM % "${unbbayes.core.release}", JAR % ("4.51.0-SNAPSHOT", "4.51.0-SNAPSHOT"))
                self.fail(name, 0, kind)
                lines, ok = shard_core.check(self.root, OWN, [name])
                self.assertTrue(ok, "the test step is the one that fails")
                self.assertEqual(2, len(lines))
                for part in ("::error title=" + name, "ATest failed on core 4.51.0-SNAPSHOT", "not on core 4.49.0", "-pl " + name,
                             "-Dtest=ATest "):
                    self.assertIn(part, lines[1])
                self.assertNotIn("\n", lines[1], "an annotation is one line")

    def test_a_failure_on_the_pinned_core_or_a_green_module_needs_no_explanation(self):
        self.module("red", POM % "${unbbayes.core.release}", JAR % ("4.49.0", "4.49.0"))
        self.fail("red", 0, "failures")
        self.assertEqual((["red: tested on core 4.49.0"], True), shard_core.check(self.root, PINNED, ["red"]))
        self.module("green", POM % "${unbbayes.core.release}", JAR % ("4.51.0-SNAPSHOT", "4.51.0-SNAPSHOT"))
        self.assertEqual((["green: tested on core 4.51.0-SNAPSHOT"], True), shard_core.check(self.root, OWN, ["green"]))

    def test_the_command_fails_when_the_check_does(self):
        self.module("a", POM % "${unbbayes.core.release}", JAR % ("4.49.0", "4.49.0"))
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(1, shard_core.main(["--root", str(self.root), "check", OWN, "a"]))
            self.assertEqual(0, shard_core.main(["--root", str(self.root), "check", PINNED, "a"]))


class RepositoryTest(unittest.TestCase):

    def test_the_real_poms_are_read(self):
        self.assertRegex(shard_core.own_version(ROOT), r"^\d+\.\d+\.\d+(-SNAPSHOT)?$")
        self.assertRegex(shard_core.pinned_version(ROOT / "modules" / "unbbayes.prs.mebn" / "pom.xml"), r"^\d+\.\d+\.\d+(-SNAPSHOT)?$")

    def test_both_shards_use_the_choice_and_check_it(self):
        yml = BUILD.read_text(encoding="utf-8")
        steps = re.split(r"\n      - name: ", yml)
        tests = [s for s in steps if s.startswith("Test the shard's modules\n")]
        checks = [s for s in steps if s.startswith("Check which core the tests ran on\n")
                  and "shard_core.py" in s]  # not the nightly job's, which own_core.py checks
        picks = [s for s in steps if s.startswith("Pick the shard's modules\n")]
        self.assertEqual([2, 2, 2], [len(tests), len(checks), len(picks)], "the hosted and the Mac shard")
        for pick, test, check in zip(picks, tests, checks):
            self.assertIn('shard_core.py args "$CORE"', pick)
            self.assertIn("CORE_ARGS: ${{ steps.pick.outputs.core }}", test)
            commands = [line for line in test.splitlines() if " mvn " in line]
            self.assertTrue(commands)
            for command in commands:
                self.assertIn(" $CORE_ARGS ", command, "every test command runs on the chosen core")
            self.assertIn('shard_core.py check "$CORE"', check)
            self.assertIn("\n        shell: bash", check, "GitHub's default shell has no pipefail: tee would hide a failure")
            for step in (pick, check):
                self.assertIn("CORE: ${{ needs.select.outputs.core }}", step)
        self.assertNotIn("-D" + shard_core.PROPERTY, yml, "the version is read from the root pom, never typed in")


if __name__ == "__main__":
    unittest.main()
