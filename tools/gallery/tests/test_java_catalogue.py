# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""The Java catalogue resource equals what write_java_catalogue.py writes from catalogue.py (issue #1801)."""
import hashlib
import json
import os
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, ".."))
import write_java_catalogue  # noqa: E402


class JavaCatalogueTest(unittest.TestCase):
    def test_resource_is_up_to_date(self):
        with open(os.path.normpath(write_java_catalogue.OUT), encoding="utf-8") as f:
            on_disk = json.load(f)
        self.assertEqual(write_java_catalogue.entries(), on_disk["models"],
                         "run: python3 -I tools/gallery/write_java_catalogue.py")

    def test_the_copies_are_those_of_the_commit_that_the_desktop_downloads(self):
        """The address names a fixed commit, so a copy that changed here would never pass its check there (#4385)."""
        folder = os.path.join(write_java_catalogue.ROOT, "examples", "gallery", "bnma")
        here = {}
        for name in os.listdir(folder):
            if name.endswith(".net"):
                with open(os.path.join(folder, name), "rb") as f:
                    here[name[:-len(".net")]] = hashlib.sha256(f.read()).hexdigest()
        self.assertEqual(write_java_catalogue.COPIES_SHA256, here,
                         "a copy changed: merge it, then set COPIES_COMMIT to that commit and COPIES_SHA256 to its files")


if __name__ == "__main__":
    unittest.main()
