"""Every pom.xml names the docs site by its own domain (issue #1873).

The ``<url>`` of a POM is published with the artifact on Maven Central. #1300 moved the docs site from
unbbayes.github.io to unbbayes.org but missed the POMs; this test keeps the old domain out of them.
Run with ``python3 -m unittest discover tools/checks``.
"""

from __future__ import annotations

import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OLD_DOMAIN = "unbbayes.github.io"
NEW_URL = "https://unbbayes.org/unbbayes/"
# folders that hold no source POM of ours: dependencies and build output
SKIP_DIRS = {"node_modules", "target", ".git", ".venv"}


def poms() -> list[Path]:
    """Every pom.xml of the repository outside dependency and build folders."""
    return sorted(p for p in ROOT.rglob("pom.xml") if not SKIP_DIRS & set(p.relative_to(ROOT).parts))


class PomUrlsTest(unittest.TestCase):
    def test_finds_the_poms(self) -> None:
        # guards the test itself: an empty list would make the next test pass for nothing
        self.assertGreater(len(poms()), 40)

    def test_no_pom_names_the_old_domain(self) -> None:
        offenders = [str(p.relative_to(ROOT)) for p in poms() if OLD_DOMAIN in p.read_text(encoding="utf-8")]
        self.assertEqual([], offenders, f"use {NEW_URL} instead of {OLD_DOMAIN} in these POMs")

    def test_published_poms_point_at_the_docs_site(self) -> None:
        # the Maven Central metadata check wants a project <url>; ours is the docs site
        core = (ROOT / "pom.xml").read_text(encoding="utf-8")
        self.assertIn(f"<url>{NEW_URL}</url>", core)


if __name__ == "__main__":
    unittest.main()
