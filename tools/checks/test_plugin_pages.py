"""Tests for plugin_pages.py (#4065): what is missing in a plug-in's page is found, in either language."""
import copy
import json
import tempfile
import unittest
from pathlib import Path

import common
import plugin_pages

PAGE = {
    "format": 1, "theme": "models", "status": "experimental",
    "name": {"en": "Rules", "pt": "Regras"},
    "sentence": {"en": "Rules with weights.", "pt": "Regras com pesos."},
    "goodFor": {"en": ["You know rules. Each has a weight."], "pt": ["Você conhece regras. Cada uma tem um peso."]},
    "where": {"place": {"en": "in the Tools menu", "pt": "no menu Ferramentas"}},
    "experimental": {"en": "The answers are rough.", "pt": "As respostas são grosseiras."},
}


def png(width=8, height=5, more=b""):
    """The head of a PNG; nothing here reads further."""
    return b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR" + width.to_bytes(4, "big") + height.to_bytes(4, "big") + more


class PluginPagesTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.write("release-notes/names.tsv", "# names\na.rules\tRules\nb.old\tOld\n")
        self.write("tools/release/announce/plugins.tsv", "# tiers\na.rules\texperimental\tx\n")
        self.write("docs/rules.md", "# Rules\n\n## Set up the server (once)\n")
        self.write("docs/pt/regras.md", "# Regras\n\n## Prepare o servidor\n")
        self.write("plugin-pages/missing.txt", "# none yet\nb.old\n")
        self.page = copy.deepcopy(PAGE)

    def write(self, path, text):
        (self.root / path).parent.mkdir(parents=True, exist_ok=True)
        (self.root / path).write_text(text, encoding="utf-8")

    def found(self, before=None):
        self.write("plugin-pages/a.rules/page.json", json.dumps(self.page))
        return plugin_pages.check(self.root, before)

    def assertFinds(self, *parts):
        problems = self.found()
        self.assertEqual(len(problems), 1, problems)
        for part in parts:
            self.assertIn(part, problems[0])

    def test_the_repository_s_own_pages(self):
        self.assertEqual(plugin_pages.check(common.ROOT), [])

    def test_a_complete_page(self):
        self.page.update({
            "tutorial": {"en": "docs/rules.md", "pt": "docs/pt/regras.md"},
            "alsoNeeds": {"what": {"en": "A server", "pt": "Um servidor"}, "beforeInstall": {"en": "Needs it", "pt": "Precisa dele"},
                          "howTo": {"en": "docs/rules.md#set-up-the-server-once", "pt": "docs/pt/regras.md#prepare-o-servidor"}},
            "goodToKnow": [{"en": "Save first.", "pt": "Salve antes.", "upTo": "1.0.8"}], "reads": [".mln"], "replacedBy": "b.old"})
        self.page["where"]["item"] = {"en": "MLN", "pt": "MLN"}
        self.write("plugin-pages/a.rules/whats-new/2.0.0.json", json.dumps({"en": ["New."], "pt": ["Novo."]}))
        self.assertEqual(self.found(), [])

    def picture(self, name, data):
        path = self.root / "plugin-pages/a.rules/screenshots" / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)

    def test_screenshots(self):
        self.picture("one.png", png())
        self.picture("one-pt.png", png())
        one = {"caption": {"en": "One", "pt": "Um"}, "file": {"en": "screenshots/one.png", "pt": "screenshots/one-pt.png"}}
        self.page["screenshots"] = [one]
        self.assertEqual(self.found(), [])
        for change, part in (({"file": {"en": "screenshots/two.png"}}, "there is no picture screenshots/two.png"),
                             ({"file": {"en": "../a.rules/screenshots/one.png"}}, "there is no picture"),
                             ({"file": {"pt": "screenshots/one-pt.png"}}, "no English picture"),
                             ({"caption": {"en": "One"}}, "not in English and Portuguese"),
                             ({"caption": {"en": "One", "pt": "x" * 61}}, "caption.pt doesn't have 1 to 60"),
                             ({"caption": {"en": "**One**", "pt": "Um"}}, "not plain text")):
            with self.subTest(part):
                self.page["screenshots"] = [{**one, **change}]
                self.assertFinds(part)
        self.page["screenshots"] = [one] * 4
        self.assertFinds("one to 3")
        self.page["screenshots"] = [{**one, "file": {"en": "screenshots/one.png"}}]
        self.assertFinds("one-pt.png isn't in page.json")

    def test_a_picture_beyond_the_limits(self):
        self.page["screenshots"] = [{"caption": {"en": "One", "pt": "Um"}, "file": {"en": "screenshots/one.png"}}]
        for data, part in ((b"GIF89a", "isn't a PNG"), (png(2401), "2401 by 5"), (png(8, 0), "8 by 0"), (png(more=bytes(1 << 20)), "bytes, more than")):
            with self.subTest(part):
                self.picture("one.png", data)
                self.assertFinds(part)
        self.picture("one.png", png(2400, 1))
        self.assertEqual(self.found(), [])

    def test_no_theme(self):
        del self.page["theme"]
        self.assertFinds("no 'theme'")

    def test_unknown_theme_and_field(self):
        self.page["theme"] = "other"
        self.assertFinds("theme is not one of")
        self.page["theme"] = "tools"
        self.page["sentense"] = {}
        self.assertFinds("unknown field 'sentense'")

    def test_no_portuguese(self):
        for field in ("name", "sentence", "goodFor", "experimental"):
            with self.subTest(field):
                self.page = copy.deepcopy(PAGE)
                del self.page[field]["pt"]
                self.assertFinds(field, "'pt'")

    def test_an_empty_text(self):
        self.page["name"]["pt"] = " "
        self.assertFinds("name.pt has no text")

    def test_good_to_know_in_one_language(self):
        self.page["goodToKnow"] = [{"en": "Save first."}]
        self.assertFinds("goodToKnow 1", "'pt'")

    def test_paragraphs_that_differ(self):
        self.page["goodFor"]["en"].append("Ask it.")
        self.assertFinds("2 in English and 1 in Portuguese")

    def test_too_long(self):
        self.page["sentence"]["pt"] = "x" * 111
        self.assertFinds("sentence.pt has 111 characters")

    def test_only_plain_text(self):
        for text in ("a <b>word</b>", "a **word**", "a `word`", "[a](b)", "a\nb"):
            with self.subTest(text):
                self.page["name"]["en"] = text
                self.assertFinds("name.en is not plain text")

    def test_the_status_is_the_one_of_the_releases(self):
        self.page["status"] = "supported"
        del self.page["experimental"]
        self.assertFinds("'supported'", "'experimental'")

    def test_experimental_says_what_it_means(self):
        del self.page["experimental"]
        self.assertFinds("the text 'experimental'")

    def test_a_page_or_heading_that_is_not_there(self):
        self.page["tutorial"] = {"en": "docs/rulez.md", "pt": "docs/pt/regras.md"}
        self.assertFinds("there is no page docs/rulez.md")
        self.page["tutorial"] = {"en": "docs/rules.md#nowhere", "pt": "docs/pt/regras.md"}
        self.assertFinds("no heading #nowhere")
        self.page["tutorial"] = {"en": "docs/rules.md", "pt": "docs/rules.md"}
        self.assertFinds("tutorial.pt", "other language")

    def test_one_picture_of_two(self):
        self.write("plugin-pages/a.rules/icon-dark.svg", "<svg/>")
        self.assertFinds("light and dark")

    def test_a_field_twice(self):
        self.found()
        self.write("plugin-pages/a.rules/page.json", '{"format": 1, "format": 1}')
        self.assertIn("twice in one object: format", plugin_pages.check(self.root)[0])

    def test_the_list_of_missing_texts(self):
        self.assertEqual(self.found(before=["a.rules", "b.old"]), [])
        self.assertIn("b.old is new here", self.found(before=["a.rules"])[0])
        self.write("plugin-pages/missing.txt", "a.rules\nb.old\n")
        self.assertFinds("a.rules has its texts")
        self.write("plugin-pages/missing.txt", "")
        self.assertFinds("b.old: no texts")


if __name__ == "__main__":
    unittest.main()
