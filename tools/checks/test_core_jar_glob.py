"""Shell tools find the core jar in both layouts (#2332).

A release download (unbbayes-<version>.zip, as the v4.49.0 GitHub release ships it) holds unbbayes.jar; a Maven build
and the -dist ZIP of a build hold unbbayes-<version>.jar. Scripts that took only ``unbbayes-*.jar`` found no jar in a
release download (capture.sh, which the p2 kit's first-use run calls, did). This test finds every ``ls`` of the core jar
in tools/**/*.sh, and runs each such expression with bash against both layouts.
"""
import pathlib
import re
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
# $(ls "$VAR"/unbbayes...jar ... | head -1): the command substitution that picks the core jar of an install folder
EXPR = re.compile(r'\$\(ls\s+("\$(\w+)"/unbbayes[^|)]*)\|\s*head -1\)')


def core_jar_lookups():
    """(script, variable, ls arguments) for every core-jar lookup of the shell tools."""
    found = []
    for script in sorted((ROOT / "tools").rglob("*.sh")):
        for m in EXPR.finditer(script.read_text(encoding="utf-8", errors="replace")):
            if "unbbayes-*.jar" in m.group(1) or "unbbayes.jar" in m.group(1):
                found.append((script.relative_to(ROOT).as_posix(), m.group(2), m.group(1)))
    return found


def pick(var, args, jar_name):
    """What the expression picks in a folder that holds only ``jar_name``."""
    with tempfile.TemporaryDirectory() as home:
        (pathlib.Path(home) / jar_name).write_bytes(b"")
        script = '%s="$1"; ls %s | head -1' % (var, args)
        out = subprocess.run(["bash", "-c", script, "bash", home], capture_output=True, text=True)
        return pathlib.Path(out.stdout.strip()).name


class CoreJarGlobTest(unittest.TestCase):

    def test_the_known_lookups_are_found(self):
        scripts = {s for s, _, _ in core_jar_lookups()}
        for s in ("tools/docs-screenshots/capture.sh", "tools/plugin-check/check-plugins.sh",
                  "tools/plugin-check/run-api-tutorials.sh"):
            self.assertIn(s, scripts)

    def test_release_download_layout(self):
        for script, var, args in core_jar_lookups():
            with self.subTest(script=script):
                self.assertEqual("unbbayes.jar", pick(var, args, "unbbayes.jar"),
                                 "%s finds no core jar in a release download (unbbayes.jar)" % script)

    def test_build_layout(self):
        for script, var, args in core_jar_lookups():
            with self.subTest(script=script):
                self.assertEqual("unbbayes-4.50.0-SNAPSHOT.jar", pick(var, args, "unbbayes-4.50.0-SNAPSHOT.jar"),
                                 "%s finds no core jar in a build (unbbayes-<version>.jar)" % script)


if __name__ == "__main__":
    unittest.main()
