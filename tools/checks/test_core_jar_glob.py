"""Shell tools find the core jar in both layouts, and stop loudly when there is none (#2332, #2339).

A release download (unbbayes-<version>.zip, as the v4.49.0 GitHub release ships it) holds unbbayes.jar; a Maven build
and the -dist ZIP of a build hold unbbayes-<version>.jar. The tools that need the core jar (capture.sh,
check-plugins.sh, run-api-tutorials.sh) each define ``core_jar`` and call it on a line of its own,
``<var>="$(core_jar "$<dir>")" || exit 1``. They run under ``set -eo pipefail``, where an ``ls`` of a missing name
stops the script (exit 2, the first try at #2332), so this test runs each script's own function and call line under
those options, in a folder of each layout, and in an empty one, where the call must fail with "no core jar in <dir>".
"""
import pathlib
import re
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SCRIPTS = ("tools/docs-screenshots/capture.sh", "tools/plugin-check/check-plugins.sh",
           "tools/plugin-check/run-api-tutorials.sh")
FUNCTION = re.compile(r"^core_jar\(\) \{\n.*?^\}\n", re.S | re.M)
CALL = re.compile(r'^\s*(\w+)="\$\(core_jar "\$(\w+)"\)" \|\| exit 1$', re.M)
# an ls that names unbbayes.jar, which a build does not have: under set -eo pipefail it stopped the scripts (exit 2).
# (capture.sh's ls -t target/unbbayes-*.jar, after its own mvn package, lists files that exist.)
LS_LOOKUP = re.compile(r'\$\(ls\s+[^)]*unbbayes\.jar')


def lookup(script):
    """(function text, result variable, folder variable) of a script's core-jar lookup."""
    text = (ROOT / script).read_text(encoding="utf-8")
    function = FUNCTION.search(text)
    call = CALL.search(text)
    return (function.group(0) if function else None, call.group(1) if call else None,
            call.group(2) if call else None)


def run(script, jar_names):
    """Run the script's lookup under set -eo pipefail in a folder holding ``jar_names``: (exit code, out, err)."""
    function, var, folder = lookup(script)
    with tempfile.TemporaryDirectory() as home:
        for name in jar_names:
            (pathlib.Path(home) / name).write_bytes(b"")
        body = 'set -eo pipefail\n%s\n%s="$1"\n%s="$(core_jar "$%s")" || exit 1\necho "$%s"\n' % (
            function, folder, var, folder, var)
        done = subprocess.run(["bash", "-c", body, "bash", home], capture_output=True, text=True)
        return done.returncode, pathlib.Path(done.stdout.strip()).name, done.stderr


class CoreJarLookupTest(unittest.TestCase):

    def test_every_script_has_the_function_and_a_failing_call(self):
        for script in SCRIPTS:
            with self.subTest(script=script):
                function, var, folder = lookup(script)
                self.assertIsNotNone(function, "core_jar() in " + script)
                self.assertIsNotNone(var, '<var>="$(core_jar "$<dir>")" || exit 1 in ' + script)

    def test_release_download_layout(self):
        for script in SCRIPTS:
            with self.subTest(script=script):
                self.assertEqual((0, "unbbayes.jar"), run(script, ["unbbayes.jar"])[:2])

    def test_build_layout(self):
        for script in SCRIPTS:
            with self.subTest(script=script):
                self.assertEqual((0, "unbbayes-4.50.0-SNAPSHOT.jar"),
                                 run(script, ["unbbayes-4.50.0-SNAPSHOT.jar"])[:2])

    def test_no_core_jar_stops_with_a_message(self):
        for script in SCRIPTS:
            with self.subTest(script=script):
                code, out, err = run(script, [])
                self.assertEqual(1, code, script)
                self.assertEqual("", out, script)
                self.assertIn("no core jar in ", err, script)

    def test_no_ls_lookup_of_the_core_jar_is_left(self):
        for script in sorted((ROOT / "tools").rglob("*.sh")):
            with self.subTest(script=script.relative_to(ROOT).as_posix()):
                self.assertIsNone(LS_LOOKUP.search(script.read_text(encoding="utf-8", errors="replace")),
                                  "use core_jar, not ls: under set -eo pipefail an ls of a missing name stops the script")


if __name__ == "__main__":
    unittest.main()
