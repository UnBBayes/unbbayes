package unbbayes.prm.view.graphicator.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import javax.swing.ImageIcon;
import javax.swing.JLabel;

import org.junit.Test;

import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * The PRM (RU) editor's own icons are SVGs that follow the theme, at the size of the bitmaps
 * they replace (#1810).
 */
public class PrmIconsTest {

	/**
	 * Asserts that {@code icon} is an SVG that loads, has {@code size}, and paints something.
	 *
	 * @param what the icon's name, for the messages
	 * @param icon the icon
	 * @param size the width and height it must have
	 */
	private static void assertSvg(String what, ImageIcon icon, int size) {
		assertTrue(what + " must be an SVG, not the bitmap fallback", icon instanceof FlatSVGIcon);
		assertTrue(what + " must load", ((FlatSVGIcon) icon).hasFound());
		assertEquals(what + " width", size, icon.getIconWidth());
		assertEquals(what + " height", size, icon.getIconHeight());
		BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		icon.paintIcon(new JLabel(), g, 0, 0);
		g.dispose();
		int drawn = 0;
		for (int x = 0; x < size; x++) {
			for (int y = 0; y < size; y++) {
				if ((image.getRGB(x, y) >>> 24) != 0) {
					drawn++;
				}
			}
		}
		assertTrue(what + " painted nothing", drawn > 10);
	}

	/** Every icon the editor shows is an SVG of the old bitmap's size. */
	@Test
	public void everyIconIsAnSvgOfTheOldSize() {
		assertSvg("cpdDefined", PrmIcons.cpdDefined(), 16);
		assertSvg("edgeArrow", PrmIcons.edgeArrow(), 32);
		assertSvg("showTable", PrmIcons.showTable(), 16);
		assertSvg("unknownValue", PrmIcons.unknownValue(), 16);
	}

	/** A missing SVG falls back to the old bitmap, and a missing bitmap gives null. */
	@Test
	public void missingSvgFallsBackToTheBitmap() {
		ImageIcon fallback = PrmIcons.own("no-such-icon", 16, "preferences.gif");
		assertTrue("the bitmap, not an SVG", !(fallback instanceof FlatSVGIcon));
		assertEquals(16, fallback.getIconWidth());
		assertNull(PrmIcons.own("no-such-icon", 16, "no-such-bitmap.gif"));
		assertTrue(!(PrmIcons.lucide("no-such-lucide-icon", 16, "question.png") instanceof FlatSVGIcon));
	}

	/** resize changes only SVGs, and keeps one already at the size. */
	@Test
	public void resizeLeavesBitmapsAndNullAlone() {
		assertNull(PrmIcons.resize(null, 20));
		ImageIcon bitmap = new ImageIcon(new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB));
		assertSame(bitmap, PrmIcons.resize(bitmap, 20));
		ImageIcon svg = PrmIcons.cpdDefined();
		assertSame(svg, PrmIcons.resize(svg, 16));
	}
}
