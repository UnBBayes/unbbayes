"""Tests of set_versions.py (#475). Run: python3 -m unittest discover tools/release"""

import contextlib
import io
import re
import subprocess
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

    def test_the_core_that_a_module_is_built_with_follows_the_core(self):
        """The module is released on another core (#1438): that number stays, and so do the release profile's and one in a comment."""
        pom = ("<project><artifactId>unbbayes.prs.msbn</artifactId><version>1.0.0</version><properties>\r\n"
               "<!-- once <unbbayes.core.version>4.1.0-SNAPSHOT</unbbayes.core.version> -->\r\n"
               "<unbbayes.core.release>4.53.0</unbbayes.core.release>\r\n"
               "<unbbayes.core.version>%s</unbbayes.core.version></properties>\r\n<profiles><profile><id>release</id><properties>"
               "<unbbayes.core.version>${unbbayes.core.release}</unbbayes.core.version></properties></profile></profiles></project>\r\n")
        self.root.joinpath("modules/msbn").mkdir()
        path = self.root / "modules/msbn/pom.xml"
        path.write_bytes((pom % "4.55.0-SNAPSHOT").encode())
        self.run_apply({"unbbayes": "5.0.0-rc1"})
        self.assertEqual(pom % "5.0.0-rc1", self.read("modules/msbn/pom.xml"))
        self.assertEqual([], self.run_apply({"unbbayes": "5.0.0-rc1"}), "a second run changes nothing")
        self.run_apply({"unbbayes.prs.mebn": "1.20.18"})
        self.assertEqual(pom % "5.0.0-rc1", self.read("modules/msbn/pom.xml"), "only with the core's version")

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

    def test_a_final_release_needs_its_whats_new_pages(self):
        # the release commit is where the version becomes final; its build skips the tests (#5135)
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            english, portuguese = "docs/project/whats-new/5.0.0.md", "docs/pt/novidades/5.0.0.md"
            self.assertEqual([english, portuguese], sv.missing_whats_new(root, "5.0.0"))
            for core in ("5.0.0-SNAPSHOT", "5.0.0-rc1", "5.0.1", "4.55.0", None):
                self.assertEqual([], sv.missing_whats_new(root, core), core)
            (root / english).parent.mkdir(parents=True)
            (root / english).write_text("page", encoding="utf-8")
            self.assertEqual([portuguese], sv.missing_whats_new(root, "5.0.0"))
            versions = root / "versions.txt"
            versions.write_text("unbbayes 5.0.0\n", encoding="utf-8")
            with contextlib.redirect_stderr(io.StringIO()) as errors:
                self.assertEqual(1, sv.main([str(versions), "--root", folder]))
            self.assertIn(portuguese, errors.getvalue())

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

    def test_the_new_mebn_editor_has_mebns_number(self):
        # its jar goes into MEBN's ZIP, where dist.xml names it by MEBN's version (#2967)
        versions = sv.read_versions(Path(__file__).parent / "versions.txt")
        self.assertEqual(versions["unbbayes.prs.mebn"], versions["unbbayes.prs.mebn.editor"])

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


class PomVersionsTest(unittest.TestCase):
    """``pom_version_mismatches`` and ``--check-poms`` (#2874): a pom's own version is its versions.txt number."""

    ARTIFACT = "unbbayes.gui.mebn.prowl2rl"

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.addCleanup(self.tmp.cleanup)

    def pom(self, version, artifact=ARTIFACT, folder="modules/rl"):
        """Write a pom that also has a dependency with another version, which must not be read as its own."""
        path = self.root / folder / "pom.xml"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(f"<project><artifactId>{artifact}</artifactId><version>{version}</version><dependencies>"
                        "<dependency><artifactId>junit</artifactId><version>4.13.2</version></dependency>"
                        "</dependencies></project>\n")

    def test_a_qualifier_is_ignored(self):
        for version in ("1.0.10", "1.0.10-SNAPSHOT", "1.0.10-rc1"):
            with self.subTest(version):
                self.pom(version)
                self.assertEqual([], sv.pom_version_mismatches(self.root, {self.ARTIFACT: "1.0.10"}))

    def test_the_v4_50_0_case_is_reported(self):
        self.pom("1.0.9-SNAPSHOT")
        self.assertEqual([("modules/rl/pom.xml", self.ARTIFACT, "1.0.10", "1.0.9-SNAPSHOT")],
                         sv.pom_version_mismatches(self.root, {self.ARTIFACT: "1.0.10"}))

    def test_a_longer_number_is_not_the_same_version(self):
        # 1.0.1 is a prefix of 1.0.10: the whole number counts
        self.pom("1.0.10-SNAPSHOT")
        self.assertEqual(1, len(sv.pom_version_mismatches(self.root, {self.ARTIFACT: "1.0.1"})))

    def test_at_core_is_the_cores_version(self):
        self.pom("4.51.0-SNAPSHOT", "unbbayes.modules", "modules")
        versions = {"unbbayes": "4.51.0", "unbbayes.modules": "@core"}
        self.assertEqual([], sv.pom_version_mismatches(self.root, versions))
        self.pom("4.50.0-SNAPSHOT", "unbbayes.modules", "modules")
        self.assertEqual(1, len(sv.pom_version_mismatches(self.root, versions)))

    def test_a_pom_without_a_line_is_skipped(self):
        self.pom("9.9.9", "vendored.jars")
        self.assertEqual([], sv.pom_version_mismatches(self.root, {self.ARTIFACT: "1.0.10"}))

    def test_main_fails_and_names_both_versions(self):
        self.pom("1.0.9-SNAPSHOT")
        file = self.root / "versions.txt"
        file.write_text(f"{self.ARTIFACT} 1.0.10\n")
        with unittest.mock.patch("sys.stderr", new_callable=io.StringIO) as err:
            self.assertEqual(1, sv.main([str(file), "--root", str(self.root), "--check-poms"]))
        self.assertIn("1.0.9-SNAPSHOT", err.getvalue())
        self.assertIn("names 1.0.10", err.getvalue())
        self.pom("1.0.10-SNAPSHOT")
        self.assertEqual(0, sv.main([str(file), "--root", str(self.root), "--check-poms"]))


class CoreVersionTest(unittest.TestCase):
    """``core_version_problems`` and ``--check-core-version`` (#4169): the core that the modules are built with."""

    CORE_RELEASES = ("release/4.54.0", "refs/heads/release/4.54.0", "refs/tags/v4.54.0", "release/5.0.0-rc1", "refs/tags/v5.0.0-rc1")
    OTHER_RELEASES = ("release/learning-1.18.1", "refs/tags/learning-v1.18.1", "release/plugins-4.50.0-p5",
                      "refs/tags/plugins-v4.50.0-p5", "refs/heads/release/web-1.2.0", "refs/tags/docs-v4.54.0.1")

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.addCleanup(self.tmp.cleanup)

    def tree(self, core, **modules):
        """Write a root pom of version ``core``, and for each module a pom that is built with the core named."""
        (self.root / "pom.xml").write_text(f"<project><artifactId>unbbayes</artifactId><version>{core}</version></project>\n")
        for name, version in modules.items():
            path = self.root / "modules" / name / "pom.xml"
            path.parent.mkdir(parents=True, exist_ok=True)
            # as in unbbayes.learning: the release profile names another property, and a comment may name an old core
            path.write_text(f"<project><artifactId>{name}</artifactId><version>1.0.0</version><properties>\n"
                            "<!-- once <unbbayes.core.version>4.1.0-SNAPSHOT</unbbayes.core.version> -->\n"
                            "<unbbayes.core.release>4.50.0</unbbayes.core.release>\n"
                            f"<unbbayes.core.version>{version}</unbbayes.core.version></properties>\n"
                            "<profiles><profile><id>release</id><properties>"
                            "<unbbayes.core.version>${unbbayes.core.release}</unbbayes.core.version>"
                            "</properties></profile></profiles></project>\n")

    def problems(self, target):
        return [(pom.split("/")[1], version) for pom, version, _ in sv.core_version_problems(self.root, target)]

    def test_the_right_tree_passes(self):
        self.tree("4.54.0", learning="4.54.0", montecarlo="4.54.0")
        for target in self.CORE_RELEASES + self.OTHER_RELEASES:
            with self.subTest(target):
                self.assertEqual([], self.problems(target))

    def test_the_faults_of_4_54_0_are_found_on_a_core_release(self):
        self.tree("4.54.0", learning="4.54.0-SNAPSHOT", mebnlearning="4.53.0", montecarlo="4.54.0")
        for target in self.CORE_RELEASES:
            with self.subTest(target):
                self.assertEqual([("learning", "4.54.0-SNAPSHOT"), ("mebnlearning", "4.53.0")], self.problems(target))

    def test_a_core_branch_that_was_just_cut_passes(self):
        # its version is set by a pull request into the branch, for the core and the modules together
        self.tree("4.54.0-SNAPSHOT", learning="4.54.0-SNAPSHOT")
        self.assertEqual([], self.problems("release/4.54.0"))

    def test_another_release_may_name_an_older_core(self):
        # Learning 1.18.1 (#4110)
        self.tree("4.55.0-SNAPSHOT", learning="4.54.1", montecarlo="4.55.0-SNAPSHOT")
        for target in self.OTHER_RELEASES:
            with self.subTest(target):
                self.assertEqual([], self.problems(target))

    def test_another_release_may_not_name_the_snapshot_of_another_core(self):
        self.tree("4.55.0-SNAPSHOT", learning="4.54.0-SNAPSHOT")
        for target in self.OTHER_RELEASES:
            with self.subTest(target):
                self.assertEqual([("learning", "4.54.0-SNAPSHOT")], self.problems(target))

    def test_main_fails_and_names_the_module_and_the_version(self):
        self.tree("4.54.0", learning="4.54.0-SNAPSHOT")
        args = ["versions.txt", "--root", str(self.root), "--check-core-version", "--target", "release/4.54.0"]
        with unittest.mock.patch("sys.stderr", new_callable=io.StringIO) as err:
            self.assertEqual(1, sv.main(args))
        self.assertIn("modules/learning/pom.xml: unbbayes.core.version is 4.54.0-SNAPSHOT, but on release/4.54.0 it must be 4.54.0 ",
                      err.getvalue())
        self.tree("4.54.0", learning="4.54.0")
        self.assertEqual(0, sv.main(args))

    def test_it_finds_the_modules_of_this_repository(self):
        # the four of #4169, found by the property; a core release would refuse each of them if it named another core
        poms = {pom.split("/")[1] for pom, _, _ in self.with_core("0.0.1")}
        self.assertLessEqual({"unbbayes.learning", "unbbayes.learning.incrementalLearning", "unbbayes.learning.mebn",
                              "unbbayes.simulation.montecarlo.sampling"}, poms)

    def with_core(self, core):
        """The problems of this repository's poms on a core release, if its core were ``core``."""
        root, project = Path(__file__).resolve().parents[2], sv._project
        with unittest.mock.patch.object(sv, "_project", lambda text: (project(text)[0], core)):
            return sv.core_version_problems(root, "release/0.0.1")


class FrozenNotesTest(unittest.TestCase):
    """``--check-frozen`` (#1556): RELEASE.txt sections a ``v*`` tag released stay as the tag has them."""

    RELEASED = ("UNBBAYES PLUGIN - SBN VERSION 0.1.4\r\n----\r\nBUG LIST\r\n1\t10\t\tA fix.\r\n\r\n"
                "UNBBAYES PLUGIN - SBN VERSION 0.1.3\r\n----\r\nBUG LIST\r\n1\t9\t\tAn older fix.\r\n")

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.git("init", "-q")
        self.folder = self.root / "modules" / "unbbayes.prs.sbn"
        self.folder.mkdir(parents=True)
        (self.folder / "pom.xml").write_text(
            "<project><artifactId>unbbayes.prs.sbn</artifactId><version>0.1.4-SNAPSHOT</version></project>\n")
        self.notes = self.folder / "RELEASE.txt"
        self.notes.write_bytes(self.RELEASED.encode())
        self.git("add", "-A")
        self.git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-qm", "release")
        self.git("tag", "v4.49.0")

    def tearDown(self):
        self.tmp.cleanup()

    def git(self, *args):
        sv.subprocess.run(["git", "-C", str(self.root), *args], check=True, capture_output=True)

    def changes(self, notes):
        self.notes.write_bytes(notes.encode())
        return sv.frozen_notes_changes(self.root, "v4.49.0")

    def test_unchanged_notes_pass(self):
        self.assertEqual([], self.changes(self.RELEASED))

    def test_line_endings_and_trailing_blanks_do_not_count(self):
        self.assertEqual([], self.changes(self.RELEASED.replace("\r\n", "  \n") + "\n\n"))

    def test_entry_added_under_a_released_header_fails(self):
        # the #1556 case: the pom said 0.1.4-SNAPSHOT at the tag, and the release shipped 0.1.4
        notes = self.RELEASED.replace("A fix.\r\n", "A fix.\r\n2\t11\t\tA later fix.\r\n")
        self.assertEqual([("modules/unbbayes.prs.sbn/RELEASE.txt", "0.1.4", "changed")], self.changes(notes))

    def test_relabelled_or_removed_section_fails(self):
        notes = self.RELEASED.replace("VERSION 0.1.4", "VERSION 0.1.5")
        self.assertEqual([("modules/unbbayes.prs.sbn/RELEASE.txt", "0.1.4", "removed")], self.changes(notes))
        self.notes.unlink()
        self.assertEqual(2, len(sv.frozen_notes_changes(self.root, "v4.49.0")))

    def test_new_section_above_is_free(self):
        notes = "UNBBAYES PLUGIN - SBN VERSION 0.2.0\r\n----\r\nFEATURE LIST\r\n1\t12\t\tNew.\r\n\r\n" + self.RELEASED
        self.assertEqual([], self.changes(notes))

    def test_section_ahead_of_the_released_number_is_free(self):
        # notes written ahead of the release (0.2.0 at the tag, while 0.1.4 shipped) may still change
        ahead = "UNBBAYES PLUGIN - SBN VERSION 0.2.0\r\n----\r\nFEATURE LIST\r\n"
        self.notes.write_bytes((ahead + self.RELEASED).encode())
        self.git("add", "-A")
        self.git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-qm", "ahead")
        self.git("tag", "-f", "v4.49.0")
        self.assertEqual([], self.changes(ahead + "1\t12\t\tNew.\r\n\r\n" + self.RELEASED))

    def test_exception_is_honoured_and_a_stale_one_fails(self):
        notes = self.RELEASED.replace("An older fix.", "An older fix, reworded.")
        self.notes.write_bytes(notes.encode())
        err = io.StringIO()
        key = ("modules/unbbayes.prs.sbn/RELEASE.txt", "0.1.3")
        self.assertEqual(1, sv.check_frozen(self.root, "v4.49.0", {}, err))
        self.assertIn("the 0.1.3 section, released in v4.49.0, was changed", err.getvalue())
        self.assertEqual(0, sv.check_frozen(self.root, "v4.49.0", {key: "known"}, io.StringIO(),
                                            exceptions_tag="v4.49.0"))
        self.notes.write_bytes(self.RELEASED.encode())
        err = io.StringIO()
        self.assertEqual(1, sv.check_frozen(self.root, "v4.49.0", {key: "known"}, err, exceptions_tag="v4.49.0"))
        self.assertIn("no longer differs", err.getvalue())

    def test_exceptions_of_an_older_tag_are_ignored_with_a_warning(self):
        # the review's case: once v4.50.0 is tagged, the edited sections are what it released, so
        # nothing differs; the v4.49.0 lines must not turn main red as stale
        self.changes(self.RELEASED.replace("An older fix.", "An older fix, reworded."))
        self.git("add", "-A")
        self.git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-qm", "next release")
        self.git("tag", "v4.50.0")
        key = ("modules/unbbayes.prs.sbn/RELEASE.txt", "0.1.3")
        err = io.StringIO()
        self.assertEqual(0, sv.check_frozen(self.root, "v4.50.0", {key: "known"}, err, exceptions_tag="v4.49.0"))
        self.assertIn("found against v4.49.0, not v4.50.0", err.getvalue())
        self.assertNotIn("error", err.getvalue())
        # a real change after the new tag still fails, the old exception does not cover it
        self.changes(self.RELEASED.replace("An older fix.", "Reworded again."))
        self.assertEqual(1, sv.check_frozen(self.root, "v4.50.0", {key: "known"}, io.StringIO(),
                                            exceptions_tag="v4.49.0"))

    def test_exceptions_file_keeps_issue_numbers_and_needs_its_tag(self):
        path = self.root / "exceptions.txt"
        path.write_text("# a comment\ntag v4.49.0\nmodules/x/RELEASE.txt 1.0.4 relabelled (#2060)\n")
        self.assertEqual(("v4.49.0", {("modules/x/RELEASE.txt", "1.0.4"): "relabelled (#2060)"}),
                         sv.read_frozen_exceptions(path))
        path.write_text("modules/x/RELEASE.txt 1.0.4 relabelled\n")
        with self.assertRaises(ValueError):
            sv.read_frozen_exceptions(path)

    def test_main_picks_the_newest_final_tag(self):
        self.git("tag", "v4.50.0-rc1")
        self.assertEqual("v4.49.0", sv.latest_release_tag(self.root))
        versions = self.root / "versions.txt"
        versions.write_text("unbbayes.prs.sbn 0.1.5\n")
        empty = self.root / "none.txt"
        self.assertEqual(0, sv.main([str(versions), "--root", str(self.root), "--check-frozen",
                                     "--exceptions", str(empty)]))
        self.changes(self.RELEASED.replace("A fix.", "A fix, edited."))
        with unittest.mock.patch("sys.stderr", io.StringIO()):
            self.assertEqual(1, sv.main([str(versions), "--root", str(self.root), "--check-frozen",
                                         "--exceptions", str(empty)]))

    # --- a product tag that shipped only some plug-ins (#2289) ---

    def add_plugin(self, folder_name, artifact, version, notes):
        """Add a second plug-in to the repository and move the tag ``plugins-v4.49.0-p1`` onto it."""
        folder = self.root / "modules" / folder_name
        folder.mkdir(parents=True)
        (folder / "pom.xml").write_text(
            f"<project><artifactId>{artifact}</artifactId><version>{version}-SNAPSHOT</version></project>\n")
        (folder / "RELEASE.txt").write_bytes(notes.encode())
        self.git("add", "-A")
        self.git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-qm", "second plug-in")
        self.git("tag", "-f", "plugins-v4.49.0-p1")
        return folder / "RELEASE.txt"

    MLN = "UNBBAYES PLUGIN - MLN VERSION 1.0.6\r\n----\r\nBUG LIST\r\n1\t3\t\tA fix.\r\n"
    ASSETS = ["SHA256SUMS.txt", "unbbayes.prs.mln-1.0.6-dist.zip"]

    def test_assets_name_the_shipped_plugins(self):
        self.assertEqual({"unbbayes.prs.mebn": "1.20.20", "unbbayes.gui.mebn.ontology.protege": "1.2.13"},
                         sv.shipped_from_assets(["SHA256SUMS.txt", "unbbayes-4.49.0.zip",
                                                 "unbbayes.prs.mebn-1.20.20-dist.zip",
                                                 "unbbayes.gui.mebn.ontology.protege-1.2.13-dist.zip"]))

    def test_core_tags_and_product_tags(self):
        self.assertTrue(sv.is_core_tag("v4.49.0"))
        for tag in ("plugins-v4.49.0-p1", "mcp-v1.2.1", "v4.50.0-rc1"):
            self.assertFalse(sv.is_core_tag(tag), tag)

    def test_plugin_the_tag_did_not_ship_is_not_frozen(self):
        # plugins-v4.49.0-p1 shipped mln only: sbn's released-looking section may change (the false positive)
        self.add_plugin("unbbayes.prs.mln", "unbbayes.prs.mln", "1.0.6", self.MLN)
        self.notes.write_bytes(self.RELEASED.replace("VERSION 0.1.4", "VERSION 0.1.5").encode())
        shipped = sv.shipped_from_assets(self.ASSETS)
        self.assertEqual([], sv.frozen_notes_changes(self.root, "plugins-v4.49.0-p1", shipped))
        # without the shipped list (a core tag's rule) the same change is reported
        self.assertEqual([("modules/unbbayes.prs.sbn/RELEASE.txt", "0.1.4", "removed")],
                         sv.frozen_notes_changes(self.root, "plugins-v4.49.0-p1"))

    def test_plugin_the_tag_shipped_stays_frozen(self):
        mln = self.add_plugin("unbbayes.prs.mln", "unbbayes.prs.mln", "1.0.6", self.MLN)
        mln.write_bytes(self.MLN.replace("A fix.", "A fix, reworded.").encode())
        self.assertEqual([("modules/unbbayes.prs.mln/RELEASE.txt", "1.0.6", "changed")],
                         sv.frozen_notes_changes(self.root, "plugins-v4.49.0-p1",
                                                 sv.shipped_from_assets(self.ASSETS)))

    def test_main_reads_the_shipped_list_for_a_product_tag(self):
        self.add_plugin("unbbayes.prs.mln", "unbbayes.prs.mln", "1.0.6", self.MLN)
        self.notes.write_bytes(self.RELEASED.replace("VERSION 0.1.4", "VERSION 0.1.5").encode())
        versions, shipped = self.root / "versions.txt", self.root / "assets.txt"
        versions.write_text("")
        shipped.write_text("\n".join(self.ASSETS) + "\n")
        args = [str(versions), "--root", str(self.root), "--check-frozen", "--tag", "plugins-v4.49.0-p1",
                "--exceptions", str(self.root / "none.txt")]
        self.assertEqual(0, sv.main(args + ["--shipped", str(shipped)]))
        # no shipped list and no readable release: it fails and says how to give the list
        with unittest.mock.patch.object(sv, "release_assets", return_value=None), \
                unittest.mock.patch("sys.stderr", new_callable=io.StringIO) as err:
            self.assertEqual(1, sv.main(args))
        self.assertIn("--shipped", err.getvalue())

    def test_a_draft_release_counts_as_not_published(self):
        # web-v1.1.0 was a draft whose tag existed: a pull request's token can't see a draft, gh says "release not
        # found", and frozen-notes failed on every PR. Not published means nothing is frozen, said in one line.
        gone = subprocess.CompletedProcess([], 1, stdout="", stderr="release not found\n")
        with unittest.mock.patch.object(sv.subprocess, "run", return_value=gone), \
                unittest.mock.patch("sys.stdout", new_callable=io.StringIO) as out:
            self.assertEqual([], sv.release_assets(self.root, "web-v1.1.0"))
        self.assertIn("web-v1.1.0", out.getvalue())
        self.assertIn("not published", out.getvalue())
        # any other failure still can't be read: the check must not pass because GitHub was out of reach
        for stderr in ("HTTP 403: API rate limit exceeded", "non-200 OK status code: 401 Unauthorized", ""):
            failed = subprocess.CompletedProcess([], 1, stdout="", stderr=stderr)
            with unittest.mock.patch.object(sv.subprocess, "run", return_value=failed):
                self.assertIsNone(sv.release_assets(self.root, "web-v1.1.0"))
        listed = subprocess.CompletedProcess([], 0, stdout="a-1.0.0-dist.zip\nSHA256SUMS\n", stderr="")
        with unittest.mock.patch.object(sv.subprocess, "run", return_value=listed):
            self.assertEqual(["a-1.0.0-dist.zip", "SHA256SUMS"], sv.release_assets(self.root, "x-v1.0.0"))

    def test_main_passes_at_a_product_tag_whose_release_is_a_draft(self):
        self.git("tag", "web-v1.1.0")
        versions = self.root / "versions.txt"
        versions.write_text("")
        real = subprocess.run

        def run(cmd, *a, **k):
            if cmd[:3] == ["gh", "release", "view"]:
                return subprocess.CompletedProcess(cmd, 1, stdout="", stderr="release not found\n")
            return real(cmd, *a, **k)

        with unittest.mock.patch.object(sv.subprocess, "run", side_effect=run), \
                unittest.mock.patch("sys.stdout", new_callable=io.StringIO) as out:
            self.assertEqual(0, sv.main([str(versions), "--root", str(self.root), "--check-frozen", "--tag",
                                         "web-v1.1.0", "--exceptions", str(self.root / "none.txt")]))
        self.assertIn("counts as not published", out.getvalue())

    def test_a_tag_with_no_module_zips_says_nothing_is_frozen(self):
        # #2356: an mcp-v* or web-v* tag publishes no -dist.zip; the check says so instead of passing silently
        self.git("tag", "mcp-v1.2.1")
        versions, assets = self.root / "versions.txt", self.root / "assets.txt"
        versions.write_text("")
        assets.write_text("SHA256SUMS\nunbbayes-mcp-1.2.1.zip\nunbbayes-mcp-1.2.1.mcpb\n")
        with unittest.mock.patch("sys.stdout", new_callable=io.StringIO) as out:
            self.assertEqual(0, sv.main([str(versions), "--root", str(self.root), "--check-frozen", "--tag",
                                         "mcp-v1.2.1", "--shipped", str(assets),
                                         "--exceptions", str(self.root / "none.txt")]))
        self.assertIn("mcp-v1.2.1 published no module ZIPs (-dist.zip); nothing is frozen at it", out.getvalue())

    def test_the_cores_dist_zip_freezes_the_cores_notes(self):
        # #2356: learning-v1.15.0 publishes unbbayes-4.49.0-dist.zip, so the core's notes up to 4.49.0 are frozen
        core = ("UNBBAYES VERSION 4.49.0\r\n----\r\nBUG LIST\r\n1\t1\t\tA fix.\r\n")
        (self.root / "pom.xml").write_text("<project><artifactId>unbbayes</artifactId><version>4.49.0</version>"
                                           "</project>\n")
        (self.root / "RELEASE.txt").write_bytes(core.encode())
        self.git("add", "-A")
        self.git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-qm", "core")
        self.git("tag", "learning-v1.15.0")
        (self.root / "RELEASE.txt").write_bytes(core.replace("A fix.", "A fix, reworded.").encode())
        shipped = sv.shipped_from_assets(["unbbayes-4.49.0-dist.zip", "unbbayes.learning-1.15.0-dist.zip"])
        self.assertEqual({"unbbayes": "4.49.0", "unbbayes.learning": "1.15.0"}, shipped)
        self.assertEqual([("RELEASE.txt", "4.49.0", "changed")],
                         sv.frozen_notes_changes(self.root, "learning-v1.15.0", shipped))

    def test_exceptions_file_lines_are_well_formed(self):
        tag, exceptions = sv.read_frozen_exceptions(sv.FROZEN_EXCEPTIONS)
        self.assertRegex(tag or "", r"^v\d+(\.\d+)*$")
        root = Path(__file__).resolve().parents[2]
        for path, version in exceptions:
            self.assertTrue((root / path).is_file(), path)
            self.assertRegex(version, r"^\d+(\.\d+)*$")


class FrozenAtTheCutTest(unittest.TestCase):
    """``--check-frozen --target`` (#3170): a release branch may keep the notes it was cut with, and may not edit them.

    ``plugins-v4.50.0-p3`` was cut from main before v4.51.0 and tagged after it, so its unfinished 4.51.0 section
    differed from the released one, and its Build failed."""

    OLD = "UNBBAYES VERSION 4.51.0\n----\nBUG LIST\n1\t1\t\tA released fix.\n"
    DRAFT = "UNBBAYES VERSION 4.51.1\n----\nBUG LIST\n1\t2\t\tA fix.\n\n"
    FINAL = DRAFT.replace("A fix.\n", "A fix.\n2\t3\t\tA fix after the cut.\n")

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name, "repo")
        self.root.mkdir()
        self.git("init", "-q", "-b", "main")
        self.commit("4.51.0", self.OLD)
        self.git("tag", "v4.51.0")
        # main goes on to 4.52.0, with a 4.51.1 section that isn't finished; the plug-ins branch is cut there
        self.commit("4.52.0-SNAPSHOT", self.DRAFT + self.OLD)
        self.cut = self.git("rev-parse", "HEAD")
        self.git("checkout", "-q", "-b", "release/plugins-4.51.0-p4")
        self.commit("4.52.0-SNAPSHOT", self.DRAFT + self.OLD, "a commit of the branch's own")
        # then 4.51.1 is released, from a branch that starts at v4.51.0, and main takes its final notes
        self.git("checkout", "-q", "-b", "release/4.51.1", "v4.51.0")
        self.commit("4.51.1", self.FINAL + self.OLD)
        self.git("tag", "v4.51.1")
        self.git("checkout", "-q", "main")
        self.commit("4.52.0-SNAPSHOT", self.FINAL + self.OLD, "the final notes")
        for branch in ("main", "release/plugins-4.51.0-p4", "release/4.51.1"):
            self.git("update-ref", f"refs/remotes/origin/{branch}", branch)

    def git(self, *args, root=None):
        done = subprocess.run(["git", "-C", str(root or self.root), "-c", "user.name=t", "-c", "user.email=t@example.org",
                               *args], check=True, capture_output=True, text=True)
        return done.stdout.strip()

    def commit(self, version, notes, message="notes"):
        self.write(notes)
        (self.root / "pom.xml").write_text(f"<project><artifactId>unbbayes</artifactId><version>{version}</version></project>\n")
        self.git("add", "-A")
        self.git("commit", "-q", "--allow-empty", "-m", message)

    def write(self, notes):
        (self.root / "RELEASE.txt").write_text(notes)

    def check(self, target, tag="v4.51.1", root=None):
        """The exit code, and what was printed: notes, then errors and warnings."""
        out, err = io.StringIO(), io.StringIO()
        code = sv.check_frozen(root or self.root, tag, {}, err, target=target, out=out)
        return code, out.getvalue(), err.getvalue()

    def on_plugins_branch(self):
        self.git("checkout", "-q", "release/plugins-4.51.0-p4")

    def test_a_branch_cut_with_unfinished_notes_passes_after_the_core_tag(self):
        self.on_plugins_branch()
        code, out, err = self.check("refs/heads/release/plugins-4.51.0-p4")
        self.assertEqual((0, ""), (code, err))
        self.assertEqual(1, len(out.splitlines()), out)
        self.assertIn("RELEASE.txt: the 4.51.1 section", out)
        self.assertIn(self.cut[:9], out)

    def test_its_tag_passes_too(self):
        self.on_plugins_branch()
        self.git("tag", "plugins-v4.51.0-p4")
        self.assertEqual(0, self.check("refs/tags/plugins-v4.51.0-p4")[0])

    def test_a_section_missing_since_the_cut_passes(self):
        # cut before anybody wrote a 4.51.1 section
        self.git("checkout", "-q", "-b", "release/learning-1.18.0", "v4.51.0")
        self.git("update-ref", "refs/remotes/origin/release/learning-1.18.0", "HEAD")
        code, out, _ = self.check("release/learning-1.18.0")
        self.assertEqual(0, code)
        self.assertIn("the 4.51.1 section", out)

    def test_an_edit_on_the_branch_fails(self):
        self.on_plugins_branch()
        for notes in (self.DRAFT.replace("A fix.", "Another fix.") + self.OLD,  # neither the cut's nor the tag's
                      self.DRAFT + self.OLD.replace("A released fix.", "Reworded."),
                      self.OLD):  # the 4.51.1 section removed
            with self.subTest(notes=notes):
                self.write(notes)
                code, _, err = self.check("release/plugins-4.51.0-p4")
                self.assertEqual(1, code)
                self.assertIn("error: RELEASE.txt: the 4.51", err)

    def test_main_and_pull_requests_into_main_stay_strict(self):
        self.on_plugins_branch()
        for target in ("refs/heads/main", "main", "refs/pull/1/merge", None):
            with self.subTest(target=target):
                code, out, err = self.check(target)
                self.assertEqual((1, ""), (code, out))
                self.assertIn("the 4.51.1 section, released in v4.51.1, was changed", err)

    def test_a_patch_branch_that_starts_at_a_tag(self):
        self.git("checkout", "-q", "release/4.51.1")
        self.assertEqual((0, "", ""), self.check("release/4.51.1", "v4.51.0"))
        self.write(self.FINAL + self.OLD.replace("A released fix.", "Reworded."))
        code, _, err = self.check("release/4.51.1", "v4.51.0")
        self.assertEqual(1, code)
        self.assertIn("the 4.51.0 section, released in v4.51.0, was changed", err)

    def test_without_the_cut_it_is_strict_and_says_so(self):
        self.on_plugins_branch()
        self.git("update-ref", "-d", "refs/remotes/origin/main")
        code, out, err = self.check("release/plugins-4.51.0-p4")
        self.assertEqual((1, ""), (code, out))
        self.assertIn("can't find where release/plugins-4.51.0-p4 was cut from main", err)

    def test_a_shallow_checkout_asks_github_and_fetches_only_the_cut(self):
        self.git("config", "uploadpack.allowAnySHA1InWant", "true")
        ci = Path(self.tmp.name, "ci")
        subprocess.run(["git", "clone", "-q", "--depth=1", "--no-tags", "--branch", "release/plugins-4.51.0-p4",
                        self.root.as_uri(), str(ci)], check=True, capture_output=True)
        self.git("fetch", "-q", "--no-tags", "--depth=1", "origin", "+refs/tags/v4.51.1:refs/tags/v4.51.1", root=ci)
        with unittest.mock.patch.object(sv, "merge_base_on_github", return_value=self.cut) as ask:
            code, out, err = self.check("refs/heads/release/plugins-4.51.0-p4", root=ci)
        self.assertEqual((0, ""), (code, err))
        self.assertEqual("release/plugins-4.51.0-p4", ask.call_args[0][1])
        self.assertEqual("3", self.git("rev-list", "--all", "--count", self.cut, root=ci),
                         "the branch, the tag and the cut, each without its history")
        # GitHub can't be asked, or names a commit that can't be fetched
        for answer in (None, "0" * 40):
            with self.subTest(answer=answer), \
                    unittest.mock.patch.object(sv, "merge_base_on_github", return_value=answer):
                code, _, err = self.check("refs/heads/release/plugins-4.51.0-p4", root=ci)
                self.assertEqual(1, code)
                self.assertIn("can't find where", err)

    def test_github_is_asked_only_when_a_section_differs(self):
        with unittest.mock.patch.object(sv, "find_cut") as find:
            self.assertEqual(0, self.check("release/4.52.0")[0])
        find.assert_not_called()


class ShippedNotesTest(unittest.TestCase):
    """``--check-shipped-notes`` (#2319): every current and every shipped module version has a RELEASE.txt section."""

    NOTES = ("UNBBAYES PLUGIN - SBN VERSION 0.2.0\r\n----\r\nFEATURE LIST\r\n1\t1\t\tNew.\r\n\r\n"
             "UNBBAYES PLUGIN - SBN VERSION 0.1.3\r\n----\r\nBUG LIST\r\n1\t9\t\tA fix.\r\n")

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        # the SBN layout: the notes beside the module's parent pom, the plug-in's pom a folder below
        self.module = self.root / "modules" / "unbbayes.prs.sbn"
        (self.module / "plugin").mkdir(parents=True)
        (self.module / "pom.xml").write_text("<project><artifactId>unbbayes.prs.sbn</artifactId>"
                                             "<version>0.2.0</version></project>\n")
        (self.module / "plugin" / "pom.xml").write_text("<project><artifactId>unbbayes.prs.sbn.plugin</artifactId>"
                                                        "<version>0.2.0</version></project>\n")
        (self.module / "RELEASE.txt").write_bytes(self.NOTES.encode())

    def tearDown(self):
        self.tmp.cleanup()

    def missing(self, versions, records):
        return sv.missing_notes_sections(self.root, versions, sv.shipped_module_versions(records))

    def test_every_version_has_a_section(self):
        self.assertEqual([], self.missing({"unbbayes.prs.sbn.plugin": "0.2.0"},
                                          [("v4.49.0", "unbbayes.prs.sbn.plugin-0.1.3-dist.zip")]))

    def test_the_model_editor_has_mebns_notes(self):
        mebn, editor = self.root / "modules" / "unbbayes.prs.mebn", self.root / "modules" / "unbbayes.prs.mebn.editor"
        for folder, artifact in ((mebn, "unbbayes.prs.mebn"), (editor, "unbbayes.prs.mebn.editor")):
            folder.mkdir()
            (folder / "pom.xml").write_text(f"<project><artifactId>{artifact}</artifactId><version>2.0.0</version></project>\n")
        (mebn / "RELEASE.txt").write_bytes(b"UNBBAYES PLUGIN - MEBN VERSION 2.0.0\r\n----\r\n")
        self.assertEqual([], self.missing({"unbbayes.prs.mebn.editor": "2.0.0"}, []))

    def test_current_version_without_a_section_fails(self):
        self.assertEqual([("modules/unbbayes.prs.sbn", "unbbayes.prs.sbn.plugin", "0.2.1", "current")],
                         self.missing({"unbbayes.prs.sbn.plugin": "0.2.1"}, []))

    def test_shipped_version_without_a_section_fails(self):
        # the #2318 case: v4.49.0 shipped 0.1.4, and the notes go from 0.1.3 to 0.2.0
        self.assertEqual([("modules/unbbayes.prs.sbn", "unbbayes.prs.sbn.plugin", "0.1.4", "shipped in v4.49.0")],
                         self.missing({"unbbayes.prs.sbn.plugin": "0.2.0"},
                                      [("v4.49.0", "unbbayes.prs.sbn.plugin-0.1.4-dist.zip"),
                                       ("v4.49.0", "unbbayes.prs.sbn.plugin-0.1.3-dist.zip")]))

    def test_current_and_shipped_are_one_line(self):
        self.assertEqual([("modules/unbbayes.prs.sbn", "unbbayes.prs.sbn.plugin", "0.1.4",
                           "current; shipped in plugins-v4.49.0-p1, v4.49.0")],
                         self.missing({"unbbayes.prs.sbn.plugin": "0.1.4"},
                                      [("v4.49.0", "unbbayes.prs.sbn.plugin-0.1.4-dist.zip"),
                                       ("plugins-v4.49.0-p1", "unbbayes.prs.sbn.plugin-0.1.4-dist.zip")]))

    def test_core_tags_before_v4_49_0_are_left_out_by_default(self):
        old = [("v4.48.85", "unbbayes.prs.sbn.plugin-0.1.2-dist.zip")]
        self.assertEqual([], self.missing({}, old))
        self.assertEqual([("modules/unbbayes.prs.sbn", "unbbayes.prs.sbn.plugin", "0.1.2", "shipped in v4.48.85")],
                         sv.missing_notes_sections(self.root, {}, sv.shipped_module_versions(old, since=None)))

    def test_releases_published_before_the_baseline_are_left_out(self):
        # the Uber TL's baseline (#2319): v4.49.0 or later; a product release published before it isn't checked
        rows = [["learning-v1.14.11", "2026-12-14T00:57:42Z", "unbbayes.learning-1.14.11-dist.zip"],
                ["v4.49.0", "2026-12-14T07:12:20Z", "unbbayes.learning-1.14.12-dist.zip"],
                ["mcp-v1.2.1", "2026-12-16T20:53:49Z", "unbbayes-mcp-1.2.1.zip"]]
        self.assertEqual([("v4.49.0", "unbbayes.learning-1.14.12-dist.zip"), ("mcp-v1.2.1", "unbbayes-mcp-1.2.1.zip")],
                         sv.assets_since(rows, "v4.49.0"))
        self.assertEqual(3, len(sv.assets_since(rows, None)))
        self.assertEqual(3, len(sv.assets_since(rows, "v9.0.0")))  # an unknown baseline keeps everything

    def test_a_release_is_not_asked_for_a_newer_published_version(self):
        # #2856, #3065: the release carries 0.2.0, and 0.2.1 was published on its own before the release's tag
        records = sv.shipped_module_versions([("sbn-v0.2.1", "unbbayes.prs.sbn.plugin-0.2.1-dist.zip")])
        versions, skipped = {"unbbayes.prs.sbn.plugin": "0.2.0"}, []
        self.assertEqual([], sv.missing_notes_sections(self.root, versions, records, True, skipped))
        self.assertEqual(1, len(skipped))
        self.assertIn("unbbayes.prs.sbn.plugin 0.2.1 (shipped in sbn-v0.2.1) needs no section", skipped[0])
        # not on a release: still asked for
        self.assertEqual(1, len(sv.missing_notes_sections(self.root, versions, records)))

    def test_a_release_is_still_asked_for_an_older_published_version(self):
        records = sv.shipped_module_versions([("v4.49.0", "unbbayes.prs.sbn.plugin-0.1.4-dist.zip")])
        self.assertEqual([("modules/unbbayes.prs.sbn", "unbbayes.prs.sbn.plugin", "0.1.4", "shipped in v4.49.0")],
                         sv.missing_notes_sections(self.root, {"unbbayes.prs.sbn.plugin": "0.2.0"}, records, True))

    def test_main_reads_the_target_for_shipped_notes(self):
        # #3065: MEBN 1.23.1, published after release/mebn-learning-0.2.0 was cut, turned that branch red. The assistant has no list of
        # its own modules, so it is asked for every module
        releases = ("release/4.51.0", "refs/heads/release/4.51.0", "refs/tags/v4.51.0",
                    "release/assistant-0.2.0", "refs/heads/release/assistant-0.2.0", "refs/tags/assistant-v0.2.0")
        newer, older = "sbn-v0.2.1 unbbayes.prs.sbn.plugin-0.2.1-dist.zip\n", "v4.49.0 unbbayes.prs.sbn.plugin-0.1.4-dist.zip\n"
        for target in releases:
            code, out, err = self.run_main("0.2.0", newer, target)
            self.assertEqual((0, ""), (code, err), target)
            self.assertIn("note: unbbayes.prs.sbn.plugin 0.2.1 (shipped in sbn-v0.2.1) needs no section", out)
            # an older published version, and the one the branch carries, are still asked for
            code, _, err = self.run_main("0.2.0", newer + older, target)
            self.assertEqual(1, code, target)
            self.assertIn("no section for unbbayes.prs.sbn.plugin 0.1.4", err)
            self.assertNotIn("0.2.1", err)
            code, _, err = self.run_main("0.2.2", newer, target)
            self.assertEqual(1, code, target)
            self.assertIn("no section for unbbayes.prs.sbn.plugin 0.2.2 (current)", err)
        for target in ("main", "refs/heads/main", "feature/release", "3065/merge"):
            code, out, err = self.run_main("0.2.0", newer, target)
            self.assertEqual((1, ""), (code, out), target)
            self.assertIn("no section for unbbayes.prs.sbn.plugin 0.2.1", err)

    def test_a_products_release_is_asked_for_its_own_modules_only(self):
        # #3279: release/mebn-1.23.2 was red for the notes of Learning 0.2.0, which it doesn't ship
        shipped = "v4.49.0 unbbayes.prs.sbn.plugin-0.1.4-dist.zip\n"
        for target in ("release/mebn-1.23.2", "refs/heads/release/mebn-1.23.2", "refs/tags/mebn-v1.23.2", "release/web-1.2.0",
                       "refs/tags/mcp-v1.3.0", "release/mebn-learning-0.3.0", "refs/tags/mebn-learning-v0.3.0"):
            self.assertEqual((0, "", ""), self.run_main("0.2.2", shipped, target), target)
        # main, a core release and the plug-ins release, whose module it is, still ask; so does a product without a list
        for target in ("main", "refs/heads/main", "release/4.52.0", "refs/tags/v4.52.0", "release/plugins-4.51.0-p1",
                       "refs/tags/plugins-v4.51.0-p1", "release/assistant-0.2.0"):
            code, _, err = self.run_main("0.2.2", shipped, target)
            self.assertEqual(1, code, target)
            self.assertIn("no section for unbbayes.prs.sbn.plugin 0.2.2 (current)", err, target)
            self.assertIn("no section for unbbayes.prs.sbn.plugin 0.1.4", err, target)

    def run_main(self, version, assets, target):
        """``(exit code, stdout, stderr)`` of ``--check-shipped-notes --target``, with ``version`` in versions.txt."""
        versions, records = self.root / "versions.txt", self.root / "assets.txt"
        versions.write_text(f"unbbayes.prs.sbn.plugin {version}\n")
        records.write_text(assets)
        with unittest.mock.patch("sys.stderr", new_callable=io.StringIO) as err, \
                unittest.mock.patch("sys.stdout", new_callable=io.StringIO) as out:
            code = sv.main([str(versions), "--root", str(self.root), "--check-shipped-notes",
                            "--shipped-all", str(records), "--target", target])
        return code, out.getvalue(), err.getvalue()

    def test_release_names(self):
        for ref in ("release/web-1.1.0", "refs/heads/release/4.51.0", "release/plugins-4.50.0-p3-commit", "v4.51.0", "refs/tags/v4.51.0-rc1",
                    "refs/tags/mcp-v1.2.3", "refs/tags/web-v1.1.0", "refs/tags/learning-v1.15.0", "refs/tags/plugins-v4.49.0-p1",
                    "refs/tags/assistant-v0.1.0", "refs/tags/mebn-learning-v0.2.0"):
            self.assertTrue(sv.is_release(ref), ref)
        for ref in (None, "", "main", "refs/heads/main", "release/", "refs/heads/v4.51.0", "fix/release/x", "refs/tags/nightly"):
            self.assertFalse(sv.is_release(ref), ref)

    def test_a_module_with_no_notes_fails(self):
        other = self.root / "modules" / "unbbayes.prs.other"
        other.mkdir()
        (other / "pom.xml").write_text("<project><artifactId>unbbayes.prs.other</artifactId></project>\n")
        self.assertEqual([("modules/unbbayes.prs.other", "unbbayes.prs.other", "1.0.0", "no RELEASE.txt")],
                         self.missing({"unbbayes.prs.other": "1.0.0"}, []))

    def test_module_zips_only(self):
        records = [("v4.49.0", "unbbayes-4.49.0.zip"), ("learning-v1.15.0", "unbbayes-4.49.0-dist.zip"),
                   ("v4.49.0", "unbbayes.prs.mebn-1.20.20-dist.zip"), ("mcp-v1.2.1", "unbbayes-mcp-1.2.1.zip"),
                   ("web-v1.0.0", "unbbayes-web-1.0.0-compose.zip"), ("v4.49.0", "SHA256SUMS.txt")]
        self.assertEqual({"unbbayes": {"4.49.0": ["v4.49.0", "learning-v1.15.0"]},
                          "unbbayes.prs.mebn": {"1.20.20": ["v4.49.0"]}}, sv.shipped_module_versions(records))

    def test_main_reads_a_records_file(self):
        versions, records = self.root / "versions.txt", self.root / "assets.txt"
        versions.write_text("unbbayes.prs.sbn.plugin 0.2.0\n")
        records.write_text("v4.49.0 unbbayes.prs.sbn.plugin-0.1.4-dist.zip\n")
        args = [str(versions), "--root", str(self.root), "--check-shipped-notes", "--shipped-all", str(records)]
        with unittest.mock.patch("sys.stderr", new_callable=io.StringIO) as err:
            self.assertEqual(1, sv.main(args))
        self.assertIn("no section for unbbayes.prs.sbn.plugin 0.1.4 (shipped in v4.49.0)", err.getvalue())
        records.write_text("v4.49.0 unbbayes.prs.sbn.plugin-0.1.3-dist.zip\n")
        self.assertEqual(0, sv.main(args))


class FrozenPullRequestTest(unittest.TestCase):
    """``--check-frozen-pr`` (#2444): a change may not edit a section frozen at a tag or on a cut release branch."""

    RELEASED = ("UNBBAYES PLUGIN - SBN VERSION 0.1.4\n----\nBUG LIST\n1\t10\t\tA fix.\n\n"
                "UNBBAYES PLUGIN - SBN VERSION 0.1.3\n----\nBUG LIST\n1\t9\t\tAn older fix.\n")
    NEW = "UNBBAYES PLUGIN - SBN VERSION 0.2.0\n----\nFEATURE LIST\n1\t12\t\tNew.\n\n"

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.git("init", "-q", "-b", "main")
        folder = self.root / "modules" / "unbbayes.prs.sbn"
        folder.mkdir(parents=True)
        (folder / "pom.xml").write_text(
            "<project><artifactId>unbbayes.prs.sbn</artifactId><version>0.1.4-SNAPSHOT</version></project>\n")
        self.notes = folder / "RELEASE.txt"
        self.notes.write_text(self.RELEASED)
        self.commit("release")
        self.git("tag", "v4.49.0")
        self.git("tag", "web-v1.0.0")  # a tag of a product with no module ZIP: freezes nothing
        self.assets = {"v4.49.0": None, "web-v1.0.0": ["SHA256SUMS", "unbbayes-web-1.0.0-compose.zip"]}
        self.base = "HEAD"

    def tearDown(self):
        self.tmp.cleanup()

    def git(self, *args):
        sv.subprocess.run(["git", "-C", str(self.root), *args], check=True, capture_output=True)

    def commit(self, message):
        self.git("add", "-A")
        self.git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-qm", message)

    def problems(self, notes, target=None):
        """Edit the notes after the base commit, then run the check the way CI does."""
        self.notes.write_text(notes)
        refs, errors = sv.frozen_refs(self.root, "v4.49.0", skip_branch=target,
                                      assets=lambda root, tag, repo: self.assets.get(tag))
        self.assertEqual([], errors)
        return sv.frozen_pr_problems(self.root, self.base, refs)

    def listed(self, *pairs):
        """An exceptions value as ``read_frozen_exceptions`` returns it: cases found against v4.49.0."""
        return ("v4.49.0", {(path, version): "relabelled after the tag" for path, version in pairs})

    PATH = "modules/unbbayes.prs.sbn/RELEASE.txt"

    def problems_with(self, notes, exceptions, skipped=None):
        self.notes.write_text(notes)
        refs, errors = sv.frozen_refs(self.root, "v4.49.0", assets=lambda root, tag, repo: self.assets.get(tag))
        self.assertEqual([], errors)
        return sv.frozen_pr_problems(self.root, self.base, refs, exceptions, skipped)

    def test_a_listed_pair_passes_and_is_reported(self):
        # #2321: the 0.1.4 section differs from v4.49.0, and exactly that path and version are listed
        skipped = []
        edited = self.RELEASED.replace("A fix.", "A fix.\n2\t11\t\tLate.")
        self.assertEqual([], self.problems_with(edited, self.listed((self.PATH, "0.1.4")), skipped))
        self.assertEqual(1, len(skipped))
        self.assertIn("0.1.4 section differs from v4.49.0", skipped[0])

    def test_an_unlisted_version_of_a_listed_file_still_fails(self):
        edited = self.RELEASED.replace("An older fix.", "An older fix, reworded.")
        found = self.problems_with(edited, self.listed((self.PATH, "0.1.4")))
        self.assertEqual(1, len(found))
        self.assertIn("0.1.3 section, released in v4.49.0", found[0])

    def test_a_listed_path_with_another_version_does_not_cover_this_one(self):
        edited = self.RELEASED.replace("A fix.", "A fix, reworded.")
        found = self.problems_with(edited, self.listed((self.PATH, "0.1.2")))
        self.assertEqual(1, len(found))
        self.assertIn("0.1.4 section, released in v4.49.0", found[0])

    def test_a_pair_listed_against_another_tag_does_not_cover_this_one(self):
        edited = self.RELEASED.replace("A fix.", "A fix, reworded.")
        found = self.problems_with(edited, ("v4.48.85", {(self.PATH, "0.1.4"): "found against another tag"}))
        self.assertEqual(1, len(found))

    def test_editing_a_frozen_section_fails_and_names_the_tag(self):
        found = self.problems(self.RELEASED.replace("A fix.", "A fix.\n2\t11\t\tLate."))
        self.assertEqual(1, len(found))
        self.assertIn("0.1.4 section, released in v4.49.0", found[0])
        self.assertIn("raise the module's version", found[0])

    def test_only_adding_a_new_section_passes(self):
        self.assertEqual([], self.problems(self.NEW + self.RELEASED))

    def test_an_edit_already_on_main_is_not_this_prs_fault(self):
        # main already differs from the tag (the edit merged earlier): a PR that does not touch it passes
        self.notes.write_text(self.RELEASED.replace("A fix.", "A fix, reworded."))
        self.commit("earlier edit")
        self.assertEqual([], self.problems(self.RELEASED.replace("A fix.", "A fix, reworded.") + "\n"))

    def cut_branch(self, name, notes):
        self.git("branch", name)
        self.git("checkout", "-q", name)
        self.notes.write_text(notes)
        self.commit("notes on the branch")
        self.git("checkout", "-q", "main")

    def test_a_cut_release_branch_freezes_the_section_of_the_release_it_ships(self):
        core = "UNBBAYES VERSION 4.50.0\n----\nBUG LIST\n1\t1\t\tA fix.\n"
        self.git("checkout", "-q", "-b", "release/4.50.0")
        (self.root / "pom.xml").write_text("<project><artifactId>unbbayes</artifactId><version>4.50.0-SNAPSHOT</version></project>\n")
        (self.root / "RELEASE.txt").write_text(core)
        self.commit("core notes on the branch")
        self.git("checkout", "-q", "main")
        (self.root / "pom.xml").write_text("<project><artifactId>unbbayes</artifactId><version>4.50.0-SNAPSHOT</version></project>\n")
        (self.root / "RELEASE.txt").write_text(core.replace("A fix.", "A draft fix."))
        self.commit("core notes on main, still a draft")
        self.base = "HEAD"
        (self.root / "RELEASE.txt").write_text(core.replace("A fix.", "A different fix."))
        refs, _ = sv.frozen_refs(self.root, "v4.49.0", assets=lambda r, t, repo: self.assets.get(t))
        found = sv.frozen_pr_problems(self.root, self.base, refs)
        self.assertEqual(1, len(found), found)
        self.assertIn("4.50.0 section, already on the cut release branch release/4.50.0", found[0])

    def test_a_plugins_in_progress_section_on_a_cut_core_branch_stays_free(self):
        # the Uber TL's case: release/4.50.0 carries learning's 1.16.0 section being written on main
        self.cut_branch("release/4.50.0", self.NEW + self.RELEASED)
        self.assertEqual([], self.problems(self.NEW.replace("New.", "New, and more.") + self.RELEASED))

    def test_a_branch_name_that_does_not_say_what_it_ships_freezes_nothing(self):
        self.cut_branch("release/next", self.NEW + self.RELEASED)
        self.assertEqual([], self.problems(self.NEW.replace("New.", "New, and more.") + self.RELEASED))

    def test_branch_release_names(self):
        self.assertEqual((None, "4.50.0"), sv.branch_release("release/4.50.0"))
        self.assertEqual(("web", "1.1.0"), sv.branch_release("release/web-1.1.0"))
        self.assertEqual(("mebn-learning", "0.2.0"), sv.branch_release("release/mebn-learning-0.2.0"))
        self.assertEqual(("plugins", "4.50.0-p3"), sv.branch_release("release/plugins-4.50.0-p3"))
        for name in ("release/next", "release/plugins-4.50.0-p3-commit", "release/plugins-4.50.0-p3-notes-commit",
                     "release/web-1.0.0-rc1", "release/4.50.0-commit", "release/4.50.0-p3", "release/plugins-p2-commit"):
            self.assertIsNone(sv.branch_release(name), name)
        self.assertFalse(sv.is_core_release("release/plugins-4.50.0-p3"))

    def cut_plugins_branch(self, version):
        """release/plugins-4.50.0-p3 with the 0.2.0 notes, and ``version`` in sbn's pom there; main has the same notes."""
        pom = self.notes.parent / "pom.xml"
        main_pom = pom.read_text()
        self.git("checkout", "-q", "-b", "release/plugins-4.50.0-p3")
        pom.write_text(main_pom.replace("0.1.4-SNAPSHOT", version))
        self.notes.write_text(self.NEW + self.RELEASED)
        self.commit("the plug-ins release")
        self.git("checkout", "-q", "main")
        self.notes.write_text(self.NEW + self.RELEASED)
        self.commit("0.2.0 on main")

    def test_a_cut_plugins_branch_freezes_the_final_versions_in_its_poms(self):
        self.cut_plugins_branch("0.2.0")
        edited = self.NEW.replace("New.", "New, and more.") + self.RELEASED
        found = self.problems(edited)
        self.assertEqual(1, len(found), found)
        self.assertIn("0.2.0 section, already on the cut release branch release/plugins-4.50.0-p3", found[0])
        self.assertEqual([], self.problems(edited, target="release/plugins-4.50.0-p3"))
        self.assertEqual([], self.problems(self.NEW.replace("0.2.0", "0.2.1") + self.NEW + self.RELEASED))

    def test_a_plugins_branch_with_snapshot_poms_freezes_nothing_yet(self):
        self.cut_plugins_branch("0.2.0-SNAPSHOT")
        self.assertEqual([], self.problems(self.NEW.replace("New.", "New, and more.") + self.RELEASED))

    def test_the_branch_a_pr_targets_is_skipped(self):
        self.git("branch", "release/4.50")
        self.assertEqual([], self.problems(self.NEW + self.RELEASED, target="release/4.50"))

    def test_a_product_tag_freezes_only_what_it_shipped(self):
        self.git("tag", "plugins-v4.49.0-p1")
        self.assets["plugins-v4.49.0-p1"] = ["unbbayes.prs.mln-1.0.6-dist.zip"]  # sbn not shipped: free
        found = self.problems(self.RELEASED.replace("A fix.", "A fix, reworded."))
        # only the core tag freezes it: the product tag, which did not ship sbn, is not named
        self.assertEqual(1, len(found), found)
        self.assertIn("released in v4.49.0", found[0])

    # ---- a core release branch that carries an older plug-in (#2856)

    def freeze_newer(self, kind):
        """The base has a 0.2.0 section, frozen on a cut branch or at a published product tag; the core carries 0.1.4."""
        if kind == "branch":
            self.cut_branch("release/sbn-0.2.0", self.NEW + self.RELEASED)
        self.notes.write_text(self.NEW + self.RELEASED)
        self.commit("0.2.0 on main")
        if kind == "tag":
            self.git("tag", "sbn-v0.2.0")
            self.assets["sbn-v0.2.0"] = ["unbbayes.prs.sbn-0.2.0-dist.zip"]

    def carried_problems(self, notes, carried="0.1.4", target="release/4.51.0"):
        self.notes.write_text(notes)
        refs, errors = sv.frozen_refs(self.root, "v4.49.0", skip_branch=target,
                                      assets=lambda root, tag, repo: self.assets.get(tag))
        self.assertEqual([], errors)
        skipped = []
        versions = {"unbbayes.prs.sbn": carried} if sv.is_core_release(target) else None
        return sv.frozen_pr_problems(self.root, self.base, refs, None, skipped, versions), skipped

    def test_a_core_release_may_drop_the_section_of_a_newer_plugin(self):
        for kind in ("branch", "tag"):
            with self.subTest(kind):
                self.tearDown()
                self.setUp()
                self.freeze_newer(kind)
                found, skipped = self.carried_problems(self.RELEASED)
                self.assertEqual([], found)
                self.assertEqual(1, len(skipped))
                self.assertIn("no 0.2.0 section", skipped[0])

    def test_the_same_removal_fails_on_main_and_on_a_product_branch(self):
        self.freeze_newer("tag")
        for target in ("main", "release/sbn-0.3.0", None):
            self.assertEqual(1, len(self.carried_problems(self.RELEASED, target=target)[0]), target)

    def test_a_core_release_may_not_edit_a_newer_frozen_section(self):
        self.freeze_newer("branch")
        found, skipped = self.carried_problems(self.NEW.replace("New.", "New, reworded.") + self.RELEASED)
        self.assertEqual((1, []), (len(found), skipped))

    def test_a_core_release_may_not_drop_the_carried_or_an_older_section(self):
        self.freeze_newer("branch")
        header = "UNBBAYES PLUGIN - SBN VERSION 0.1.3"
        older, carried = self.RELEASED[self.RELEASED.index(header):], self.RELEASED[:self.RELEASED.index(header)]
        for notes, version in ((older, "0.1.4"), (carried, "0.1.3")):
            found, _ = self.carried_problems(notes)
            self.assertEqual(1, len(found), found)
            self.assertIn(f"{version} section, released in v4.49.0", found[0])

    def test_a_core_release_that_carries_the_newer_version_may_not_drop_it(self):
        self.freeze_newer("branch")
        self.assertEqual(1, len(self.carried_problems(self.RELEASED, carried="0.2.0")[0]))

    def test_relabelling_a_newer_section_is_not_a_removal(self):
        self.freeze_newer("branch")
        self.assertEqual(1, len(self.carried_problems(self.NEW.replace("0.2.0", "0.1.4") + self.RELEASED)[0]))

    def test_a_newer_section_with_only_its_header_changed_is_not_a_removal(self):
        header, body = self.NEW.split("\n", 1)
        cases = {"relabelled to a version the file doesn't have": self.NEW.replace("0.2.0", "0.3.0"),
                 "only the header deleted": body,
                 "the header and one line deleted": body.replace("FEATURE LIST\n", ""),
                 "the entries moved into the carried section": self.RELEASED.replace("BUG LIST\n", "BUG LIST\n1\t12\t\tNew.\n", 1)}
        for kind in ("branch", "tag"):
            for name, notes in cases.items():
                with self.subTest(f"{kind}: {name}"):
                    self.tearDown()
                    self.setUp()
                    self.freeze_newer(kind)
                    found, skipped = self.carried_problems(notes if "moved" in name else notes + self.RELEASED)
                    self.assertIn("0.2.0 section", "".join(found))
                    self.assertEqual([], skipped)

    def test_a_removal_together_with_a_new_section_of_the_same_shape_passes(self):
        self.freeze_newer("branch")
        new = self.NEW.replace("0.2.0", "0.1.5").replace("12", "13").replace("New.", "Another.")
        self.assertEqual([], self.carried_problems(new + self.RELEASED)[0])

    def test_deleting_the_file_is_not_a_removal_of_one_section(self):
        self.freeze_newer("branch")
        self.notes.unlink()
        refs, _ = sv.frozen_refs(self.root, "v4.49.0", assets=lambda root, tag, repo: self.assets.get(tag))
        found = sv.frozen_pr_problems(self.root, self.base, refs, None, [], {"unbbayes.prs.sbn": "0.1.4"})
        self.assertEqual(3, len(found), found)

    def test_core_release_names(self):
        for ref in ("release/4.51.0", "refs/heads/release/4.51.0", "v4.51.0", "refs/tags/v4.51.0"):
            self.assertTrue(sv.is_core_release(ref), ref)
        for ref in (None, "", "main", "refs/heads/main", "release/mebn-1.23.1", "mebn-v1.23.1", "release/4.51.0-commit",
                    "refs/tags/v4.51.0-rc1", "docs-v4.51.0.1"):
            self.assertFalse(sv.is_core_release(ref), ref)

    def test_an_unreadable_release_is_an_error_not_a_pass(self):
        self.git("tag", "plugins-v4.49.0-p1")
        refs, errors = sv.frozen_refs(self.root, "v4.49.0", assets=lambda root, tag, repo: self.assets.get(tag))
        self.assertEqual(1, len(errors))
        self.assertIn("plugins-v4.49.0-p1", errors[0])


class CompareNotesTest(unittest.TestCase):
    """``--compare-notes`` and what ``--check-frozen-pr`` does with a section equal to the cut branch's (#3112).

    An origin with ``main`` and ``release/4.51.1``, cut at tag v4.51.0, whose pom still says 4.51.0; and a clone."""

    OLD = "UNBBAYES VERSION 4.51.0\n----\nBUG LIST\n1\t10\t\tAn older fix.\n"
    DRAFT = "UNBBAYES VERSION 4.51.1\n----\nBUG LIST\n1\t2916\t\tA fix.\n\n"
    FINAL = DRAFT.rstrip("\n") + "\n2\t2923\t\tAnother fix.\n\n"
    NEXT = "UNBBAYES VERSION 4.52.0\n----\nFEATURE LIST\n1\t2905\t\tNew.\n\n"

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.origin, self.clone = Path(self.tmp.name) / "origin", Path(self.tmp.name) / "clone"
        self.origin.mkdir()
        self.git(self.origin, "init", "-q", "-b", "main")
        self.write(self.origin, "4.51.0", self.OLD, "released")
        self.git(self.origin, "tag", "v4.51.0")
        self.git(self.origin, "checkout", "-q", "-b", "release/4.51.1")
        self.write(self.origin, "4.51.0", self.FINAL + self.OLD, "notes on the branch")
        self.git(self.origin, "checkout", "-q", "main")
        self.write(self.origin, "4.52.0-SNAPSHOT", self.NEXT + self.DRAFT + self.OLD, "notes on main")
        self.git(self.origin.parent, "clone", "-q", str(self.origin), str(self.clone))

    def tearDown(self):
        self.tmp.cleanup()

    def git(self, folder, *args):
        sv.subprocess.run(["git", "-C", str(folder), "-c", "user.name=t", "-c", "user.email=t@example.org", *args],
                          check=True, capture_output=True)

    def write(self, folder, version, notes, message):
        (folder / "pom.xml").write_text(f"<project><artifactId>unbbayes</artifactId><version>{version}</version></project>\n")
        (folder / "RELEASE.txt").write_text(notes)
        self.git(folder, "add", "-A")
        self.git(folder, "commit", "-qm", message)

    def compare(self, branch="release/4.51.1"):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stderr(err):
            code = sv.compare_notes(self.clone, branch, out=out)
        return code, out.getvalue() + err.getvalue()

    def pull_request(self, notes):
        """What --check-frozen-pr says about a change of main's notes to ``notes`` in the clone."""
        (self.clone / "RELEASE.txt").write_text(notes)
        refs, errors = sv.frozen_refs(self.clone, "v4.51.0", skip_branch="main", assets=lambda root, tag, repo: None)
        self.assertEqual([], errors)
        return sv.frozen_pr_problems(self.clone, "HEAD", refs)

    def test_names_the_line_main_lacks_though_the_branch_pom_has_the_old_version(self):
        # the first version of the command read only the pom, 4.51.0, and called this equal
        code, text = self.compare()
        self.assertEqual(1, code)
        self.assertIn("RELEASE.txt: the 4.51.1 section differs", text)
        self.assertIn("+2\t2923\t\tAnother fix.", text)
        self.assertNotIn("4.52.0", text)

    def test_equal_once_main_has_the_final_section_whatever_the_working_tree_has(self):
        self.write(self.origin, "4.52.0-SNAPSHOT", self.NEXT + self.FINAL + self.OLD, "the final 4.51.1 section")
        (self.clone / "RELEASE.txt").write_text("something else\n")
        code, text = self.compare()
        self.assertEqual(0, code, text)
        self.assertIn("equal: main has every section", text)

    def test_a_section_missing_on_main_and_a_changed_older_one_are_named(self):
        self.write(self.origin, "4.52.0-SNAPSHOT", self.NEXT + self.OLD.replace("older", "edited"), "4.51.1 lost")
        code, text = self.compare()
        self.assertEqual(1, code)
        self.assertIn("the 4.51.1 section is missing on main", text)
        self.assertIn("the 4.51.0 section differs", text)

    def test_nothing_to_compare_is_an_error_not_equal(self):
        for branch, why in (("release/4.51.2", "can't fetch"), ("release/next", "not a release branch"), ("main", "not a release branch")):
            code, text = self.compare(branch)
            self.assertEqual(1, code, branch)
            self.assertIn(why, text)
        self.git(self.origin, "branch", "release/4.51.3", "v4.51.0")
        code, text = self.compare("release/4.51.3")
        self.assertEqual(1, code)
        self.assertIn("no 4.51.3 section", text)

    def test_a_pull_request_may_make_the_section_exactly_the_branchs(self):
        self.assertEqual([], self.pull_request(self.NEXT + self.FINAL + self.OLD))

    def test_a_pull_request_that_takes_only_part_of_it_or_adds_to_it_fails(self):
        more = self.FINAL.rstrip("\n") + "\n3\t9\t\tNot on the branch.\n\n"
        for notes in (more, self.FINAL.replace("Another fix", "Another repair"), self.FINAL.replace("1\t2916\t\tA fix.\n", "")):
            found = self.pull_request(self.NEXT + notes + self.OLD)
            self.assertEqual(1, len(found), found)
            self.assertIn("4.51.1 section, already on the cut release branch release/4.51.1", found[0])

    def test_after_the_tag_the_section_must_still_equal_the_tag(self):
        self.git(self.origin, "checkout", "-q", "release/4.51.1")
        self.write(self.origin, "4.51.1", self.FINAL + self.OLD, "release commit")
        self.git(self.origin, "tag", "v4.51.1")
        self.git(self.clone, "fetch", "-q", "--tags", "origin")
        self.assertEqual([], self.pull_request(self.NEXT + self.FINAL + self.OLD))
        found = self.pull_request(self.NEXT + self.FINAL.replace("Another fix", "Another repair") + self.OLD)
        self.assertTrue(any("released in v4.51.1" in line for line in found), found)

    def test_a_release_branch_that_was_not_fetched_is_an_error(self):
        self.assertEqual([], sv.unread_release_branches(self.clone))
        self.git(self.clone, "update-ref", "-d", "refs/remotes/origin/release/4.51.1")
        self.assertIn("release/4.51.1 is on origin but wasn't fetched", sv.unread_release_branches(self.clone)[0])
        self.git(self.clone, "remote", "set-url", "origin", str(self.origin) + "-gone")
        self.assertIn("can't ask origin", sv.unread_release_branches(self.clone)[0])
        self.git(self.clone, "remote", "remove", "origin")
        self.assertEqual([], sv.unread_release_branches(self.clone))


class SbnLearningPinTest(unittest.TestCase):
    """After the release commit SBN builds on a released Learning, the one versions.txt names (#2719).

    Until #2719 SBN read the version from the property ``unbbayes.learning.release``, pinned to the released 1.15.0
    so SBN 0.2.0 could ship on core 4.49.0 (#2329); set_versions leaves properties alone. SBN now needs Learning 1.17.0
    (the EM fix), so its dependency is a literal ``-SNAPSHOT`` on main, and the release commit must make it the
    released version: a property left at ``-SNAPSHOT`` would ship SBN on a snapshot.
    """

    ROOT = Path(__file__).resolve().parents[2]

    def test_release_commit_puts_sbn_on_the_released_learning(self):
        pom = (self.ROOT / "modules/unbbayes.prs.sbn/pom.xml").read_text(encoding="utf-8")
        versions = sv.read_versions(self.ROOT / "tools/release/versions.txt")
        released, _ = sv.update_pom(pom, versions)
        block = next(b.group(0) for b in sv._BLOCK.finditer(released)
                     if sv._ARTIFACT.search(b.group(0)).group(1) == "unbbayes.learning")
        version = sv._VERSION.search(block).group(2)
        if version.startswith("${"):
            name = version[2:-1]
            m = re.search(r"<%s>\s*([^<\s]+)\s*</%s>" % (re.escape(name), re.escape(name)), released)
            self.assertIsNotNone(m, "property %s in SBN's pom" % name)
            version = m.group(1)
        self.assertEqual(versions["unbbayes.learning"], version,
                         "SBN's Learning dependency after set_versions with versions.txt")
        self.assertFalse(version.endswith("-SNAPSHOT"), version)
        major_minor = tuple(int(x) for x in version.split(".")[:2])
        self.assertGreaterEqual(major_minor, (1, 17), "SBN needs Learning 1.17.0 or later, with the EM fix (#2719)")


if __name__ == "__main__":
    unittest.main()
