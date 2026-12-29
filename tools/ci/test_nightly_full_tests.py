"""The nightly slow profile reaches the module shards (UnBBayes#2786) and the core's tests (#3624).

TwoPassSamplerTest's draw-by-draw comparison runs only with ``-Dunbbayes.test.full=true`` (a JUnit ``Assume``: skipped,
not failed, without it). The Build passes that flag on the nightly (``schedule``) run of both "Test the shard's modules"
steps, the hosted one and the Mac one, and to the core's tests in the job `build`. If a later edit dropped it, the comparison would run nowhere and nothing would
fail, so this pins it.
"""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
BUILD = ROOT / ".github" / "workflows" / "build.yml"
TEST = ROOT / "modules" / "unbbayes.learning.mebn" / "src" / "test" / "java" / "unbbayes" / "learning" / "mebn" / "sample" / "TwoPassSamplerTest.java"
FLAG = "-Dunbbayes.test.full=true"
NIGHTLY = "NIGHTLY_ARGS: ${{ github.event_name == 'schedule' && '" + FLAG + "' || '' }}"


class NightlyFullTestsTest(unittest.TestCase):

    def shard_steps(self):
        steps = re.split(r"\n      - name: ", BUILD.read_text(encoding="utf-8"))
        return [s for s in steps if s.split("\n", 1)[0] == "Test the shard's modules"]

    def test_both_shard_steps_pass_the_flag_on_the_nightly_run_only(self):
        steps = self.shard_steps()
        self.assertEqual(2, len(steps), "the hosted and the Mac shard step")
        for step in steps:
            self.assertIn(NIGHTLY, step)
            commands = [line for line in step.split("\n") if "mvn -B -fae" in line]
            # the hosted step has a third: the module that is tested beside the others (#3628)
            self.assertEqual(3 if "$BESIDE" in step else 2, len(commands), "with the shard's -Dtest, and without it")
            for run in commands:
                self.assertIn("$NIGHTLY_ARGS test", run, "the flag must reach Maven, before the goal")

    def test_the_core_s_tests_get_the_flag_at_night_too(self):
        job = BUILD.read_text(encoding="utf-8").split("\n  build:\n", 1)[1]
        step = job.split("\n      - name: Test\n", 1)[1].split("\n      - name: ", 1)[0]
        self.assertIn(NIGHTLY, step)
        self.assertIn("        run: xvfb-run -a mvn -B $NIGHTLY_ARGS test\n", step)

    def test_the_flag_is_the_property_the_test_reads(self):
        """A renamed property on either side would turn the nightly comparison off silently."""
        java = TEST.read_text(encoding="utf-8")
        match = re.search(r'static final String FULL = "([^"]+)";', java)
        self.assertIsNotNone(match)
        self.assertEqual(FLAG, "-D" + match.group(1) + "=true")
        self.assertIn("Assume.assumeTrue(", java)
        self.assertIn("Boolean.getBoolean(FULL)", java)

    def test_the_nightly_runs_the_shard_that_holds_the_module(self):
        """modules-shard.py puts unbbayes.learning.mebn in the learning-mebn shard, which every full run includes."""
        shards = (ROOT / "tools" / "ci" / "modules-shard.py").read_text(encoding="utf-8")
        self.assertIn("'learning-mebn': ['unbbayes.learning.mebn']", shards)
        self.assertIn('"learning-mebn"', BUILD.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
