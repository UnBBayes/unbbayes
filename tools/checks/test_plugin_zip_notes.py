"""Every plug-in ZIP ships its module's release notes (#1619).

Each module under ``modules/`` builds its plug-in ZIP from a Maven assembly, ``dist.xml``. Several of them
left ``RELEASE.txt`` out, or named a folder where it isn't (the SBN plug-in looked in ``plugin/`` while
its notes are in the SBN parent), so users saw a plug-in's notes only on the GitHub release page.

This test reads every ``dist.xml`` whose module (or, for a child module such as the SBN plug-in, whose
parent) has a ``RELEASE.txt``, and checks that one of its file sets copies that file: the file set
includes ``RELEASE.txt`` and its directory, resolved from the ``dist.xml`` folder, holds the file. It
needs only the standard library, so CI's ``python3 -m unittest discover tools/checks`` runs it.
"""

from __future__ import annotations

import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODULES = ROOT / "modules"
NOTES = "RELEASE.txt"


def _local(tag: str) -> str:
    """The tag name without its XML namespace (``{ns}fileSet`` -> ``fileSet``)."""
    return tag.rsplit("}", 1)[-1]


def notes_for(dist: Path) -> Path | None:
    """The release notes the assembly at ``dist`` should ship, or None if the module has none.

    A module's own ``RELEASE.txt`` comes first; a child module (``modules/<parent>/<child>/dist.xml``)
    falls back to its parent's. ``modules/`` itself never counts.
    """
    for folder in (dist.parent, dist.parent.parent):
        if folder != MODULES and (folder / NOTES).is_file():
            return folder / NOTES
    return None


def shipped_notes(dist: Path) -> list[Path]:
    """The existing ``RELEASE.txt`` files that the assembly at ``dist`` copies into its ZIP.

    Covers both forms an assembly uses: a ``<fileSet>`` whose includes name ``RELEASE.txt`` (its
    ``<directory>`` resolved from the ``dist.xml`` folder; no directory means that folder), and a
    ``<file>`` whose ``<source>`` ends with ``RELEASE.txt``.
    """
    found = []
    for element in ET.parse(dist).getroot().iter():
        tag = _local(element.tag)
        if tag == "fileSet":
            directory = next((c.text or "" for c in element if _local(c.tag) == "directory"), "")
            includes = [
                (i.text or "").strip()
                for c in element if _local(c.tag) == "includes"
                for i in c
            ]
            candidate = (dist.parent / directory.strip() / NOTES).resolve()
            if NOTES in includes and candidate.is_file():
                found.append(candidate)
        elif tag == "file":
            source = next((c.text or "" for c in element if _local(c.tag) == "source"), "").strip()
            candidate = (dist.parent / source).resolve()
            if source.endswith(NOTES) and candidate.is_file():
                found.append(candidate)
    return found


class PluginZipNotesTest(unittest.TestCase):
    """Each plug-in assembly with release notes ships them (#1619)."""

    def test_there_are_assemblies_to_check(self):
        # guards against a moved modules/ folder turning the next test into a silent pass
        self.assertGreater(len(list(MODULES.rglob("dist.xml"))), 10)

    def test_every_plugin_zip_ships_its_release_notes(self):
        missing = []
        for dist in sorted(MODULES.rglob("dist.xml")):
            if "target" in dist.relative_to(MODULES).parts:
                continue  # build output, not a source assembly
            notes = notes_for(dist)
            if notes is None:
                continue  # a module without release notes (examples, the Markov engine)
            if notes.resolve() not in shipped_notes(dist):
                missing.append(f"{dist.relative_to(ROOT)} (should ship {notes.relative_to(ROOT)})")
        self.assertEqual(
            [], missing,
            "these plug-in ZIPs leave out their release notes; add a fileSet with "
            "<include>RELEASE.txt</include> next to the jar's (#1619)",
        )

    def test_a_fileset_in_the_wrong_folder_does_not_count(self):
        # the SBN plug-in's old assembly: it includes RELEASE.txt, but from plugin/, which has none
        import tempfile
        with tempfile.TemporaryDirectory() as tmp:
            child = Path(tmp) / "parent" / "plugin"
            child.mkdir(parents=True)
            (child.parent / NOTES).write_text("notes\n")
            dist = child / "dist.xml"
            dist.write_text(
                '<assembly xmlns="http://maven.apache.org/ASSEMBLY/2.0.0"><fileSets>'
                "<fileSet><directory>./</directory><outputDirectory>x/</outputDirectory>"
                "<includes><include>RELEASE.txt</include></includes></fileSet>"
                "</fileSets></assembly>"
            )
            self.assertEqual([], shipped_notes(dist))
            dist.write_text(dist.read_text().replace("<directory>./</directory>", "<directory>../</directory>"))
            self.assertEqual([(child.parent / NOTES).resolve()], shipped_notes(dist))


if __name__ == "__main__":
    unittest.main()
