"""The Build's test steps run under the class-timeout agent (UnBBayes#2611)."""
import pathlib
import re
import unittest

BUILD = pathlib.Path(__file__).resolve().parents[2] / ".github" / "workflows" / "build.yml"
AGENT = ("-javaagent:${{ github.workspace }}/tools/ci/class-timeout-agent/target/class-timeout-agent.jar"
         "=budgets=${{ github.workspace }}/tools/ci/class-timeouts.properties")


class ClassTimeoutWiringTest(unittest.TestCase):

    def steps(self):
        """The steps of build.yml, then those of the workflow for the released core, which it calls (#1438)."""
        return [step for name in ("build.yml", "modules-released-core.yml")
                for step in re.split(r"\n      - name: ", (BUILD.parent / name).read_text(encoding="utf-8"))]

    def test_the_four_test_steps_load_the_agent_with_the_budget_file(self):
        """Without the agent a hanging class holds its job until the job's own timeout."""
        # several jobs have a step called "Test" (newer-java's are not wired), so go by the steps that load the agent
        loading = [s.split("\n", 1)[0] for s in self.steps() if "JAVA_TOOL_OPTIONS: " + AGENT in s]
        self.assertEqual(["Test", "Test headless", "Test the shard's modules",
                          "Test the modules on the released core"], loading)

    def test_the_agent_is_built_right_before_each_step_that_loads_it(self):
        """A step that names a jar nobody built would fail every test JVM at start."""
        steps = self.steps()
        names = [s.split("\n", 1)[0] for s in steps]
        loads = [i for i, s in enumerate(steps) if AGENT in s]
        self.assertEqual(4, len(loads))
        for i in loads:
            self.assertEqual("Build the class-timeout agent", names[i - 1], names[i])
            self.assertIn("run: tools/ci/class-timeout-agent/build.sh", steps[i - 1])
            # starting Maven for one small jar cost 6 to 9 s in each of 11 jobs (#2687); the wall-time rule (#1508)
            self.assertNotIn("mvn", steps[i - 1].split("run:", 1)[1], "the agent is built without Maven")

    def test_the_build_script_uses_javac_and_jar_and_keeps_the_agent_loadable_on_java_8(self):
        script = (BUILD.parents[2] / "tools" / "ci" / "class-timeout-agent" / "build.sh").read_text(encoding="utf-8")
        commands = [line for line in script.splitlines() if line and not line.startswith("#")]
        self.assertFalse([line for line in commands if "mvn" in line])
        self.assertTrue([line for line in commands if line.startswith("javac ") and "--release 8" in line])
        self.assertIn("Premain-Class: unbbayes.ci.timeout.Agent", script)
        self.assertIn("target/class-timeout-agent.jar", script)

    def test_the_budget_file_and_the_agent_exist(self):
        root = BUILD.parents[2]
        self.assertTrue((root / "tools" / "ci" / "class-timeouts.properties").is_file())
        self.assertTrue((root / "tools" / "ci" / "class-timeout-agent" / "pom.xml").is_file())


if __name__ == "__main__":
    unittest.main()
