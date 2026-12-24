"""The files of a published mebn-learning release are never replaced (#3252).

Run: python3 tools/ci/test_mebn_learning_release_files.py

The plug-in's Install takes the program and its Java part from the release and checks them against the fingerprints it was
built with. So the publish step of .github/workflows/mebn-learning-bridge.yml may replace the files of a draft only. The test
runs the step's own script with a gh that writes down what it is asked.
"""
import os
import re
import subprocess
import tempfile
import textwrap
import unittest
from pathlib import Path

WORKFLOW = Path(__file__).resolve().parents[2] / ".github" / "workflows" / "mebn-learning-bridge.yml"
GH = """#!/bin/sh
echo "$@" >> "$LOG"
if [ "$2" = view ]; then [ -n "$DRAFT" ] || exit 1; echo "$DRAFT"; fi
"""


def publish_script(text):
    """The script of the only step that writes to a release, without the workflow's indentation (no YAML library in CI's python)."""
    scripts = [s for s in re.findall(r"^        run: \|\n((?:(?: {10}.*)?\n)+)", text, re.M) if "gh release" in s]
    assert len(scripts) == 1, "one step writes to the release"
    return textwrap.dedent(scripts[0])


class ReleaseFilesTest(unittest.TestCase):
    def publish(self, draft):
        """Runs the step for a release that is a draft ("true"), published ("false") or not there (""). Returns its exit code and gh's calls."""
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "bin").mkdir()
            for name, script in (("gh", GH), ("unzip", "#!/bin/sh\necho notes\n")):
                (root / "bin" / name).write_text(script)
                (root / "bin" / name).chmod(0o755)
            (root / "assets").mkdir()
            (root / "assets" / "unbbayes.learning.mebn-0.3.0-dist.zip").touch()
            log = root / "log"
            env = dict(os.environ, PATH=f"{root / 'bin'}{os.pathsep}{os.environ['PATH']}", LOG=str(log), DRAFT=draft,
                       REPO="o/r", TAG="mebn-learning-v0.3.0")
            script = publish_script(WORKFLOW.read_text(encoding="utf-8"))
            done = subprocess.run(["bash", "-e", "-c", script], cwd=root, env=env, capture_output=True, text=True)
            return done.returncode, [" ".join(line.split()[:2]) for line in log.read_text().splitlines() if line.startswith("release")]

    def test_the_files_of_a_published_release_stay(self):
        code, calls = self.publish("false")
        self.assertNotEqual(0, code)
        self.assertEqual(["release view"], calls)

    def test_the_files_of_a_draft_are_replaced(self):
        self.assertEqual((0, ["release view", "release upload"]), self.publish("true"))

    def test_without_a_release_a_draft_is_made(self):
        self.assertEqual((0, ["release view", "release create"]), self.publish(""))


if __name__ == "__main__":
    unittest.main()
