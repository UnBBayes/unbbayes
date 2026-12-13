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

    def test_the_note_changes_no_template_so_no_published_page_claims_it(self):
        templates = Path(__file__).parent / "templates"
        for template in templates.glob("*.md"):
            self.assertNotIn("springframework", template.read_text(encoding="utf-8"), template.name)


if __name__ == "__main__":
    unittest.main()
