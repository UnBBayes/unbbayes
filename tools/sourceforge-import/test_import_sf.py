"""Tests for import_sf.py. Run: python3 -m unittest discover tools/sourceforge-import"""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import import_sf  # noqa: E402


class StripEmailsTest(unittest.TestCase):
    def test_signature_email_is_removed(self):
        self.assertEqual(import_sf.strip_emails("Robert (robert_dodier@yahoo.com)"),
                         "Robert ([email removed])")

    def test_mailto_and_subdomains(self):
        self.assertEqual(import_sf.strip_emails("mail mailto:A.B+x@mail.cs.example.org now"),
                         "mail [email removed] now")

    def test_text_without_email_is_unchanged(self):
        text = "See https://sourceforge.net/p/unbbayes/bugs/3/ and @user mentions"
        self.assertEqual(import_sf.strip_emails(text), text)

    def test_render_text_strips_emails(self):
        out = import_sf.render_text("Thanks!\n\nRobert (robert_dodier@yahoo.com)", import_sf.Ctx())
        self.assertNotIn("@yahoo.com", out)
        self.assertIn("email removed", out)  # brackets come out escaped


if __name__ == "__main__":
    unittest.main()
