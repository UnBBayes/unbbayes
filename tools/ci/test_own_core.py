"""The nightly test of the pinned modules on main's own core (UnBBayes#3046): the script and its wiring."""
import contextlib
import io
import pathlib
import re
import tempfile
import unittest

import own_core

ROOT = pathlib.Path(__file__).resolve().parents[2]
BUILD = ROOT / ".github" / "workflows" / "build.yml"
POM = """<project xmlns="http://maven.apache.org/POM/4.0.0"><version>1</version><properties>
<unbbayes.core.release>4.49.0</unbbayes.core.release></properties><dependencies><dependency><groupId>org.unbbayes</groupId>
<artifactId>unbbayes</artifactId><version>%s</version></dependency></dependencies></project>"""
REPORT = '<testsuite><properties><property name="surefire.test.class.path" value="%s"/></properties></testsuite>'
PINNED = "${unbbayes.core.release}"


def jar(version, suffix=""):
    return "/home/runner/.m2/repository/org/unbbayes/unbbayes/%s/unbbayes-%s%s.jar" % (version, version, suffix)


class CheckTest(unittest.TestCase):

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = pathlib.Path(folder.name)
        (self.root / "pom.xml").write_text("<project><version>4.51.0-SNAPSHOT</version></project>")

    def modules(self, **modules):
        """``name=(core version in the POM, class path of a report, ...)``"""
        (self.root / "modules").mkdir()
        listed = "".join("<module>%s</module>" % name for name in modules)
        (self.root / "modules" / "pom.xml").write_text("<project><modules>%s<!-- <module>gone</module> --></modules></project>" % listed)
        for name, (version, *classpaths) in modules.items():
            reports = self.root / "modules" / name / "target" / "surefire-reports"
            reports.mkdir(parents=True)
            (self.root / "modules" / name / "pom.xml").write_text(POM % version)
            for i, cp in enumerate(classpaths):
                (reports / ("TEST-%d.xml" % i)).write_text(REPORT % cp)

    def run_main(self, command):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            status = own_core.main(["--root", str(self.root), command])
        return status, out.getvalue().strip()

    def test_only_pinned_modules_are_listed_and_the_version_is_the_root_pom_s(self):
        self.modules(a=(PINNED,), free=("4.51.0-SNAPSHOT",), b=(PINNED,))
        self.assertEqual((0, "a,b"), self.run_main("modules"))
        self.assertEqual((0, "-Dunbbayes.core.release=4.51.0-SNAPSHOT"), self.run_main("args"))

    def test_main_s_own_core_passes(self):
        cp = "/x/classes:" + jar("4.51.0-SNAPSHOT") + ":" + jar("4.49.0", "-tests")
        self.modules(a=(PINNED, cp, cp), quiet=(PINNED,), free=("4.49.0", jar("4.49.0")))
        self.assertEqual((0, "a: tested on core 4.51.0-SNAPSHOT\nquiet: no test ran"), self.run_main("check"))

    def test_the_pinned_core_fails(self):
        self.modules(a=(PINNED, jar("4.49.0")))
        status, out = self.run_main("check")
        self.assertEqual(1, status)
        self.assertIn("expected the tests to run on core 4.51.0-SNAPSHOT, found 4.49.0", out)

    def test_two_cores_or_none_on_the_class_path_fail(self):
        self.modules(mixed=(PINNED, jar("4.51.0-SNAPSHOT"), jar("4.49.0")), none=(PINNED, "/x/classes"))
        lines, ok = own_core.check(self.root)
        self.assertFalse(ok)
        self.assertEqual(2, sum(line.startswith("::error::") for line in lines))

    def test_a_run_without_any_test_fails(self):
        self.modules(quiet=(PINNED,))
        self.assertEqual(1, self.run_main("check")[0])


class WiringTest(unittest.TestCase):

    def setUp(self):
        self.yml = BUILD.read_text(encoding="utf-8")
        self.job = self.job_text("modules-own-core")

    def job_text(self, name):
        return re.split(r"\n  (?=\S)", self.yml.split("\n  %s:\n" % name, 1)[1], maxsplit=1)[0]

    def test_the_real_poms(self):
        modules = own_core.pinned_modules(ROOT)
        self.assertIn("unbbayes.prs.mebn", modules)
        self.assertIn("unbbayes.gui.mebn.ontology.protege", modules)
        self.assertNotIn("unbbayes.learning", modules, "it already tests on main's core; the property is for its release")
        self.assertRegex(own_core.own_version(ROOT), r"^\d+\.\d+\.\d+(-SNAPSHOT)?$")

    def test_the_job_runs_at_night_only(self):
        self.assertIn("    if: github.event_name == 'schedule'\n", self.job)

    def test_the_job_tests_the_listed_modules_on_the_root_version(self):
        runs = [line for line in self.job.splitlines() if "mvn " in line and "modules/pom.xml" in line]
        self.assertEqual(2, len(runs), "build and test")
        for run in runs:
            self.assertIn("-pl '${{ steps.pick.outputs.modules }}'", run)
            self.assertIn(" '${{ steps.pick.outputs.args }}' ", run)
        self.assertNotIn("-D" + own_core.PROPERTY, self.yml, "the version is read from the root pom, never typed in")

    def test_the_core_really_used_is_checked(self):
        step = self.job.split("- name: Check which core the tests ran on\n", 1)[1].split("\n      - ", 1)[0]
        self.assertIn("shell: bash", step, "GitHub's default shell has no pipefail: tee would hide a failure")
        self.assertIn("own_core.py check", step)

    def test_a_failure_opens_the_nightly_issue(self):
        self.assertRegex(self.job_text("nightly-report"), r"needs: \[.*\bmodules-own-core\b.*\]")

    def test_mysql_is_the_shard_s_image(self):
        images = re.findall(r"mysql:\S+@sha256:[0-9a-f]{64}", self.yml)
        self.assertEqual(2, len(images))
        self.assertEqual(1, len(set(images)), "update both digests together")


if __name__ == "__main__":
    unittest.main()
