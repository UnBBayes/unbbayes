"""Tests of tools/release/check_central.py (#2979). They never use the network."""
import contextlib
import importlib.util
import io
import tempfile
import unittest
import urllib.error
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[2]
_spec = importlib.util.spec_from_file_location("check_central", ROOT / "tools/release/check_central.py")
check = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(check)

README = """MAVEN CENTRAL
From its 1.0.5 release, the plug-in is published to Maven Central (#2060):
    <dependency>
        <groupId>org.unbbayes</groupId>
        <artifactId>unbbayes.x</artifactId>
        <version>1.0.5</version>
    </dependency>
"""
NOTES = """UNBBAYES PLUGIN - X VERSION 1.1.0
----------------------------
On Maven Central as org.unbbayes:unbbayes.x:1.1.0.
Needs org.unbbayes:unbbayes:4.50.0.

UNBBAYES PLUGIN - X VERSION 1.0.5
----------------------------
Published to Maven Central as org.unbbayes:unbbayes.x:1.0.5, built on core 4.49.0 (#2060).
"""


class Claims(unittest.TestCase):

    def test_readme_dependency(self):
        self.assertEqual({("unbbayes.x", "1.0.5")}, check.claims_in_readme(README))

    def test_readme_that_claims_nothing(self):
        self.assertEqual(set(), check.claims_in_readme(README.replace("Maven Central", "a ZIP").replace("MAVEN CENTRAL", "")))
        self.assertEqual(set(), check.claims_in_readme(README.replace("1.0.5</version>", "${x}</version>")))
        self.assertEqual(set(), check.claims_in_readme(README.replace("org.unbbayes<", "junit<")))

    def test_only_the_newest_notes_and_lines_about_central(self):
        self.assertEqual({("unbbayes.x", "1.1.0")}, check.claims_in_notes(NOTES))

    def test_monte_carlo_heading(self):
        self.assertEqual("Version 1.2.1\nnew\n", check.newest_section("Version 1.2.1\nnew\nVersion 1.2.0\nold\n"))


class Main(unittest.TestCase):

    def run_with(self, answer):
        with tempfile.TemporaryDirectory() as d:
            module = Path(d, "modules", "unbbayes.x")
            module.mkdir(parents=True)
            (module / "README.txt").write_text(README, encoding="utf-8")
            (module / "RELEASE.txt").write_text(NOTES, encoding="utf-8")
            err = io.StringIO()
            with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(err):
                return check.main(Path(d), answer), err.getvalue()

    def test_names_the_missing_version_and_its_file(self):
        code, err = self.run_with(lambda artifact, version: version != "1.0.5")
        self.assertEqual(1, code)
        self.assertIn("org.unbbayes:unbbayes.x:1.0.5 is not on Maven Central, but modules/unbbayes.x/README.txt", err)
        self.assertNotIn("1.1.0", err)

    def test_passes_when_all_are_there(self):
        self.assertEqual((0, ""), self.run_with(lambda artifact, version: True))

    def test_only_warns_when_central_cannot_be_asked(self):
        code, err = self.run_with(lambda artifact, version: None)
        self.assertEqual(0, code)
        self.assertIn("warning: could not ask", err)


class Ask(unittest.TestCase):

    def ask(self, error):
        with mock.patch.object(check.urllib.request, "urlopen", side_effect=error):
            return check.on_central("unbbayes.x", "1.0.5")

    def test_only_404_means_missing(self):
        def http(code):
            return urllib.error.HTTPError("https://example.org", code, "", None, None)
        self.assertIs(False, self.ask(http(404)))
        self.assertIsNone(self.ask(http(503)))
        self.assertIsNone(self.ask(urllib.error.URLError("no network")))
        self.assertIsNone(self.ask(TimeoutError()))


if __name__ == "__main__":
    unittest.main()
