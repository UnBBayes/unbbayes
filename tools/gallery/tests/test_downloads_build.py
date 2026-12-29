# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Tests for the gallery's downloads (issue #1799): credited .net files, CREDITS.txt, the archive and the
page entries, all built from the catalogue by tools/gallery/downloads.py.

The unit tests need no Java. The end-to-end test opens every built file in the UnBBayes core, through
the MCP server jar, and checks the reference marginals: ``fixtures/<id>.marginals.json`` for a bnlearn copy,
``fixtures/<id>-unbbayes.marginals.json`` for UnBBayes's own Asia and ALARM (make_reference_marginals.py --own;
our ALARM's numbers are not bnlearn's). It runs only
when ``UNBBAYES_GALLERY_E2E=1`` is set and a jar is found (``$UNBBAYES_MCP_JAR`` or
``mcp/target/unbbayes-mcp.jar``).

Run from the repository root:

    python3 -I -m unittest discover -s tools/gallery/tests
"""

import html
import html.parser
import json
import os
import pathlib
import re
import sys
import tempfile
import unittest
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[3]
HERE = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / "tools" / "gallery"))

import catalogue  # noqa: E402
import catalogue_bnma as bnma  # noqa: E402
import downloads  # noqa: E402
import import_bnlearn as tool  # noqa: E402
import import_bnma  # noqa: E402

#: The same tolerance as the importer's end-to-end test (test_import_bnlearn.py).
BELIEF_TOLERANCE = 1e-5


class Links(html.parser.HTMLParser):
    """Collects the <a> tags of a rendered entry: (href, class, download, text)."""

    def __init__(self):
        super().__init__()
        self.links, self._open = [], None

    def handle_starttag(self, tag, attrs):
        if tag == "a":
            self._open = dict(attrs)
            self._open["text"] = ""

    def handle_data(self, data):
        if self._open is not None:
            self._open["text"] += data

    def handle_endtag(self, tag):
        if tag == "a" and self._open is not None:
            self.links.append(self._open)
            self._open = None


def links(markup):
    parser = Links()
    parser.feed(markup)
    return parser.links


class Built(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory(prefix="gallery-downloads-")
        cls.out = pathlib.Path(cls.tmp.name)
        cls.manifest = downloads.build(ROOT, cls.out, date="2026-12-22")
        #: the classic networks with a file; those from the BNMA repository have tests of their own (BnmaModelsTest)
        cls.classic = [m for m in cls.manifest["models"] if m not in cls.manifest["bnma"]]

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()


class BuildTest(Built):
    def test_every_yes_model_is_built_and_only_those(self):
        yes = [m for m in catalogue.MODELS if catalogue.download(m)["download"] == "yes"]
        self.assertEqual(yes, self.classic)
        self.assertEqual(downloads.by_name(bnma.MODELS), list(self.manifest["models"])[len(yes):])
        self.assertEqual(sorted(set(catalogue.MODELS) - set(yes)), sorted(self.manifest["linked"]))
        for m in self.manifest["models"]:
            self.assertTrue((self.out / (m + ".net")).is_file(), m)
        self.assertEqual(sorted(p.name for p in self.out.glob("*.net")), sorted(m + ".net" for m in self.manifest["models"]))

    def test_sizes_and_count_come_from_the_build(self):
        for m, item in self.manifest["models"].items():
            self.assertEqual((self.out / item["file"]).stat().st_size, item["size"], m)
        z = self.manifest["zip"]
        self.assertEqual("unbbayes-gallery-2026-12-22.zip", z["file"])
        self.assertEqual((self.out / z["file"]).stat().st_size, z["size"])
        self.assertEqual(len(self.manifest["models"]), z["count"])

    def test_the_header_credits_the_model_inside_the_net_block(self):
        for m in self.classic:
            text = (self.out / (m + ".net")).read_text(encoding="latin-1")
            with self.subTest(model=m):
                self.assertTrue(text.startswith("net"), "the core's reader needs 'net' as the first word")
                header = text.split("}", 1)[0]
                self.assertIn('UnBBayes_gallery = "%s, from the UnBBayes gallery: %s#%s";'
                              % (catalogue.MODELS[m]["title"], downloads.GALLERY_URL, m), header)
                self.assertIn(catalogue.model_by(m)[0], header)
                self.assertIn(catalogue.download(m)["evidence"], header)
                self.assertIn(catalogue.source_page(m), header)
                self.assertIn("checked %s" % catalogue.download(m)["checked"], header)
                if catalogue.MODELS[m]["doi"]:
                    self.assertIn("doi:" + catalogue.MODELS[m]["doi"], header)

    def test_the_rest_of_the_file_is_unchanged(self):
        for m in self.classic:
            original = (ROOT / catalogue.download(m)["file"]).read_bytes()
            built = (self.out / (m + ".net")).read_bytes()
            kept = re.sub(rb'\n     UnBBayes_gallery[a-z_]* = "[^"]*";', b"", built)
            with self.subTest(model=m):
                self.assertEqual(original.replace(b"{\r\n", b"{\n", 1).split(b"{", 1)[1].lstrip(b"\r\n"),
                                 kept.split(b"{", 1)[1].lstrip(b"\r\n"))

    def test_the_archive_holds_a_folder_per_model_with_its_credits(self):
        with zipfile.ZipFile(self.out / self.manifest["zip"]["file"]) as z:
            names = sorted(z.namelist())
            expected = sorted(n for m in self.manifest["models"] for n in ("%s/%s.net" % (m, m), "%s/CREDITS.txt" % m))
            self.assertEqual(expected, names)
            for m in self.manifest["models"]:
                self.assertEqual((self.out / (m + ".net")).read_bytes(), z.read("%s/%s.net" % (m, m)))
            for m in self.classic:
                credits = z.read("%s/CREDITS.txt" % m).decode("utf-8")
                with self.subTest(model=m):
                    self.assertIn(catalogue.MODELS[m]["citation"], credits)
                    self.assertIn(catalogue.source_page(m), credits)
                    self.assertIn(catalogue.download(m)["evidence"], credits)
                    self.assertIn("Checked: " + catalogue.download(m)["checked"], credits)

    def test_two_builds_give_the_same_archive(self):
        with tempfile.TemporaryDirectory() as other:
            again = downloads.build(ROOT, other, date="2026-12-22")
            self.assertEqual((self.out / again["zip"]["file"]).read_bytes(),
                             (pathlib.Path(other) / again["zip"]["file"]).read_bytes())

    def test_alarm_says_our_file_differs_from_bnlearns(self):
        differs = catalogue.OWN_COPIES["alarm"]["differs"]
        self.assertIn(differs["en"], downloads.credits_txt("alarm"))
        for lang in ("en", "pt"):
            entry = downloads.render_entry("alarm", self.manifest, "downloads/", lang)
            self.assertIn('<p class="gallery-note">%s</p>' % html.escape(differs[lang]), entry)
        self.assertIn("Disconnect is 0.05 here and 0.10 there", differs["en"])
        # the other entries carry no such line: Asia agrees with bnlearn's reference
        for m in catalogue.MODELS:
            if m != "alarm":
                self.assertNotIn("gallery-note", downloads.render_entry(m, self.manifest, "downloads/", "en"), m)

    def test_win95pts_carries_its_note(self):
        self.assertIn(catalogue.MODELS["win95pts"]["note"], downloads.credits_txt("win95pts"))


class FailureTest(unittest.TestCase):
    def test_a_missing_file_stops_the_build(self):
        with tempfile.TemporaryDirectory() as empty_root, tempfile.TemporaryDirectory() as out:
            with self.assertRaises(downloads.MissingFile):
                downloads.build(empty_root, out, date="2026-12-22")

    def test_a_file_without_a_net_header_is_refused(self):
        with tempfile.TemporaryDirectory() as root:
            path = pathlib.Path(root) / catalogue.download("asia")["file"]
            path.parent.mkdir(parents=True)
            path.write_text("% a comment first\nnet\n{\n}\n")
            with self.assertRaises(ValueError):
                downloads.credited_net("asia", root)

    def test_a_linked_only_model_has_no_file(self):
        with self.assertRaises(ValueError):
            downloads.credited_net("water", ROOT)

    def test_no_size_means_no_size_label(self):
        self.assertIsNone(downloads.human_size(0))
        self.assertIsNone(downloads.human_size(None))
        self.assertEqual("2 KB", downloads.human_size(2168))
        self.assertEqual("1.5 MB", downloads.human_size(1572864))
        self.assertEqual("Download .net", downloads._button_label("Download .net", None))


class CatalogueCreditTest(unittest.TestCase):
    def test_every_model_has_a_source_page_and_its_authors(self):
        for m in catalogue.MODELS:
            with self.subTest(model=m):
                self.assertTrue(catalogue.source_page(m).startswith(catalogue.BNLEARN_BASE + "discrete-"))
                self.assertTrue(catalogue.source_page(m).endswith("#" + m))
                authors, year = catalogue.model_by(m)
                self.assertTrue(authors)
                self.assertTrue(year is None or 1980 < year < 2030)

    def test_the_source_pages_agree_with_the_list_page(self):
        text = (ROOT / "docs" / "gallery" / "list.md").read_text(encoding="utf-8")
        for m in catalogue.MODELS:
            self.assertIn("**[Source](%s)**" % catalogue.source_page(m), text, m)


class RenderTest(Built):
    def test_every_yes_has_a_working_button_and_every_no_has_none(self):
        for lang in ("en", "pt"):
            for m in catalogue.MODELS:
                entry = downloads.render_entry(m, self.manifest, "downloads/", lang)
                found = links(entry)
                buttons = [a for a in found if "download" in a]
                with self.subTest(lang=lang, model=m):
                    self.assertIn(catalogue.source_page(m), [a["href"] for a in found], "a Source link on every entry")
                    if catalogue.download(m)["download"] == "yes":
                        self.assertEqual(1, len(buttons))
                        self.assertEqual("downloads/%s.net" % m, buttons[0]["href"])
                        self.assertEqual(m + ".net", buttons[0]["download"])
                        self.assertTrue((self.out / (m + ".net")).is_file())
                        self.assertIn("md-button--primary", buttons[0]["class"])
                    else:
                        self.assertEqual([], buttons)
                        self.assertIn(html.escape(downloads.COPY[lang]["linked_only"]), entry)
                        primary = [a for a in found if "md-button--primary" in a.get("class", "")]
                        self.assertEqual([catalogue.source_page(m)], [a["href"] for a in primary])

    def test_the_entry_credits_the_authors_and_cites_the_model(self):
        entry = downloads.render_entry("asia", self.manifest, "downloads/", "en")
        self.assertIn('id="asia"', entry)
        self.assertIn("Model by S. L. Lauritzen and D. J. Spiegelhalter (1988)", entry)
        self.assertIn("File: UnBBayes&#x27;s own, LGPL", entry)
        self.assertIn('??? quote "Cite this model"', entry)
        self.assertIn(catalogue.MODELS["asia"]["citation"], entry)
        self.assertIn("Download .net · 2 KB", entry)
        pt = downloads.render_entry("sachs", self.manifest, "x/", "pt")
        self.assertIn("Modelo de K. Sachs, O. Perez, D. Pe&#x27;er, D. A. Lauffenburger e G. P. Nolan (2005)", pt)
        self.assertIn("Baixar .net · 6 KB", pt)
        self.assertIn('??? quote "Como citar este modelo"', pt)

    def test_the_download_all_strip_counts_from_the_build(self):
        strip = downloads.render_download_all(self.manifest, "downloads/", "en")
        z = self.manifest["zip"]
        self.assertIn("Download all · %d models · .zip · %s" % (z["count"], downloads.human_size(z["size"])), strip)
        self.assertIn('href="downloads/%s"' % z["file"], strip)
        self.assertIn("%d more models are linked" % (len(self.manifest["linked"]) + len(bnma.LINKED)), strip)
        self.assertIn("Baixar todos · %d modelos" % z["count"], downloads.render_download_all(self.manifest, "", "pt"))

    def test_the_decorative_arrow_is_hidden_from_screen_readers(self):
        page = downloads.render(self.manifest, "downloads/", "en")
        self.assertEqual(page.count("⬇"), page.count('<span aria-hidden="true">⬇</span>'))

    def test_the_page_lists_every_catalogue_model_once(self):
        page = downloads.render(self.manifest, "downloads/", "en")
        for m in catalogue.MODELS:
            self.assertEqual(1, page.count('<div class="gallery-entry" id="%s"' % m), m)


class BnmaModelsTest(Built):
    """The models from the BNMA repository (#4141). Their answers are checked by the core's BnmaGalleryTest."""

    def test_the_file_is_the_repositorys_with_its_notice(self):
        self.assertEqual(16, len(self.manifest["bnma"]))
        for m, entry in self.manifest["bnma"].items():
            built = (self.out / (m + ".net")).read_bytes()
            with self.subTest(model=m):
                self.assertEqual((ROOT / "examples" / "gallery" / "bnma" / (m + ".net")).read_bytes(), built)
                self.assertEqual([], import_bnma.notice_problems(m, entry, built.decode("utf-8")))

    def test_the_credits_have_the_whole_notice(self):
        with zipfile.ZipFile(self.out / self.manifest["zip"]["file"]) as z:
            for m, entry in self.manifest["bnma"].items():
                credits = z.read("%s/CREDITS.txt" % m).decode("utf-8")
                for part, text in entry["notice"].items():
                    self.assertIn(text, credits, "%s: %s" % (m, part))

    def test_the_page_credits_each_model_and_links_its_source_and_licence(self):
        for lang in ("en", "pt"):
            for m in list(bnma.MODELS) + list(bnma.LINKED):
                entry = downloads.render_bnma_entry(m, self.manifest, "downloads/", lang)
                found = {a["href"]: a for a in links(entry)}
                model = bnma.MODELS.get(m) or bnma.LINKED[m]
                with self.subTest(lang=lang, model=m):
                    self.assertIn(bnma.page(m), found)
                    self.assertIn(model["title"], html.unescape(entry))
                    self.assertIn(html.escape(bnma.SHOWN[m][1 if lang == "en" else 2]), entry)
                    self.assertEqual(m in bnma.MODELS, "downloads/%s.net" % m in found)
                    self.assertEqual(m in bnma.MODELS, bnma.LICENCE["url"] in found)
                    self.assertEqual(m in bnma.NOTES, "gallery-note" in entry)
                    if m in bnma.MODELS:  # the Uber TL on #4349: also what we changed, where people download it
                        self.assertIn(html.escape(self.manifest["bnma"][m]["notice"]["changes"]), entry)

    def test_each_citation_names_the_model_first_with_its_own_doi(self):
        for m, model in bnma.MODELS.items():
            cite = bnma.cite(m)
            with self.subTest(model=m):
                self.assertTrue(cite.startswith("%s. %s. BNMA, %s" % (model["authors"], model["title"], bnma.page(m))), cite)
                self.assertIn("\n    %s\n" % cite, downloads.render_bnma_entry(m, self.manifest, "", "en"))
                self.assertIn("Cite: " + cite, downloads.bnma_credits(self.manifest["bnma"][m]))
                # 10.59381 is BNMA's prefix: the DOI of a model, never of the paper that comes after it
                before, _, paper = cite.partition(model["citation"] or "\0")
                self.assertEqual(1 if model["doi"] else 0, before.count("10.59381/"))
                self.assertNotIn("10.59381/", (model["citation"] or "") + paper)

    def test_the_names_of_one_author_are_explained_in_the_credits_only(self):
        entry = self.manifest["bnma"]["lady-tasting-tea"]
        credits = downloads.bnma_credits(entry)
        self.assertIn("publishes as Gang Xie and as John Xie", credits)
        self.assertIn("https://orcid.org/", credits)
        self.assertNotIn("orcid.org", downloads.render_bnma_entry("lady-tasting-tea", self.manifest, "", "en"))

    def test_why_a_model_is_only_linked_is_not_on_the_page(self):
        page = downloads.render(self.manifest, "downloads/", "en")
        for m, model in bnma.LINKED.items():
            self.assertNotIn(html.escape(model["why"]), page, m)

    def test_decisions_are_in_the_size_line(self):
        size = lambda m, lang: downloads.render_bnma_entry(m, self.manifest, "", lang)
        self.assertIn("9 nodes · 13 arcs · 2 decisions", size("brown-trout", "en"))
        self.assertIn("9 nós · 13 arcos · 2 decisões", size("brown-trout", "pt"))
        self.assertIn("6 nodes · 7 arcs · 1 decision<", size("monty-hall", "en"))
        self.assertIn("5 nodes · 4 arcs<", size("cancer", "en"))

    def test_two_groups_downloads_first(self):
        for lang, classic, second in (("en", "## Classic networks", "## Models from the BNMA repository"),
                                      ("pt", "## Redes clássicas", "## Modelos do repositório da BNMA")):
            page = downloads.render(self.manifest, "downloads/", lang)
            at = [page.index(x) for x in (classic, 'id="asia"', 'id="water"', second, 'id="bnma-brown-trout"',
                                          'id="bnma-waterhole-fence"', 'id="bnma-amniocentesis"')]
            self.assertEqual(sorted(at), at)
            for m in list(bnma.MODELS) + list(bnma.LINKED):
                self.assertEqual(1, page.count('id="bnma-%s"' % m), m)

    def test_each_line_is_short(self):
        self.assertEqual(set(bnma.MODELS) | set(bnma.LINKED), set(bnma.SHOWN))
        for m, (_, en, pt) in bnma.SHOWN.items():
            for text in (en, pt):
                self.assertTrue(text and len(text) <= 90, "%s: %s" % (m, text))


def find_jar():
    jar = os.environ.get("UNBBAYES_MCP_JAR", tool.DEFAULT_JAR)
    return jar if os.path.isfile(jar) else None


@unittest.skipUnless(
    os.environ.get("UNBBAYES_GALLERY_E2E") == "1" and find_jar(),
    "set UNBBAYES_GALLERY_E2E=1 and build the MCP server jar (or set UNBBAYES_MCP_JAR)",
)
class OpensInUnBBayes(Built):
    """Every built file opens in the core with its credit header and gives the reference marginals (#1799)."""

    def test_every_download_gives_the_reference_marginals(self):
        mcp = tool.Mcp(find_jar(), str(self.out))
        try:
            for m in self.classic:
                with self.subTest(model=m):
                    self.assertBeliefsMatch(mcp, m)
        finally:
            mcp.close()

    def assertBeliefsMatch(self, mcp, model_id):
        fixture_name = model_id + "-unbbayes" if model_id in catalogue.OWN_COPIES else model_id
        with open(HERE / "fixtures" / (fixture_name + ".marginals.json"), encoding="utf-8") as f:
            fixture = json.load(f)
        mcp.call("open_network", {"path": model_id + ".net"})
        self.assertEqual(catalogue.MODELS[model_id]["nodes"], len(mcp.call("query", {"evidence": {}})["posteriors"]))
        for q in fixture["queries"]:
            got = mcp.call("query", {"evidence": q["evidence"]})["posteriors"]
            posteriors = {p["node"]: dict(zip(p["states"], p["probabilities"])) for p in got}
            for node, expected in q["marginals"].items():
                for state, p in expected.items():
                    self.assertAlmostEqual(posteriors[node][state], p, delta=BELIEF_TOLERANCE,
                                           msg="%s %s=%s given %s" % (model_id, node, state, q["evidence"]))

    def test_every_offered_file_has_a_reference(self):
        for m in self.classic:
            name = m + "-unbbayes" if m in catalogue.OWN_COPIES else m
            self.assertTrue((HERE / "fixtures" / (name + ".marginals.json")).is_file(), name)

if __name__ == "__main__":
    unittest.main()
