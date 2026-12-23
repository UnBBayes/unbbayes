# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""The Java catalogue resource equals what write_java_catalogue.py writes from catalogue.py (issue #1801)."""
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


if __name__ == "__main__":
    unittest.main()
