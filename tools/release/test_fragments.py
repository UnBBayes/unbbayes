"""Tests for fragments.py (#2797): a small repository with the core, MEBN (CRLF notes), PR-OWL 2 and SBN's shared notes."""
import contextlib
import io
import os
import subprocess
import sys
import tempfile
import unittest
import unittest.mock
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_version_steps as steps  # noqa: E402
import fragments as fr  # noqa: E402
import notes_check  # noqa: E402

MEBN, PROWL, SBN = "unbbayes.prs.mebn", "unbbayes.gui.mebn.ontology.protege", "unbbayes.prs.sbn.plugin"
INTRO = "Request IDs are GitHub issues of https://github.com/UnBBayes/unbbayes. Changes to tests, the build or the docs are not counted."
CORE_NOTES = """UNBBAYES VERSION 4.51.0
-----------------------------
Request IDs are GitHub issues of https://github.com/UnBBayes/unbbayes.

BUG LIST
Number\tRequest ID\tSummary
1\t10\t\tCaf\u00e9 opens.

UNBBAYES VERSION 4.50.0
-----------------------------
BUG LIST
Number\tRequest ID\tSummary
1\t9\t\tOlder.
"""


def plugin_notes(title, version, extra=""):
    return (f"UNBBAYES PLUGIN - {title} VERSION {version}\n----------------------------\n{INTRO}\n{extra}\nBUG LIST\n"
            f"Number\tRequest ID\tSummary\n1\t8\t\tA fix.\n\n\n"
            f"UNBBAYES PLUGIN - {title} VERSION 0.0.1\n----------------------------\nFirst.\n")


VERSIONS = f"""# Versions
unbbayes                                                  4.52.0
unbbayes.modules                                          @core

unbbayes.prs.mebn                                         1.23.2  # 1.23.1 (released)
{PROWL}                        1.2.15  # an old comment
unbbayes.prs.sbn.plugin                                   0.2.2   # 0.2.1 (released)
unbbayes.prs.sbn                                          0.2.2   # parent
"""
CHANGES = """<?xml version="1.0" encoding="ISO-8859-1"?>
<document>
\t<body>
\t
\t\t<release version="4.52.0" date="unreleased" description="Changes after 4.51.0.">
\t\t</release>
\t\t<release version="4.51.0" date="2026-12-23" description="Older.">
\t\t\t<action dev="Rommel Carvalho" type="fix" issue="10">
\t\t\t\tCaf&#233; opens. (10)
\t\t\t</action>
\t\t</release>
\t</body>
</document>
"""


def pom(artifact, version, more=""):
    return f"<project><artifactId>{artifact}</artifactId><version>{version}</version>{more}</project>\n"


class FragmentsTest(unittest.TestCase):

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.addCleanup(setattr, steps, "ROOT", steps.ROOT)
        self.root, self.clock = Path(self.tmp.name).resolve(), 1_700_000_000
        self.git("init", "-q", "-b", "main")
        # the released tree: v4.51.0 with MEBN 1.23.1, PR-OWL 2 1.2.15 and SBN 0.2.1
        self.write("pom.xml", pom("unbbayes", "4.51.0"))
        self.write("RELEASE.txt", CORE_NOTES)
        self.write("modules/unbbayes.prs.mebn/pom.xml", pom(MEBN, "1.23.1"))
        self.write("modules/unbbayes.prs.mebn/RELEASE.txt", plugin_notes("MEBN", "1.23.1", "Needs core 4.50.0 or later.\n").replace("\n", "\r\n"))
        self.write("modules/protege/pom.xml", pom(PROWL, "1.2.15", f"<dependencies><dependency><artifactId>{MEBN}</artifactId>"
                                                                    "<version>1.23.1</version></dependency></dependencies>"))
        self.write("modules/protege/RELEASE.txt", plugin_notes("PR-OWL 2", "1.2.15"))
        self.write("modules/sbn/pom.xml", pom("unbbayes.prs.sbn", "0.2.1"))
        self.write("modules/sbn/plugin/pom.xml", "<project><parent><artifactId>unbbayes.prs.sbn</artifactId><version>0.2.1</version>"
                                                 f"</parent><artifactId>{SBN}</artifactId></project>\n")
        self.write("modules/sbn/RELEASE.txt", plugin_notes("SBN", "0.2.1"))
        self.write("tools/release/versions.txt", VERSIONS.replace("4.52.0", "4.51.0").replace("1.23.2", "1.23.1").replace("0.2.2", "0.2.1"))
        self.write("src/changes/changes.xml", CHANGES.replace("4.51.0\" date=\"2026-12-23", "4.50.0\" date=\"2026-12-23")
                   .replace("4.52.0", "4.51.0"))
        self.write("release-notes/names.tsv", f"# names\n{MEBN}\tMEBN\n{PROWL}\tPR-OWL 2\n{SBN}\tSBN\n")
        self.commit("4.51.0")
        self.git("tag", "v4.51.0")
        # main goes on
        self.write("tools/release/versions.txt", VERSIONS)
        self.write("src/changes/changes.xml", CHANGES)
        for path, old, new in (("pom.xml", "4.51.0", "4.52.0-SNAPSHOT"), ("modules/unbbayes.prs.mebn/pom.xml", "1.23.1", "1.23.2-SNAPSHOT"),
                               ("modules/protege/pom.xml", "1.23.1", "1.23.2-SNAPSHOT"), ("modules/protege/pom.xml", "1.2.15", "1.2.15-SNAPSHOT"),
                               ("modules/sbn/pom.xml", "0.2.1", "0.2.2-SNAPSHOT"), ("modules/sbn/plugin/pom.xml", "0.2.1", "0.2.2-SNAPSHOT")):
            self.write(path, self.read(path).replace(old, new))
        self.commit("next versions")

    # ---- helpers

    def git(self, *args):
        self.clock += 60
        env = dict(os.environ, GIT_AUTHOR_DATE=f"{self.clock} +0000", GIT_COMMITTER_DATE=f"{self.clock} +0000")
        return subprocess.run(["git", "-C", str(self.root), "-c", "user.name=t", "-c", "user.email=t@example.org", *args],
                              check=True, capture_output=True, text=True, env=env).stdout

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-qm", message)

    def write(self, path, text):
        (self.root / path).parent.mkdir(parents=True, exist_ok=True)
        (self.root / path).write_bytes(text.encode("utf-8"))

    def read(self, path):
        return (self.root / path).read_bytes().decode("utf-8")

    def fragment(self, name, text, component="unbbayes", commit=True):
        self.write(f"release-notes/{component}/{name}.md", text + "\n")
        if commit:
            self.commit(name)

    def assemble(self, *asked, **options):
        self.out, self.err = io.StringIO(), io.StringIO()
        return fr.assemble(self.root, list(asked) or None, out=self.out, err=self.err, **options)

    def sync(self, ref, *asked):
        self.out = io.StringIO()
        return fr.sync(self.root, ref, list(asked), out=self.out)

    def section(self, version, path="RELEASE.txt"):
        return dict(fr.sv.notes_sections(self.read(path)))[version]

    def entries(self, version="4.52.0"):
        for release in ET.fromstring((self.root / "src/changes/changes.xml").read_bytes()).iter("release"):
            if release.get("version") == version:
                return [(a.get("type"), a.get("issue"), " ".join(a.text.split())) for a in release]

    def version(self, component):
        return fr.sv.read_versions(self.root / "tools/release/versions.txt")[component]

    def stops(self, words, call, *args, **options):
        before = self.git("status", "--porcelain")
        with self.assertRaises(fr.Stop) as stop:
            call(*args, **options)
        self.assertIn(words, str(stop.exception))
        self.assertEqual(before, self.git("status", "--porcelain"), "a run that stops must change nothing")

    # ---- the assembly

    def test_a_core_section_as_it_would_be_written_by_hand(self):
        self.fragment("300.fix", "Second in main,\nwith a lower number later.")
        self.fragment("200.feature", "Open Na\u00efve files.\n\nchanges.xml: Opens < 5 & na\u00efve files.\nalso: 201")
        self.fragment("100.fix", "Third.\n\nchanges.xml: none")
        self.fragment("200.api", "New method open().")
        self.assemble("unbbayes")
        self.assertEqual("""UNBBAYES VERSION 4.52.0
-----------------------------
Request IDs are GitHub issues of https://github.com/UnBBayes/unbbayes.

FEATURE LIST
Number\tRequest ID\tSummary
1\t200, 201\t\tOpen Na\u00efve files.

BUG LIST
Number\tRequest ID\tSummary
1\t300\t\tSecond in main, with a lower number later.
2\t100\t\tThird.

API CHANGES (source and binary)
Number\tRequest ID\tSummary
1\t200\t\tNew method open().

""" + CORE_NOTES, self.read("RELEASE.txt"))
        self.assertEqual([("fix", "300", "Second in main, with a lower number later. (300)"),
                          ("add", "200, 201", "Opens < 5 & na\u00efve files. (200, 201)")], self.entries())
        self.assertTrue(self.read("src/changes/changes.xml").isascii())
        self.assertEqual([], fr.load(self.root)[0])
        shipped = fr.assembled(self.root)[("unbbayes", "4.52.0")]
        self.assertEqual(4, len(shipped))
        self.assertEqual("Second in main,\nwith a lower number later.", shipped["release-notes/unbbayes/300.fix.md"])
        self.assertIn("na\u00efve", shipped["release-notes/unbbayes/200.feature.md"])

    def test_rows_go_on_after_the_ones_written_by_hand(self):
        self.fragment("300.fix", "From a fragment.")
        self.assemble("unbbayes")
        self.commit("assembled")
        self.fragment("301.fix", "Later.")
        self.fragment("302.feature", "A feature.")
        self.assemble("unbbayes")
        rows = fr.section_rows(self.section("4.52.0"))
        self.assertEqual({"FEATURE LIST": ["302"], "BUG LIST": ["300", "301"]}, rows)
        self.assertIn("\n2\t301\t\tLater.\n", self.read("RELEASE.txt"))
        self.assertLess(self.section("4.52.0").index("FEATURE"), self.section("4.52.0").index("BUG"))

    def test_new_rows_and_a_new_list_go_above_the_notes(self):
        notes = CORE_NOTES.replace("4.51.0", "4.52.0", 1).replace("opens.\n", "opens.\n\nNOTES\n- The reader is new (10).\n", 1)
        rows = [fr.Fragment(None, "unbbayes", issue, kind, text, None, [], None, None)
                for issue, kind, text in (("21", "fix", "Second."), ("22", "api", "New method."))]
        out = fr.add_to_notes(notes, "unbbayes", "4.52.0", None, None, rows, self.fail)
        self.assertIn("opens.\n2\t21\t\tSecond.\n\nAPI CHANGES (source and binary)\nNumber\tRequest ID\tSummary\n"
                      "1\t22\t\tNew method.\n\nNOTES\n- The reader is new (10).\n\nUNBBAYES VERSION 4.50.0", out)

    def test_a_crlf_plugin_with_its_header_base_and_notes(self):
        self.fragment("400.feature", "A feature.", MEBN)
        self.fragment("400.note", "Needs core 4.51.0 or later.", MEBN)
        self.assemble(MEBN)
        text = self.read("modules/unbbayes.prs.mebn/RELEASE.txt")
        self.assertEqual(text.count("\n"), text.count("\r\n"))
        self.assertTrue(text.startswith("UNBBAYES PLUGIN - MEBN VERSION 1.24.0\r\n----------------------------\r\n" + INTRO + "\r\n"
                                        "Base: 1.23.1, released in v4.51.0.\r\nNeeds core 4.51.0 or later.\r\n\r\nFEATURE LIST\r\n"
                                        "Number\tRequest ID\tSummary\r\n1\t400\t\tA feature.\r\n\r\n\r\nUNBBAYES PLUGIN - MEBN VERSION 1.23.1\r\n"))
        self.assertIn("the 1.23.1 section says 'Needs core 4.50.0", self.err.getvalue())
        self.assertRegex(self.read("tools/release/versions.txt"), r"unbbayes\.prs\.mebn {41}1\.24\.0  # 1\.23\.1 \(released\) \+ 1 feature \(#400\)\n")
        # the poms: its own and the dependency on it, both still snapshots
        self.assertIn("<version>1.24.0-SNAPSHOT</version>", self.read("modules/unbbayes.prs.mebn/pom.xml"))
        self.assertIn("<version>1.24.0-SNAPSHOT</version>", self.read("modules/protege/pom.xml"))
        self.assertEqual([], fr.sv.pom_version_mismatches(self.root, fr.sv.read_versions(self.root / "tools/release/versions.txt")))
        self.assertEqual([], fr.sv.release_notes_mismatches(self.root, fr.sv.read_versions(self.root / "tools/release/versions.txt")))

    def test_two_plugins_with_the_same_text_share_one_entry(self):
        for component in (MEBN, PROWL):
            self.fragment("500.fix", f"Told for {component}.\n\nchanges.xml: a model opens.", component)
        self.fragment("501.fix", "Only MEBN.", MEBN)
        self.assemble(MEBN, PROWL)
        self.assertEqual([("fix", "500", "Plug-ins MEBN 1.23.2 and PR-OWL 2 1.2.16: a model opens. (500)"),
                          ("fix", "501", "Plug-in MEBN 1.23.2: Only MEBN. (501)")], self.entries())

    def test_only_the_asked_component_is_assembled(self):
        self.fragment("500.fix", "One.", MEBN)
        self.fragment("500.fix", "Two.", PROWL)
        self.assemble(MEBN)
        self.assertEqual([f"release-notes/{PROWL}/500.fix.md"], [f.path for f in fr.load(self.root)[0]])
        self.assertEqual("1.2.15", self.version(PROWL))

    def test_components_that_share_notes_move_together(self):
        self.fragment("600.feature", "A feature.", SBN)
        self.assemble(SBN)
        self.assertEqual(("0.3.0", "0.3.0"), (self.version(SBN), self.version("unbbayes.prs.sbn")))
        self.assertIn("0.3.0   # parent", self.read("tools/release/versions.txt"))
        self.assertIn("0.3.0-SNAPSHOT", self.read("modules/sbn/plugin/pom.xml"))
        self.fragment("601.fix", "Wrong folder.", "unbbayes.prs.sbn")
        self.stops("use unbbayes.prs.sbn.plugin", self.assemble)

    def test_a_second_run_and_a_dry_run_change_nothing(self):
        self.fragment("300.fix", "A fix.")
        self.assemble(dry_run=True)
        self.assertIn("+1\t300\t\tA fix.", self.out.getvalue())
        self.assertEqual("", self.git("status", "--porcelain"))
        self.assemble()
        self.commit("assembled")
        self.assemble()
        self.assertEqual("", self.git("status", "--porcelain"))
        self.assertIn("nothing to assemble", self.out.getvalue())

    def test_what_a_person_must_do_first_stops_it(self):
        self.fragment("300.fix", "A fix.")
        self.write("src/changes/changes.xml", CHANGES.replace("unreleased", "2026-12-30"))
        self.stops("open it first", self.assemble)
        self.write("src/changes/changes.xml", CHANGES)
        self.write("RELEASE.txt", "No header here.\n")
        self.stops("no section header", self.assemble)

    def test_notes_and_api_rows_alone_never_go_into_a_released_section(self):
        for kind in ("note", "api"):
            self.fragment(f"900.{kind}", "Text.", PROWL)  # versions.txt still has the released 1.2.15
            self.stops("1.2.15 is already released (v4.51.0)", self.assemble, PROWL)
            (self.root / f"release-notes/{PROWL}/900.{kind}.md").unlink()
            self.commit("gone")
        # with a fix, or a number raised by hand, they ship in the new version
        self.fragment("900.note", "Needs MEBN 1.24.0.", PROWL)
        self.fragment("901.fix", "A fix.", PROWL)
        self.assemble(PROWL)
        self.assertIn("Needs MEBN 1.24.0.", self.section("1.2.16", "modules/protege/RELEASE.txt"))
        self.fragment("902.api", "New method.", MEBN)  # 1.23.2, one above the released one
        self.assemble(MEBN)
        self.assertIn("1\t902\t\tNew method.", self.section("1.23.2", "modules/unbbayes.prs.mebn/RELEASE.txt"))

    def test_a_dev_with_quotes_keeps_the_xml_well_formed(self):
        self.fragment("300.fix", 'Says "yes".\n\ndev: Ana "Bia" <A&B>')
        self.assemble()
        release = next(ET.fromstring((self.root / "src/changes/changes.xml").read_bytes()).iter("release"))
        self.assertEqual('Ana "Bia" <A&B>', release[0].get("dev"))

    # ---- versions

    def test_the_highest_type_decides(self):
        self.fragment("1.fix", "A fix.", MEBN)
        self.assemble(dry_run=True)
        self.assertIn(f"{MEBN}: 1.23.1 -> 1.23.2", self.out.getvalue())
        self.fragment("2.feature", "A feature.", MEBN)
        self.assemble(dry_run=True)
        self.assertIn("-> 1.24.0", self.out.getvalue())
        self.fragment("3.breaking", "Gone.", MEBN)
        self.stops("--allow-major", self.assemble)
        self.assemble(allow_major=True)
        self.assertEqual("2.0.0", self.version(MEBN))
        self.assertIn("\n2\t3\t\tBreaking: Gone.", self.section("2.0.0", "modules/unbbayes.prs.mebn/RELEASE.txt"))

    def test_a_number_raised_by_hand_is_kept_and_not_raised_again(self):
        self.write("tools/release/versions.txt", VERSIONS.replace("1.23.2", "1.24.0"))
        for kind in ("fix", "feature"):
            self.fragment(f"1.{kind}", "Text.", MEBN)
            self.assemble(dry_run=True)
            self.assertIn("1.23.1 -> 1.24.0", self.out.getvalue())

    def test_a_section_opened_by_hand_gets_the_higher_number(self):
        path = "modules/unbbayes.prs.mebn/RELEASE.txt"
        self.write(path, plugin_notes("MEBN", "1.23.2").replace("0.0.1", "1.23.1").replace("\n", "\r\n"))
        self.fragment("2.feature", "A feature.", MEBN)
        self.assemble()
        self.assertEqual({"FEATURE LIST": ["2"], "BUG LIST": ["8"]}, fr.section_rows(self.section("1.24.0", path)))
        self.assertNotIn("VERSION 1.23.2", self.read(path))
        self.assertIn("1 feature (#2), 1 bug (#8)", self.read("tools/release/versions.txt"))

    # ---- a patch release

    def patch_release(self):
        """A fix with its fragment on main, picked to release/4.51.1 (cut at the tag) and assembled there; back on main."""
        self.fragment("700.fix", "The fix that ships early.")
        pick = self.git("rev-parse", "HEAD").strip()
        self.git("checkout", "-q", "-b", "release/4.51.1", "v4.51.0")
        self.git("cherry-pick", pick)
        self.write("src/changes/changes.xml", self.read("src/changes/changes.xml").replace(
            '\t\t<release version="4.51.0"', '\t\t<release version="4.51.1" date="unreleased" description="Fixes.">\n\t\t</release>\n\t\t<release version="4.51.0"', 1))
        self.commit("open 4.51.1")

    def test_a_patch_release_is_synced_and_not_listed_again(self):
        self.patch_release()
        self.assemble("unbbayes", branch="release/4.51.1")
        self.assertEqual("4.51.1", self.version("unbbayes"))
        self.assertIn("<version>4.51.1</version>", self.read("pom.xml"))
        self.commit("4.51.1's notes")
        branch_section = self.section("4.51.1")
        self.git("checkout", "-q", "main")
        self.fragment("700.fix.second-half", "The other half, still to come.")
        self.sync("release/4.51.1", "unbbayes")
        self.commit("synced")
        self.assertEqual(branch_section, self.section("4.51.1"))
        self.assertEqual([("fix", "700", "The fix that ships early. (700)")], self.entries("4.51.1"))
        self.assertEqual(["release-notes/unbbayes/700.fix.second-half.md"], [f.path for f in fr.load(self.root)[0]])
        self.assertEqual("4.52.0", self.version("unbbayes"))
        self.assertEqual(["4.51.1", "4.51.0", "4.50.0"], [v for v, _ in fr.sv.notes_sections(self.read("RELEASE.txt"))])
        # twice changes nothing
        self.sync("release/4.51.1", "unbbayes")
        self.assertEqual("", self.git("status", "--porcelain"))
        # and the next core release lists only the second half
        self.assemble("unbbayes")
        self.assertIn("The other half", self.section("4.52.0"))
        self.assertNotIn("ships early", self.section("4.52.0"))
        self.assertEqual([("fix", "700", "The other half, still to come. (700)")], self.entries("4.52.0"))

    def test_a_fix_picked_and_assembled_in_one_squashed_commit_is_synced(self):
        # a pull request into a release branch assembles what it picks, so its squash commit never has the fragment, and
        # main may not have it either
        self.git("checkout", "-q", "-b", "release/4.51.1", "v4.51.0")
        self.write("src/changes/changes.xml", self.read("src/changes/changes.xml").replace(
            '\t\t<release version="4.51.0"', '\t\t<release version="4.51.1" date="unreleased" description="Fixes.">\n\t\t</release>\n\t\t<release version="4.51.0"', 1))
        self.fragment("710.fix", "Core, na\u00efve.", commit=False)
        self.assemble("unbbayes", branch="release/4.51.1")
        self.commit("squashed")
        self.git("checkout", "-q", "-b", "release/mebn-1.23.2", "main")
        self.fragment("711.fix", "MEBN, na\u00efve.", MEBN, commit=False)
        self.assemble(MEBN, branch="release/mebn-1.23.2")
        self.commit("squashed")
        self.assertEqual("", self.git("log", "--all", "--format=%h", "--", "release-notes/unbbayes", f"release-notes/{MEBN}"))
        self.git("checkout", "-q", "main")
        self.sync("release/4.51.1", "unbbayes")
        self.sync("release/mebn-1.23.2", MEBN)
        self.assertEqual([("fix", "710", "Core, na\u00efve. (710)")], self.entries("4.51.1"))
        self.assertEqual([("fix", "711", "Plug-in MEBN 1.23.2: MEBN, na\u00efve. (711)")], self.entries())
        self.assertIn("na\u00efve", self.section("4.51.1"))
        self.commit("synced")
        self.sync("release/mebn-1.23.2", MEBN)
        self.assertEqual("", self.git("status", "--porcelain"))

    def test_a_feature_on_a_patch_branch_stops(self):
        self.patch_release()
        self.fragment("701.feature", "Too much.")
        self.stops("the Uber TL's decision", self.assemble, "unbbayes", branch="release/4.51.1")

    def test_sync_stops_when_main_says_something_else(self):
        self.patch_release()
        self.assemble("unbbayes", branch="release/4.51.1")
        self.commit("notes")
        self.git("checkout", "-q", "main")
        self.fragment("700.fix", "Another text.")
        self.stops("isn't the one that shipped", self.sync, "release/4.51.1", "unbbayes")
        self.fragment("700.fix", "The fix that ships early.")
        self.write("RELEASE.txt", CORE_NOTES.replace("4.51.0", "4.51.1", 1).replace("1\t10", "1\t999") + "\n" + CORE_NOTES)
        self.stops("bug list: 999", self.sync, "release/4.51.1", "unbbayes")

    def test_a_plugin_fixed_after_its_cut_is_synced(self):
        self.fragment("800.fix", "Before the cut.", MEBN)
        self.assemble(MEBN)
        self.commit("MEBN 1.23.2's notes")
        self.git("checkout", "-q", "-b", "release/mebn-1.23.2")
        self.fragment("801.fix", "After the cut.", MEBN)
        self.assemble(MEBN, branch="release/mebn-1.23.2")
        self.commit("one more")
        self.git("checkout", "-q", "main")
        self.sync("release/mebn-1.23.2", MEBN)
        self.assertEqual(["800", "801"], fr.section_rows(self.section("1.23.2", "modules/unbbayes.prs.mebn/RELEASE.txt"))["BUG LIST"])
        self.assertEqual(["Plug-in MEBN 1.23.2: Before the cut. (800)", "Plug-in MEBN 1.23.2: After the cut. (801)"], [e[2] for e in self.entries()])
        text = self.read("modules/unbbayes.prs.mebn/RELEASE.txt")
        self.assertEqual(text.count("\n"), text.count("\r\n"))

    # ---- the checks

    def check(self, **options):
        self.out, self.err = io.StringIO(), io.StringIO()
        return fr.check(self.root, out=self.out, err=self.err, **options)

    def test_check_names_what_would_stop_an_assembly(self):
        self.assertEqual(0, self.check())
        for path, text, words in (("unbbayes/12.bug.md", "x", "no type 'bug'"), ("unbbayes/fix.md", "x", "the name must be"),
                                  ("nobody/12.fix.md", "x", "nobody isn't in"), ("unbbayes/13.fix.md", "", "no text"),
                                  ("unbbayes/14.fix.md", "x\n\nalso: #9", "takes issue numbers"), ("unbbayes/15.fix.md", "a\tb", "has a tab"),
                                  ("unbbayes/16.api.md", "x\n\nchanges.xml: y", "has no changes.xml entry"), ("12.fix.md", "x", "the name must be")):
            self.write("release-notes/" + path, text)
            self.assertEqual(1, self.check(), path)
            self.assertIn(words, self.err.getvalue())
            (self.root / "release-notes" / path).unlink()

    def test_check_refuses_a_name_that_shipped(self):
        self.fragment("300.fix", "A fix.")
        self.assemble()
        self.commit("assembled")
        self.fragment("300.fix", "More of it.")
        self.assertEqual(1, self.check())
        self.assertIn("shipped in unbbayes 4.52.0; add a word", self.err.getvalue())

    def test_check_asks_github_only_about_new_fragments(self):
        self.fragment("300.fix", "Old.")
        self.fragment("301.fix", "New.\n\nalso: 302")
        asked = []

        def ask(number, repo):
            asked.append(number)
            return ("there is no issue #302", None) if number == "302" else (None, "can't ask GitHub about #301")
        self.assertEqual(1, self.check(base="HEAD^1", ask=ask))
        self.assertEqual(["301", "302"], asked)
        self.assertIn("no issue #302 (release-notes/unbbayes/301.fix.md)", self.err.getvalue())
        self.assertIn("warning: can't ask GitHub about #301", self.out.getvalue())

    def test_only_a_missing_issue_is_an_error_not_an_outage(self):
        # `checks` is a required check: GitHub out of reach must not block every pull request
        def answer(code, out="", err=""):
            done = subprocess.CompletedProcess([], code, out, err)
            with unittest.mock.patch.object(fr.subprocess, "run", return_value=done):
                return fr.issue_problem("7")
        self.assertEqual((None, None), answer(0, "false\n"))
        self.assertIn("is a pull request", answer(0, "true\n")[0])
        self.assertIn("no issue #7", answer(1, err="gh: Not Found (HTTP 404)")[0])
        for err in ("gh: API rate limit exceeded (HTTP 403)", "gh: Bad Gateway (HTTP 502)", "error connecting to api.github.com", ""):
            error, warning = answer(1, err=err)
            self.assertIsNone(error, err)
            self.assertIn("can't ask GitHub", warning)
        with unittest.mock.patch.object(fr.subprocess, "run", side_effect=FileNotFoundError("gh")):
            self.assertIn("can't ask GitHub", fr.issue_problem("7")[1])

    def test_a_release_with_fragments_left_fails_and_a_carried_plugin_is_named(self):
        self.fragment("300.fix", "Core.")
        self.fragment("300.fix", "MEBN.", MEBN)
        errors, notes = fr.pending_for(self.root, "refs/heads/release/4.52.0")
        self.assertEqual(1, len(errors))
        self.assertIn("unbbayes: not assembled yet", errors[0])
        self.assertIn("must carry its published ZIP", notes[0])
        self.assertIn(MEBN, fr.pending_for(self.root, "release/mebn-1.23.2")[0][0])
        self.assertEqual(([], []), fr.pending_for(self.root, "web-v1.0.0"))
        # a plug-ins release ships what has a final version
        self.assertEqual([], fr.pending_for(self.root, "plugins-v4.51.0-p1")[0])
        self.write("modules/unbbayes.prs.mebn/pom.xml", pom(MEBN, "1.23.2"))
        self.assertEqual(1, len(fr.pending_for(self.root, "plugins-v4.51.0-p1")[0]))

    def test_notes_check_counts_pending_fragments(self):
        self.fragment("300.fix", "Core.\n\nalso: 301")
        self.fragment("302.api", "Not a fix.")
        self.assertEqual({"unbbayes": {300, 301}}, notes_check.fragment_ids("HEAD", cwd=self.root))
        self.assertIn(SBN, notes_check.component_of("HEAD", "modules/sbn/RELEASE.txt", cwd=self.root))
        self.assertEqual({MEBN}, notes_check.component_of("HEAD", "modules/unbbayes.prs.mebn/RELEASE.txt", cwd=self.root))


class RepositoryTest(unittest.TestCase):
    """This repository's own fragments and names."""

    def test_every_component_has_a_name_and_every_fragment_can_be_assembled(self):
        root = Path(__file__).resolve().parents[2]
        self.assertEqual(set(fr.components(root)) - {"unbbayes"}, set(fr.names(root)))
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(0, fr.check(root))

    def test_no_fragment_writes_what_the_release_step_adds(self):
        """A leading "- " and the fragment's own issue number would appear twice (#5021)."""
        root = Path(__file__).resolve().parents[2]
        for path in sorted(root.glob("release-notes/*/*.md")):
            text = path.read_text(encoding="utf-8").lstrip("\ufeff").strip()
            issue = path.name.split(".")[0]
            with self.subTest(path.relative_to(root).as_posix()):
                self.assertFalse(text.startswith("- "), 'starts with "- "')
                self.assertNotRegex(text, r"#%s\)?\.?$" % issue, "ends with its own issue number")


if __name__ == "__main__":
    unittest.main()
