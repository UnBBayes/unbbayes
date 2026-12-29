# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""The Java catalogue resource equals what write_java_catalogue.py writes from catalogue.py (issue #1801)."""
import hashlib
import json
import os
import re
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

    def test_published_files_never_change(self):
        """Released versions ask main for these names and check the bytes (the Uber TL's ruling on #4385)."""
        folder = os.path.dirname(write_java_catalogue.PUBLISHED)
        here = {}
        for name in os.listdir(folder):
            if name.endswith(".net"):
                with open(os.path.join(folder, name), "rb") as f:
                    here[name] = hashlib.sha256(f.read()).hexdigest()
        self.assertEqual([], problems(write_java_catalogue.published(), here))

    def test_the_rule_finds_each_mistake(self):
        a, b = "a" * 64, "b" * 64
        gone = {"withdrawn": "2027-01-31"}
        self.assertEqual([], problems({"x.net": a, "y.net": gone}, {"x.net": a}))
        for listed, here, word in (({"x.net": a}, {"x.net": b}, "changed"), ({"x.net": a}, {}, "missing"),
                                   ({"x.net": gone}, {"x.net": a}, "withdrawn"), ({}, {"x.net": a}, "no line"),
                                   ({"x.net": {"withdrawn": "soon"}}, {}, "date")):
            found = problems(listed, here)
            self.assertEqual(1, len(found), found)
            self.assertIn(word, found[0])

    def test_the_catalogue_offers_only_published_files(self):
        listed = write_java_catalogue.published()
        for entry in write_java_catalogue.bnma_entries():
            self.assertTrue(entry["url"].startswith(write_java_catalogue.COPIES_URL), entry["id"])
            self.assertEqual(listed[entry["url"].rsplit("/", 1)[1]], entry["sha256"], entry["id"])


def problems(listed, here):
    """What is wrong between published.json and the files: both {name: SHA-256}, or {"withdrawn": date} in the first."""
    out = []
    for name in sorted(set(listed) | set(here)):
        line, now = listed.get(name), here.get(name)
        if line is None:
            out.append("%s has no line in published.json" % name)
        elif isinstance(line, dict):
            if not re.match(r"^\d{4}-\d\d-\d\d$", line.get("withdrawn", "")):
                out.append("%s was taken out without a date" % name)
            elif now:
                out.append("%s is withdrawn, but the file is there" % name)
        elif now is None:
            out.append("%s is missing and not withdrawn" % name)
        elif now != line:
            out.append("%s changed: give the corrected copy a new name and keep this file" % name)
    return out

if __name__ == "__main__":
    unittest.main()
