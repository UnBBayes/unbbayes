# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""The web editor's catalogue equals what write_web_catalogue.py writes from catalogue.py (issue #1800)."""
import os
import re
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import catalogue  # noqa: E402
import write_web_catalogue  # noqa: E402


class WebCatalogueTest(unittest.TestCase):

    def test_file_matches_catalogue(self):
        with open(write_web_catalogue.OUT, encoding="utf-8") as f:
            self.assertEqual(write_web_catalogue.text(), f.read(),
                             "run: python3 -I tools/gallery/write_web_catalogue.py")

    def test_only_models_we_may_share_have_a_copy(self):
        for entry in write_web_catalogue.entries():
            shared = catalogue.download(entry["id"])["download"] == "yes"
            self.assertEqual(shared, entry["copy"] is not None, entry["id"])
            self.assertEqual(shared, entry["licence"] != "not-stated", entry["id"])

    def test_bundled_copies_have_the_hash_of_gallery_yaml(self):
        path = os.path.join(write_web_catalogue.ROOT, "examples", "gallery", "bnlearn", "gallery.yaml")
        with open(path, encoding="utf-8") as f:
            listed = re.findall(r'^    sha256: "([0-9a-f]{64})"', f.read(), re.M)
        ours = [e["copy"]["sha256"] for e in write_web_catalogue.entries() if e["licence"] == "permitted"]
        self.assertEqual(5, len(ours))
        self.assertEqual(sorted(listed), sorted(ours))

    def test_linked_models_pin_the_unpacked_file_too(self):
        for entry in write_web_catalogue.entries():
            if entry["copy"] is None:
                self.assertRegex(entry["sha256Unpacked"], "^[0-9a-f]{64}$", entry["id"])


if __name__ == "__main__":
    unittest.main()
