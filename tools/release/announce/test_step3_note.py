"""The Spring Boot deprecation note for the step-3 kit names the same facts in all three blocks (#1563).
Run: python3 -m unittest discover tools/release/announce"""

import re
import unittest
from pathlib import Path

NOTE = Path(__file__).parent / "step3" / "spring-boot-deprecation.md"


class StepThreeNoteTest(unittest.TestCase):

    def blocks(self):
        return re.findall(r"```markdown\n(.*?)```", NOTE.read_text(encoding="utf-8"), re.S)

    def test_there_is_one_block_each_for_whats_new_en_pt_and_the_release_notes(self):
        self.assertEqual(3, len(self.blocks()))

    def test_each_block_says_deprecated_here_removed_in_4_50_0_and_names_the_replacement(self):
        for block in self.blocks():
            self.assertIn("modules/unbbayes.server.springframework.boot", block)
            self.assertIn("4.50.0", block)
            self.assertIn("#1564", block)
            self.assertIn("/api/networks", block)
            self.assertIn("#1329", block)
            self.assertIn("{{core}}", block, "the version comes from the template, not typed in")

    def published_core(self):
        """The core version in released-versions.txt, as a tuple of numbers."""
        for line in (Path(__file__).parent / "released-versions.txt").read_text(encoding="utf-8").splitlines():
            parts = line.split()
            if len(parts) >= 2 and parts[0] == "unbbayes":
                return tuple(int(n) for n in parts[1].split("."))
        self.fail("released-versions.txt has no unbbayes line")

    def test_templates_carry_the_note_for_4_49_and_4_50_only(self):
        """The module was deprecated in 4.49.0 and removed in 4.50.0, so the templates of those two releases carry the
        note. An earlier release must not claim it, and a later one says only what is new since 4.50.0 (#2856)."""
        templates = Path(__file__).parent / "templates"
        pages = ["whats-new-en.md", "whats-new-pt.md", "release-notes.md"]
        carries = (4, 49, 0) <= self.published_core() < (4, 51, 0)
        for name in pages:
            text = (templates / name).read_text(encoding="utf-8")
            if carries:
                self.assertIn("modules/unbbayes.server.springframework.boot", text, name)
                self.assertIn("4.50.0", text, name)
                self.assertIn("#1564", text, name)
                self.assertIn("#1329", text, name)
        for template in templates.glob("*.md"):
            if not carries:
                self.assertNotIn("springframework", template.read_text(encoding="utf-8"), template.name)

    def test_the_4_50_0_pages_keep_the_removal(self):
        """The what's-new pages of 4.50.0 are frozen: a reader must still find the removal there."""
        docs = Path(__file__).resolve().parents[3] / "docs"
        for page in ("project/whats-new/4.50.0.md", "pt/novidades/4.50.0.md"):
            text = (docs / page).read_text(encoding="utf-8")
            self.assertIn("modules/unbbayes.server.springframework.boot", text, page)
            self.assertIn("#1564", text, page)


if __name__ == "__main__":
    unittest.main()
