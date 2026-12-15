"""Tests for inventory.py, on a small fake repository built in a temporary folder.

Run: uv run --no-project --python 3.12 python -m unittest discover -s tools/plugin-icons
"""

import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import inventory  # noqa: E402

CORE_CONTROLLER = """
public class IconController {
	public ImageIcon getOpenIcon() {
		if (openIcon == null) {
			openIcon = svgOrBitmap(SvgIcons.lucide("folder-open"), "/icons/document-open.png");
		}
		return openIcon;
	}
	public ImageIcon getNewClassIcon() {
		return new ImageIcon(getClass().getResource("/icons/new-class.gif"));
	}
	public ImageIcon getDeleteIcon() {
		return new ImageIcon(getClass().getResource("/icons/delete.gif"));
	}
}
"""


def write(root: Path, relative: str, text: str = "") -> None:
    """Create ``root/relative`` with ``text``, making folders as needed."""
    path = root / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


class CoreGettersTest(unittest.TestCase):

    def test_svg_and_bitmap_getters_are_told_apart(self):
        getters = inventory.core_getters(CORE_CONTROLLER)
        self.assertEqual(
            {"getOpenIcon": True, "getNewClassIcon": False, "getDeleteIcon": False}, getters)


class InventoryTest(unittest.TestCase):

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        write(self.root, "src/main/java/unbbayes/controller/IconController.java", CORE_CONTROLLER)
        write(self.root, "modules/pom.xml")

    def tearDown(self):
        self._tmp.cleanup()

    def rows(self):
        return {r.module: r for r in inventory.inventory(self.root)}

    def test_collects_every_column(self):
        m = "modules/unbbayes.prs.oobn/"
        write(self.root, m + "pom.xml")
        write(self.root, m + "plugins/unbbayes.prs.oobn/plugin.xml",
              '<parameter id="icon" value="new-oobn.png" />')
        write(self.root, m + "plugins/unbbayes.prs.oobn/icons/new-oobn.png")
        write(self.root, m + "src/main/resources/icons/badge.svg")
        write(self.root, m + "src/main/java/a/Pane.java",
              'c.getOpenIcon(); c.getNewClassIcon(); new ImageIcon("/icons/x.gif");')
        row = self.rows()["unbbayes.prs.oobn"]
        self.assertEqual(1808, row.issue)
        self.assertEqual(["new-oobn.png"], row.plugin_xml_icons)
        self.assertEqual(["plugins/unbbayes.prs.oobn/icons/new-oobn.png"], row.bundled_bitmaps)
        self.assertEqual(["src/main/resources/icons/badge.svg"], row.bundled_svgs)
        self.assertEqual(["/icons/x.gif"], row.code_image_paths)
        self.assertEqual(["getOpenIcon"], row.core_svg_getters)
        self.assertEqual(["getNewClassIcon"], row.core_bitmap_getters)

    def test_getters_a_plugin_overrides_are_its_own(self):
        m = "modules/unbbayes.pomc/pomcPlugin/"
        write(self.root, "modules/unbbayes.pomc/pom.xml")
        write(self.root, m + "pom.xml")
        write(self.root, m + "src/main/java/unbbayes/controller/umpst/IconController.java",
              "public ImageIcon getDeleteIcon() { return null; }")
        write(self.root, m + "src/main/java/a/Panel.java", "c.getDeleteIcon(); c.getNewClassIcon();")
        row = self.rows()["unbbayes.pomc/pomcPlugin"]
        self.assertEqual(["getDeleteIcon"], row.own_getters)
        self.assertEqual(["getNewClassIcon"], row.core_bitmap_getters)

    def test_nested_module_files_are_not_counted_twice(self):
        write(self.root, "modules/unbbayes.prs.sbn/pom.xml")
        write(self.root, "modules/unbbayes.prs.sbn/plugin/pom.xml")
        write(self.root, "modules/unbbayes.prs.sbn/plugin/icons/a.png")
        rows = self.rows()
        self.assertEqual(["icons/a.png"], rows["unbbayes.prs.sbn/plugin"].bundled_bitmaps)
        self.assertNotIn("unbbayes.prs.sbn", rows)  # its only image belongs to the nested one

    def test_tests_docs_examples_and_build_output_are_skipped(self):
        m = "modules/unbbayes.prs.medg/"
        write(self.root, m + "pom.xml")
        for skipped in ("target/classes/a.png", "src/test/resources/b.png", "examples/c.png",
                        "doc/d.drawio.svg", "help/Images/e.gif"):
            write(self.root, m + skipped)
        self.assertNotIn("unbbayes.prs.medg", self.rows())

    def test_extension_only_literals_are_not_image_paths(self):
        m = "modules/unbbayes.prs.prm.ru/"
        write(self.root, m + "pom.xml")
        write(self.root, m + "src/main/java/a/Ext.java",
              'f.endsWith(".png"); x = ",javax.imageio.plugins.jpeg"; y = "/images/cut.gif";')
        self.assertEqual(["/images/cut.gif"], self.rows()["unbbayes.prs.prm.ru"].code_image_paths)

    def test_markdown_has_a_row_per_module(self):
        m = "modules/unbbayes.prs.msbn/"
        write(self.root, m + "pom.xml")
        write(self.root, m + "plugins/p/plugin.xml", '<parameter id="icon" value="new-msbn.png"/>')
        table = inventory.to_markdown(inventory.inventory(self.root))
        self.assertIn("| `unbbayes.prs.msbn` | #1808 | `new-msbn.png` |", table)
        self.assertEqual(3, len(table.strip().splitlines()))


if __name__ == "__main__":
    unittest.main()
