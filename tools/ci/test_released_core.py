"""The test of MEBN and the Protégé module on the released core (UnBBayes#1438): the script, its wiring, and the core in the POMs."""
import contextlib
import io
import pathlib
import re
import tempfile
import unittest

import released_core

ROOT = pathlib.Path(__file__).resolve().parents[2]
BUILD = ROOT / ".github" / "workflows" / "build.yml"
MEBN, PROTEGE = released_core.MODULES
POM = "<project><properties><unbbayes.core.release>%s</unbbayes.core.release></properties></project>"
REPORT = '<testsuite><properties><property name="surefire.test.class.path" value="%s"/></properties></testsuite>'


def jar(version, suffix=""):
    return "/home/runner/.m2/repository/org/unbbayes/unbbayes/%s/unbbayes-%s%s.jar" % (version, version, suffix)


class CheckTest(unittest.TestCase):

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = pathlib.Path(folder.name)

    def module(self, name, version, *classpaths):
        reports = self.root / "modules" / name / "target" / "surefire-reports"
        reports.mkdir(parents=True)
        (self.root / "modules" / name / "pom.xml").write_text(POM % version)
        for i, cp in enumerate(classpaths):
            (reports / ("TEST-%d.xml" % i)).write_text(REPORT % cp)

    def run_main(self, command):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            status = released_core.main(["--root", str(self.root), command])
        return status, out.getvalue().strip()

    def test_the_released_core_passes(self):
        cp = "/x/classes:" + jar("4.53.0") + ":" + jar("4.55.0-SNAPSHOT", "-tests")
        self.module(MEBN, "4.53.0", cp, cp)
        self.module(PROTEGE, "4.53.0", cp)
        self.assertEqual((0, "-Dunbbayes.core.version=4.53.0"), self.run_main("args"))
        self.assertEqual((0, "%s: tested on core 4.53.0\n%s: tested on core 4.53.0" % (MEBN, PROTEGE)), self.run_main("check"))

    def test_main_s_core_two_cores_or_no_test_fail(self):
        for classpaths, found in (((jar("4.55.0-SNAPSHOT"),), "4.55.0-SNAPSHOT"), ((jar("4.53.0"), jar("4.52.0")), "4.52.0, 4.53.0"),
                                  (("/x/classes",), "no core jar on their class path"), ((), "no test")):
            with self.subTest(found), tempfile.TemporaryDirectory() as folder:
                self.root = pathlib.Path(folder)
                self.module(MEBN, "4.53.0", *classpaths)
                self.module(PROTEGE, "4.53.0", jar("4.53.0"))
                status, out = self.run_main("check")
                self.assertEqual(1, status)
                self.assertIn("::error::%s: expected the tests to run on core 4.53.0, found %s\n" % (MEBN, found), out)

    def test_both_modules_need_the_same_released_core(self):
        for other in ("4.52.0", "5.0.0-SNAPSHOT"):
            with self.subTest(other), tempfile.TemporaryDirectory() as folder:
                self.root = pathlib.Path(folder)
                self.module(MEBN, other)
                self.module(PROTEGE, "4.53.0" if other == "4.52.0" else other)
                self.assertRaises(ValueError, released_core.released_core, self.root)


class PomTest(unittest.TestCase):
    """A module that names a released core is built on main's own, and on the released one only in the ``release`` profile."""

    def test_the_real_poms(self):
        core = re.search(r"<artifactId>unbbayes</artifactId>.*?<version>(.*?)</version>", (ROOT / "pom.xml").read_text("utf-8"), re.S).group(1)
        found = []
        for pom in sorted((ROOT / "modules").glob("*/pom.xml")):
            text = re.sub(r"<!--.*?-->", "", pom.read_text("latin-1"), flags=re.S)
            if "<unbbayes.core.release>" not in text:
                continue
            found.append(pom.parent.name)
            with self.subTest(pom.parent.name):
                self.assertEqual([core, "${unbbayes.core.release}"], re.findall(r"<unbbayes\.core\.version>(.*?)</unbbayes\.core\.version>", text))
                self.assertIn("<unbbayes.core.version>${", text.split("<id>release</id>", 1)[1].split("</properties>", 1)[0])
                self.assertNotIn("<version>${unbbayes.core.release}</version>", text)
        self.assertEqual(12, len(found), found)
        self.assertLessEqual(set(released_core.MODULES), set(found))


class WiringTest(unittest.TestCase):

    def setUp(self):
        self.yml = BUILD.read_text(encoding="utf-8")
        self.job = (BUILD.parent / "modules-released-core.yml").read_text(encoding="utf-8")

    def job_text(self, name):
        return re.split(r"\n  (?=\S)", self.yml.split("\n  %s:\n" % name, 1)[1], maxsplit=1)[0]

    def test_the_job_runs_at_night_and_on_a_release_branch_of_mebn(self):
        """No other job of the branch tests on the core that MEBN ships with."""
        self.assertTrue(self.job_text("modules-released-core").startswith("    if: github.event_name == 'schedule' || startsWith(github.ref, "
                        "'refs/heads/release/mebn-1.')\n    uses: ./.github/workflows/modules-released-core.yml\n"))
        self.assertIn("      - 'release/**'\n", self.yml.split("\njobs:\n", 1)[0], "a push to the branch starts the Build")

    def test_it_can_be_started_by_hand(self):
        """On the release branch, for the technical go at the tagged commit."""
        self.assertIn("\non:\n  workflow_call:\n  workflow_dispatch:\n\npermissions:\n  contents: read\n", self.job)

    def test_the_job_builds_and_tests_the_modules_on_the_released_core(self):
        runs = [line for line in self.job.splitlines() if "mvn " in line and "modules/pom.xml" in line]
        self.assertEqual(2, len(runs), "build and test")
        for run in runs:
            self.assertIn("-pl '${{ steps.pick.outputs.modules }}'", run)
            self.assertIn(" '${{ steps.pick.outputs.args }}' ", run)
        self.assertNotIn("-Dunbbayes.core", self.yml + self.job, "every other job builds on main's core, and the version is read from the POMs")

    def test_the_core_really_used_is_checked(self):
        step = self.job.split("- name: Check which core the tests ran on\n", 1)[1].split("\n      - ", 1)[0]
        self.assertIn("shell: bash", step, "GitHub's default shell has no pipefail: tee would hide a failure")
        self.assertIn("released_core.py check", step)

    def test_a_failure_opens_the_nightly_issue(self):
        self.assertRegex(self.job_text("nightly-report"), r"needs: \[.*\bmodules-released-core\b.*\]")


if __name__ == "__main__":
    unittest.main()
