"""Tests for xml_wellformed.py (#2351): the real changes.xml parses, and a broken copy fails."""
import tempfile
import unittest
from pathlib import Path

import xml_wellformed as x

ROOT = Path(__file__).resolve().parents[2]


class XmlWellformedTest(unittest.TestCase):
    def write(self, text):
        d = tempfile.mkdtemp()
        p = Path(d) / "f.xml"
        p.write_text(text, encoding="utf-8")
        return p

    def test_repository_changes_xml_parses(self):
        self.assertIsNone(x.check(ROOT / "src/changes/changes.xml"))

    def test_escaped_ampersand_passes(self):
        self.assertIsNone(x.check(self.write("<a>Color &amp; Size</a>")))

    def test_bare_ampersand_fails_with_line(self):
        msg = x.check(self.write("<a>\n<b>Color & Size</b>\n</a>"))
        self.assertIsNotNone(msg)
        self.assertIn(":2:", msg)

    def test_missing_file_fails(self):
        self.assertIsNotNone(x.check(Path("/nonexistent/none.xml")))

    def test_main_exit_codes(self):
        self.assertEqual(x.main([str(self.write("<a/>"))]), 0)
        self.assertEqual(x.main([str(self.write("<a>&</a>"))]), 1)


if __name__ == "__main__":
    unittest.main()
