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

    def test_templates_carry_the_note_from_4_49_0_on_and_not_before(self):
        """Before 4.49.0 is the published release, the templates render the published pages, which must not claim the
        deprecation; from 4.49.0 on they must carry the three blocks (the step-3 kit pastes them in)."""
        templates = Path(__file__).parent / "templates"
        pages = ["whats-new-en.md", "whats-new-pt.md", "release-notes.md"]
        carries = self.published_core() >= (4, 49, 0)
        for name in pages:
            text = (templates / name).read_text(encoding="utf-8")
            if carries:
                self.assertIn("modules/unbbayes.server.springframework.boot", text, name)
                self.assertIn("4.50.0", text, name)
                self.assertIn("#1564", text, name)
                self.assertIn("#1329", text, name)
            else:
                self.assertNotIn("springframework", text, name)
        for template in templates.glob("*.md"):
            if template.name not in pages and not carries:
                self.assertNotIn("springframework", template.read_text(encoding="utf-8"), template.name)


if __name__ == "__main__":
    unittest.main()
