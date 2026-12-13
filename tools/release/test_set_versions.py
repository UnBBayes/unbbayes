"""Tests of set_versions.py (#475). Run: python3 -m unittest discover tools/release"""

import io
import sys
import tempfile
import unittest
import unittest.mock
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import set_versions as sv  # noqa: E402

CORE_POM = """<project>\r
\t<artifactId>unbbayes</artifactId>\r
\t<version>4.22.19-SNAPSHOT</version>\r
\t<build><plugins><plugin><artifactId>maven-jar-plugin</artifactId>\r
\t<version>3.3.0</version></plugin></plugins></build>\r
</project>\r
"""

PLUGIN_POM = """<project>
\t<parent><artifactId>unbbayes.modules</artifactId><version>4.22.19-SNAPSHOT</version></parent>
\t<artifactId>unbbayes.prs.mebn</artifactId>
\t<version>1.19.15-SNAPSHOT</version>
\t<dependencies>
\t\t<dependency><artifactId>unbbayes</artifactId><version>4.22.19-SNAPSHOT</version></dependency>
\t\t<dependency><artifactId>junit</artifactId><version>4.13.2</version></dependency>
\t</dependencies>
</project>
"""

PLUGIN_XML = """<plugin id="unbbayes.prs.mebn" version="1.19.15">
  <library id="unbbayes.prs.mebn" path="unbbayes.prs.mebn-1.19.15-SNAPSHOT.jar" type="code"/>
  <library id="jena" path="lib/jena-2.4.jar" type="code"/>
</plugin>
"""

CORE_XML = '<plugin id="unbbayes.util.extension.core" version="4.22.19"\r\n class="x">\r\n'


class SetVersionsTest(unittest.TestCase):

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        files = {
            "pom.xml": CORE_POM,
            "plugins/unbbayes.core/plugin.xml": CORE_XML,
            "src/main/resources/application.properties": "name=UnBBayes\r\nversion=4.22.19-SNAPSHOT\r\n",
            "modules/pom.xml": "<project><artifactId>unbbayes.modules</artifactId>"
                               "<version>4.22.19-SNAPSHOT</version></project>",
            "modules/mebn/pom.xml": PLUGIN_POM,
            "modules/mebn/plugins/unbbayes.prs.mebn/plugin.xml": PLUGIN_XML,
            # a stand-in copy of the core manifest in a module keeps its version
            "modules/mebn/plugins/unbbayes.core/plugin.xml": CORE_XML,
            # a pom outside the reactor names the core through a property (web/server, #716)
            "web/server/pom.xml": "<project><artifactId>unbbayes-web-server</artifactId><version>0.1.0</version>"
                                  "<properties><unbbayes.version>4.22.19-SNAPSHOT</unbbayes.version>"
                                  "<unbbayes.mcp.version>0.2.0-SNAPSHOT</unbbayes.mcp.version></properties>"
                                  "<dependencies><dependency><artifactId>unbbayes</artifactId>"
                                  "<version>${unbbayes.version}</version></dependency></dependencies></project>",
            # vendored repository poms keep their versions
            "modules/mebn/mvn_lib/unbbayes/pom.xml": CORE_POM,
        }
        for name, text in files.items():
            path = self.root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(text.encode("latin-1"))

    def tearDown(self):
        self.tmp.cleanup()

    def read(self, name):
        return (self.root / name).read_bytes().decode("latin-1")

    def run_apply(self, versions, check=False):
        return sv.apply(self.root, versions, check=check, out=io.StringIO())

    def test_updates_every_place_and_keeps_line_endings(self):
        versions = sv.resolve({"unbbayes": "4.37.52", "unbbayes.modules": "@core",
                               "unbbayes.prs.mebn": "1.20.18", "unbbayes-mcp": "0.3.0"},
                              suffix="-SNAPSHOT")
        self.run_apply(versions)

        core = self.read("pom.xml")
        self.assertIn("<version>4.37.52-SNAPSHOT</version>\r\n", core)
        self.assertIn("<version>3.3.0</version>", core, "build plug-in versions stay")

        plugin = self.read("modules/mebn/pom.xml")
        self.assertIn("<artifactId>unbbayes.modules</artifactId><version>4.37.52-SNAPSHOT", plugin)
        self.assertIn("<artifactId>unbbayes</artifactId><version>4.37.52-SNAPSHOT", plugin)
        self.assertIn("<version>1.20.18-SNAPSHOT</version>", plugin)
        self.assertIn("<artifactId>junit</artifactId><version>4.13.2", plugin)

        xml = self.read("modules/mebn/plugins/unbbayes.prs.mebn/plugin.xml")
        self.assertIn('path="unbbayes.prs.mebn-1.20.18-SNAPSHOT.jar"', xml)
        self.assertIn('path="lib/jena-2.4.jar"', xml)
        # the module's own plug-in follows its pom (numeric part only), as the plug-in check expects (#332)
        self.assertIn('<plugin id="unbbayes.prs.mebn" version="1.20.18">', xml)

        self.assertIn('version="4.37.52"\r\n', self.read("plugins/unbbayes.core/plugin.xml"))
        self.assertIn('version="4.22.19"', self.read("modules/mebn/plugins/unbbayes.core/plugin.xml"))
        self.assertEqual(CORE_POM, self.read("modules/mebn/mvn_lib/unbbayes/pom.xml"))
        web = self.read("web/server/pom.xml")
        self.assertIn("<unbbayes.version>4.37.52-SNAPSHOT</unbbayes.version>", web)
        self.assertIn("<version>${unbbayes.version}</version>", web, "the property reference stays")
        self.assertIn("<version>0.1.0</version>", web, "the service keeps its own version")
        self.assertIn("<unbbayes.mcp.version>0.3.0-SNAPSHOT</unbbayes.mcp.version>", web, "the MCP pin follows the module (#851)")
        self.assertEqual("name=UnBBayes\r\nversion=4.37.52-SNAPSHOT\r\n",
                         self.read("src/main/resources/application.properties"))

    def test_own_plugin_version_follows_the_module_but_a_copy_does_not(self):
        """The version attribute of a module's own plug-in changes with its pom (#332); a
        development copy of another plug-in in the same module, and the plug-in's imports, do not."""
        copy = ('<plugin id="unbbayes.io.NetIO" version="1.0.1">\n'
                '  <requires><import plugin-id="unbbayes.prs.mebn" plugin-version="1.19.15"/></requires>\n'
                '  <library id="x" path="unbbayes.io.NetIO-1.0.1.jar" type="code"/>\n</plugin>\n')
        self.root.joinpath("modules/mebn/plugins/unbbayes.io.NetIO").mkdir()
        self.root.joinpath("modules/mebn/plugins/unbbayes.io.NetIO/plugin.xml").write_text(copy)
        own = PLUGIN_XML.replace('<library id="jena"',
                                 '<requires><import plugin-id="x" plugin-version="9.9.9"/></requires>\n  <library id="jena"')
        self.root.joinpath("modules/mebn/plugins/unbbayes.prs.mebn/plugin.xml").write_text(own)

        versions = {"unbbayes.prs.mebn": "1.20.18-SNAPSHOT"}
        self.run_apply(versions)
        xml = self.read("modules/mebn/plugins/unbbayes.prs.mebn/plugin.xml")
        self.assertIn('<plugin id="unbbayes.prs.mebn" version="1.20.18">', xml)
        self.assertIn('plugin-version="9.9.9"', xml, "an import's version is not the plug-in's")
        self.assertEqual(copy, self.read("modules/mebn/plugins/unbbayes.io.NetIO/plugin.xml"))
        self.assertEqual([], self.run_apply(versions), "a second run changes nothing")

    def test_release_branch_suffixes(self):
        versions = sv.resolve({"unbbayes": "4.37.52", "unbbayes.modules": "@core",
                               "unbbayes.prs.mebn": "1.20.18"}, suffix="", core_suffix="-rc1")
        self.assertEqual({"unbbayes": "4.37.52-rc1", "unbbayes.modules": "4.37.52-rc1",
                          "unbbayes.prs.mebn": "1.20.18"}, versions)
        self.run_apply(versions)
        self.assertIn('path="unbbayes.prs.mebn-1.20.18.jar"',
                      self.read("modules/mebn/plugins/unbbayes.prs.mebn/plugin.xml"))
        self.assertIn('version="4.37.52"', self.read("plugins/unbbayes.core/plugin.xml"))

    def test_check_changes_nothing_and_second_run_is_a_no_op(self):
        versions = {"unbbayes.prs.mebn": "1.20.18"}
        before = self.read("modules/mebn/pom.xml")
        self.assertTrue(self.run_apply(versions, check=True))
        self.assertEqual(before, self.read("modules/mebn/pom.xml"))
        self.run_apply(versions)
        self.assertEqual([], self.run_apply(versions))

    def test_read_versions_rejects_bad_lines_and_core_alias_needs_core(self):
        path = self.root / "v.txt"
        path.write_text("# comment\nunbbayes 4.37.52  # trailing\n\n")
        self.assertEqual({"unbbayes": "4.37.52"}, sv.read_versions(path))
        path.write_text("unbbayes\n")
        with self.assertRaises(ValueError):
            sv.read_versions(path)
        with self.assertRaises(ValueError):
            sv.resolve({"unbbayes.modules": "@core"})

    def test_mismatch_flags_a_sibling_dependency_left_behind(self):
        (self.root / "modules/cli").mkdir(parents=True)
        (self.root / "modules/cli/pom.xml").write_text(
            "<project><parent><artifactId>sbn</artifactId><version>0.1.3</version></parent>"
            "<artifactId>sbn.cli</artifactId></project>")
        (self.root / "modules/server").mkdir()
        (self.root / "modules/server/pom.xml").write_text(
            "<project><artifactId>sbn.server</artifactId><version>1</version><dependencies>"
            "<dependency><artifactId>sbn.cli</artifactId><version>0.1.1</version></dependency>"
            "</dependencies></project>")
        found = sv.mismatches(self.root)
        self.assertEqual([(Path("modules/server/pom.xml"), "sbn.cli", "0.1.3", "0.1.1")], found)
        out = io.StringIO()
        sv.apply(self.root, {"unbbayes.prs.mebn": "1.20.18"}, out=out)
        self.assertIn("warning: modules/server/pom.xml uses sbn.cli 0.1.1", out.getvalue())

    def test_repository_has_no_sibling_version_mismatch(self):
        repo = Path(__file__).resolve().parents[2]
        self.assertEqual([], sv.mismatches(repo))

    def test_repository_versions_file_names_only_existing_artifacts(self):
        repo = Path(__file__).resolve().parents[2]
        out = io.StringIO()
        versions = sv.read_versions(Path(__file__).parent / "versions.txt")
        sv.apply(repo, sv.resolve(versions), check=True, out=out)
        self.assertNotIn("warning", out.getvalue())

    def test_stale_library_path_of_a_deep_own_descriptor_is_reported(self):
        # the plug-in sits one folder deeper than modules/<m>/plugins/<m>/ and its folder is not the module's name
        (self.root / "modules/pomc/plugins/umpst").mkdir(parents=True)
        (self.root / "modules/pomc/pom.xml").write_text(
            "<project><artifactId>unbbayes.model.umpst</artifactId><version>1.1.7-SNAPSHOT</version></project>")
        (self.root / "modules/pomc/plugins/umpst/plugin.xml").write_text(
            '<plugin id="unbbayes.model.umpst" version="1.1.6">'
            '<library id="a" path="unbbayes.model.umpst-1.1.6-SNAPSHOT.jar" type="code"/></plugin>')
        self.assertEqual([(Path("modules/pomc/plugins/umpst/plugin.xml"), "unbbayes.model.umpst-1.1.6-SNAPSHOT.jar")],
                         sv.stale_library_paths(self.root))
        # a copy of another plug-in keeps its old jar name and is not reported
        (self.root / "modules/pomc/plugins/other").mkdir()
        (self.root / "modules/pomc/plugins/other/plugin.xml").write_text(
            '<plugin id="x" version="1"><library id="a" path="unbbayes.learning-1.14.10-SNAPSHOT.jar"/></plugin>')
        self.assertEqual(1, len(sv.stale_library_paths(self.root)))

    def test_repository_descriptors_name_the_jars_their_modules_build(self):
        repo = Path(__file__).resolve().parents[2]
        self.assertEqual([], sv.stale_library_paths(repo))


class ReleaseNotesTest(unittest.TestCase):
    """``release_notes_mismatches`` and ``--check-notes`` (#1403): a plug-in's RELEASE.txt agrees
    with versions.txt when versions.txt names its newest section or that section's next patch."""

    def module(self, root, version_in_notes):
        """Write a plug-in module ``unbbayes.prs.sbn`` whose RELEASE.txt's newest section is given."""
        folder = root / "modules" / "unbbayes.prs.sbn"
        folder.mkdir(parents=True)
        (folder / "pom.xml").write_text(
            "<project><artifactId>unbbayes.prs.sbn</artifactId><version>0.1.4-SNAPSHOT</version></project>\n")
        (folder / "RELEASE.txt").write_text(
            f"UNBBAYES PLUGIN - SBN VERSION {version_in_notes}\r\n----\r\nBUG LIST\r\n\r\n"
            "UNBBAYES PLUGIN - SBN VERSION 0.1.1\r\n")

    def mismatches(self, version_in_notes, version_in_versions_file):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.module(root, version_in_notes)
            return sv.release_notes_mismatches(root, {"unbbayes.prs.sbn": version_in_versions_file})

    def test_same_version_agrees(self):
        self.assertEqual([], self.mismatches("0.2.0", "0.2.0"))

    def test_next_patch_placeholder_agrees(self):
        # after a release every plug-in is its released number with the patch raised by one
        self.assertEqual([], self.mismatches("0.1.3", "0.1.4"))

    def test_new_minor_without_its_section_is_reported(self):
        # #1403: the version is raised for a feature, but RELEASE.txt does not say which
        self.assertEqual([("unbbayes.prs.sbn", "0.2.0", "0.1.3", "modules/unbbayes.prs.sbn")],
                         self.mismatches("0.1.3", "0.2.0"))

    def test_notes_ahead_of_versions_file_are_reported(self):
        # a RELEASE.txt section for a version that versions.txt does not set yet
        self.assertEqual(1, len(self.mismatches("0.2.0", "0.1.4")))

    def test_two_part_header(self):
        # old notes say "VERSION 1.1"; its next patch is 1.1.1
        self.assertEqual([], self.mismatches("1.1", "1.1.1"))

    def notes_mismatches(self, notes, version_in_versions_file):
        """Like ``mismatches``, with the whole RELEASE.txt text given."""
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.module(root, "0.0.0")
            (root / "modules" / "unbbayes.prs.sbn" / "RELEASE.txt").write_text(notes)
            return sv.release_notes_mismatches(root, {"unbbayes.prs.sbn": version_in_versions_file})

    def test_version_in_prose_above_the_first_section_does_not_count(self):
        # an intro line names an old version before the first real header (0.2.0)
        notes = ("Notes since VERSION 0.1.1 of the SBN plug-in.\r\n\r\n"
                 "UNBBAYES PLUGIN - SBN VERSION 0.2.0\r\n----------------------------\r\n"
                 "FEATURE LIST\r\n1\t561\t\tA seed; see VERSION 9.9 of the design notes.\r\n")
        self.assertEqual([], self.notes_mismatches(notes, "0.2.0"))
        # the unanchored pattern would have read 0.1.1 and reported 0.2.0 as unexplained
        self.assertEqual(1, len(self.notes_mismatches(notes, "0.9.0")))

    def test_header_without_underline_does_not_count(self):
        # a "VERSION" line with no dashes under it is prose; with no header the module is skipped
        self.assertEqual([], self.notes_mismatches("UNBBAYES PLUGIN - SBN VERSION 0.1.3\nFEATURE LIST\n", "0.9.0"))

    def test_number_that_does_not_end_the_header_is_not_a_version(self):
        # "XMLBIF VERSION 0.7 I/O" names the file format, not the plug-in's version
        self.assertEqual([], self.notes_mismatches("UNBBAYES PLUGIN - XMLBIF VERSION 0.7 I/O\n------\n", "1.0.1"))

    def test_exempt_and_unlisted_components_are_skipped(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.module(root, "0.1.3")
            self.assertEqual([], sv.release_notes_mismatches(root, {"unbbayes.learning": "9.9.9"}))
        self.assertIn("unbbayes", sv.NOTES_EXEMPT)

    def test_check_notes_exit_code(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.module(root, "0.1.3")
            versions = root / "versions.txt"
            versions.write_text("unbbayes.prs.sbn 0.2.0\n")
            err = io.StringIO()
            with unittest.mock.patch("sys.stderr", err):
                self.assertEqual(1, sv.main([str(versions), "--root", str(root), "--check-notes"]))
            self.assertIn("newest section is 0.1.3", err.getvalue())
            versions.write_text("unbbayes.prs.sbn 0.1.4\n")
            self.assertEqual(0, sv.main([str(versions), "--root", str(root), "--check-notes"]))

    def test_repository_agrees(self):
        """The repository's own versions.txt and RELEASE.txt files agree (the CI check)."""
        root = Path(__file__).resolve().parents[2]
        self.assertEqual([], sv.release_notes_mismatches(root, sv.read_versions(root / "tools/release/versions.txt")))


if __name__ == "__main__":
    unittest.main()
