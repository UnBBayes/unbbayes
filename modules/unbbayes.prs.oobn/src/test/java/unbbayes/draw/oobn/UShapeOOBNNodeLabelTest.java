package unbbayes.draw.oobn;

import static org.junit.Assert.assertTrue;

import java.awt.Color;

import org.junit.Test;

import unbbayes.draw.CanvasPalette;

/**
 * OOBN node labels read on their fills in the light and the dark theme (#538).
 * <p>
 * OOBN nodes keep their fixed fills in every theme, so a label drawn in the dark theme's light
 * text colour was invisible on them. These tests check the label colour against the fill at the
 * label, for every OOBN node type, with the WCAG AA contrast ratio for normal text (4.5).
 */
public class UShapeOOBNNodeLabelTest {

	private static final double MIN_CONTRAST = 4.5;

	/** The fills {@link UShapeOOBNNode#shapeTypeChange(int)} gives each node type. */
	private static final Color[] FILLS = {
			Color.LIGHT_GRAY, // input
			Color.YELLOW, // output
			Color.WHITE, // private and instance
			new Color(200, 200, 200), // instance input
	};

	@Test
	public void labelsReadOnEveryFillInTheLightTheme() {
		assertLabelsRead(CanvasPalette.LIGHT, "light");
	}

	@Test
	public void labelsReadOnEveryFillInTheDarkTheme() {
		assertLabelsRead(CanvasPalette.DARK, "dark");
	}

	/** Documents the bug: the dark theme's own text colour is unreadable on these fills. */
	@Test
	public void theDarkThemesTextColourWouldNotRead() {
		for (Color fill : FILLS) {
			Color background = UShapeOOBNNode.labelBackground(fill);
			double ratio = CanvasPalette.contrast(CanvasPalette.DARK.text(), background);
			assertTrue("dark text colour on " + fill + " has contrast " + ratio, ratio < MIN_CONTRAST);
		}
	}

	@Test
	public void aMissingFillCountsAsWhite() {
		assertTrue(UShapeOOBNNode.labelBackground(null).equals(Color.WHITE));
	}

	private static void assertLabelsRead(CanvasPalette palette, String theme) {
		for (Color fill : FILLS) {
			Color background = UShapeOOBNNode.labelBackground(fill);
			Color label = UShapeOOBNNode.labelColor(fill, palette);
			double ratio = CanvasPalette.contrast(label, background);
			assertTrue(theme + ": label " + label + " on " + background + " has contrast " + ratio,
					ratio >= MIN_CONTRAST);
		}
	}
}
