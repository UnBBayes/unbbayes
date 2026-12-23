# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Tests for the gallery's download records (issue #1798).

Each catalogue model says whether the gallery may offer its file for download, with the evidence.
A ``yes`` without evidence, a date or a file must fail, and the "Download" tables of
docs/gallery/list.md and docs/pt/galeria.md must agree with the catalogue.

Run from the repository root:

    python3 -I -m unittest discover -s tools/gallery/tests
"""

import pathlib
import re
import sys
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools" / "gallery"))

import catalogue  # noqa: E402

#: The download table's rows: "| # | `id` | download | evidence |".
ROW = re.compile(r"^\| (\d+) \| `([a-z0-9-]+)` \| \**(yes|no|sim|não)\** \| (.*) \|$")
YES = {"yes": "yes", "sim": "yes", "no": "no", "não": "no"}


def download_table(page, heading):
    """The rows of the download table under ``heading`` in ``page``: {id: (yes|no, evidence)}."""
    text = (ROOT / page).read_text(encoding="utf-8")
    section = text.split(heading, 1)[1].split("\n## ", 1)[0]
    rows = {}
    for line in section.splitlines():
        m = ROW.match(line)
        if m:
            rows[m.group(2)] = (YES[m.group(3)], m.group(4))
    return rows


class DownloadRecordTest(unittest.TestCase):
    def test_every_model_has_a_complete_record(self):
        for model in catalogue.MODELS:
            with self.subTest(model=model):
                self.assertEqual([], catalogue.download_problems(catalogue.download(model)))

    def test_every_yes_offers_a_file_that_is_in_the_repository(self):
        for model in catalogue.MODELS:
            record = catalogue.download(model)
            if record["download"] == "yes":
                self.assertTrue((ROOT / record["file"]).is_file(), (model, record["file"]))

    def test_our_own_asia_and_alarm_are_yes(self):
        for model in ("asia", "alarm"):
            record = catalogue.download(model)
            self.assertEqual("yes", record["download"], model)
            self.assertEqual("examples/bn/net/%s.net" % model, record["file"])
            # the file is ours, the model is not: its authors are credited (#2072 review)
            self.assertIn(catalogue.OWN_COPIES[model]["model_by"], record["evidence"])

    def test_the_pages_credit_the_authors_of_our_own_copies(self):
        for page, heading in DownloadPageTest.PAGES:
            rows = download_table(page, heading)
            for model in catalogue.OWN_COPIES:
                self.assertIn(catalogue.OWN_COPIES[model]["model_by"].replace(" and ", " e " if "pt/" in page else " and "),
                              rows[model][1], (page, model))

    def test_bundled_bnlearn_copies_are_yes_with_the_permission(self):
        for model in catalogue.SHIPPED:
            record = catalogue.download(model)
            self.assertEqual("yes", record["download"], model)
            self.assertIn("#1894", record["evidence"])

    def test_bnlearn_models_that_are_not_bundled_are_no(self):
        for model in set(catalogue.MODELS) - set(catalogue.SHIPPED) - set(catalogue.OWN_COPIES):
            self.assertEqual("no", catalogue.download(model)["download"], model)

    def test_a_yes_without_evidence_fails(self):
        bad = {"download": "yes", "file": "examples/bn/net/asia.net", "evidence": " ", "checked": "2026-12-15"}
        self.assertIn("no evidence", catalogue.download_problems(bad))

    def test_a_yes_without_a_file_or_a_date_fails(self):
        problems = catalogue.download_problems({"download": "yes", "evidence": "ours", "checked": "15 Dec"})
        self.assertIn("a 'yes' must name the file it offers", problems)
        self.assertTrue(any(p.startswith("checked must be") for p in problems), problems)

    def test_an_unknown_model_is_an_error_not_a_no(self):
        with self.assertRaises(KeyError):
            catalogue.download("no-such-model")


class DownloadPageTest(unittest.TestCase):
    PAGES = (("docs/gallery/list.md", "## Which models you can download"),
             ("docs/pt/galeria.md", "## Quais modelos podem ser baixados"))

    def test_the_pages_agree_with_the_catalogue(self):
        for page, heading in self.PAGES:
            rows = download_table(page, heading)
            self.assertEqual(20, len(rows), page)
            for model in catalogue.MODELS:
                with self.subTest(page=page, model=model):
                    self.assertEqual(catalogue.download(model)["download"], rows[model][0])

    def test_every_yes_on_the_pages_names_its_file(self):
        for page, heading in self.PAGES:
            for model, (answer, evidence) in download_table(page, heading).items():
                if answer == "yes":
                    self.assertIn("examples/", evidence, (page, model))

    def test_the_pages_offer_nothing_the_catalogue_does_not_know(self):
        # a "yes" for a model outside the catalogue would have no checked record behind it
        for page, heading in self.PAGES:
            for model, (answer, _) in download_table(page, heading).items():
                if answer == "yes":
                    self.assertIn(model, catalogue.MODELS, (page, model))


if __name__ == "__main__":
    unittest.main()
