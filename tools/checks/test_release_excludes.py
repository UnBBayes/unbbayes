"""Release-profile enforcer excludes never pin a version that a core bump would leave behind (#2050).

Modules published to Maven Central (Learning, incrementalLearning, MEBN, the Protégé MEBN module, Medical
Metaphor, and every plug-in that follows #1481) have a ``release`` profile whose ``requireReleaseDeps`` rule
refuses any SNAPSHOT dependency, with one exception: the core's tests jar at test scope (#1642), which the page
tests take from the reactor. That dependency's version follows main's core SNAPSHOT, and
``tools/release/set_versions.py`` moves it on every core bump, but not enforcer excludes. The excludes used
to name ``4.49.0-SNAPSHOT``. Checked with maven-enforcer 3.7.0 (#2050): a plain version in an exclude acts as a
lower bound, not an exact match (``4.48.0-SNAPSHOT`` and ``1.0-SNAPSHOT`` matched a ``4.49.0-SNAPSHOT`` tests
jar; ``4.50.0-SNAPSHOT``, ``4.49.0`` and ``9.9.9`` did not). So a bump up kept working by that quirk, and a
version moved down or a range would not. ``*`` says what is meant, any version, and depends on no quirk.

This test reads every module's ``pom.xml`` and checks each ``requireReleaseDeps`` exclude on an
``org.unbbayes`` artifact: its version field is ``*``. The group, artifact, type and scope stay exact, so the
exception is no wider than it was. It needs only the standard library, so CI's
``python3 -m unittest discover tools/checks`` runs it.
"""

from __future__ import annotations

import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODULES = ROOT / "modules"


def _local(tag: str) -> str:
    """The tag name without its XML namespace (``{ns}exclude`` -> ``exclude``)."""
    return tag.rsplit("}", 1)[-1]


def release_dep_excludes(pom: Path) -> list[str]:
    """The text of every ``<exclude>`` inside a ``requireReleaseDeps`` rule of ``pom``, in document order."""
    found: list[str] = []
    for el in ET.parse(pom).getroot().iter():
        if _local(el.tag) != "requireReleaseDeps":
            continue
        for ex in el.iter():
            if _local(ex.tag) == "exclude" and ex.text:
                found.append(ex.text.strip())
    return found


def pinned_unbbayes_excludes(pom: Path) -> list[str]:
    """The excludes in ``pom`` that name an ``org.unbbayes`` artifact with a literal version instead of ``*``.

    An exclude is ``groupId:artifactId[:version[:type[:scope]]]``; one with no version field already matches
    any version, so only a third field other than ``*`` counts as pinned.
    """
    pinned = []
    for ex in release_dep_excludes(pom):
        parts = ex.split(":")
        if parts[0] == "org.unbbayes" and len(parts) >= 3 and parts[2] != "*":
            pinned.append(ex)
    return pinned


class ReleaseExcludesTest(unittest.TestCase):
    def test_some_module_has_the_exception(self):
        # guards the test itself: if the excludes moved or were renamed, the check below would pass on nothing
        poms = [p for p in MODULES.glob("*/pom.xml") if release_dep_excludes(p)]
        self.assertGreaterEqual(len(poms), 4, "expected the release profiles of Learning, MEBN and others")

    def test_no_release_exclude_pins_a_core_version(self):
        bad = {str(p.relative_to(ROOT)): pinned_unbbayes_excludes(p)
               for p in sorted(MODULES.glob("*/pom.xml")) if pinned_unbbayes_excludes(p)}
        self.assertEqual(bad, {}, "use org.unbbayes:unbbayes:*:test-jar:test, which set_versions.py need not move")

    def test_a_pinned_exclude_is_caught(self):
        # the check on a made-up POM with the old, pinned exclude
        import tempfile
        with tempfile.TemporaryDirectory() as d:
            pom = Path(d, "pom.xml")
            pom.write_text(
                '<project xmlns="http://maven.apache.org/POM/4.0.0"><profiles><profile><build><plugins><plugin>'
                "<executions><execution><configuration><rules><requireReleaseDeps><excludes>"
                "<exclude>org.unbbayes:unbbayes:4.49.0-SNAPSHOT:test-jar:test</exclude>"
                "<exclude>org.unbbayes:unbbayes:*:test-jar:test</exclude>"
                "<exclude>org.unbbayes:other</exclude>"
                "</excludes></requireReleaseDeps></rules></configuration></execution></executions>"
                "</plugin></plugins></build></profile></profiles></project>",
                encoding="utf-8")
            self.assertEqual(pinned_unbbayes_excludes(pom), ["org.unbbayes:unbbayes:4.49.0-SNAPSHOT:test-jar:test"])


if __name__ == "__main__":
    unittest.main()
