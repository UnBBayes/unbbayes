package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;

import org.junit.Test;

import unbbayes.draw.CanvasPalette.Role;

/** Unit tests for {@link CanvasPalette}. */
public class CanvasPaletteTest {

	@Test
	public void picksDarkPaletteForDarkBackgrounds() {
		assertSame(CanvasPalette.DARK, CanvasPalette.forBackground(new Color(0x1E1E1E)));
		assertSame(CanvasPalette.LIGHT, CanvasPalette.forBackground(new Color(0xECECEC)));
		assertSame(CanvasPalette.LIGHT, CanvasPalette.forBackground(null));
	}

	@Test
	public void mapsLegacyColoursToThePalette() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			assertEquals(p.nodeFill(), p.themed(Color.yellow, Role.FILL));
			assertEquals(p.explanationFill(), p.themed(Color.green, Role.FILL));
			assertEquals(p.nodeBorder(), p.themed(Color.blue, Role.LINE));
			assertEquals(p.text(), p.themed(Color.blue, Role.TEXT));
			assertEquals(p.accent(), p.themed(Color.red, Role.LINE));
			assertEquals(p.canvas(), p.themed(Color.white, Role.BACKGROUND));
			assertEquals(p.nodeFillTop(), p.themed(Color.white, Role.FILL));
		}
	}

	@Test
	public void keepsColoursTheUserChose() {
		Color custom = new Color(12, 200, 99);
		assertSame(custom, CanvasPalette.DARK.themed(custom, Role.FILL));
		assertNull(CanvasPalette.DARK.themed(null, Role.FILL));
	}

	@Test
	public void textContrastsWithCanvasInBothThemes() {
		// WCAG contrast of at least 7:1 (AAA) for canvas text
		assertTrue(contrast(CanvasPalette.LIGHT.text(), CanvasPalette.LIGHT.canvas()) >= 7);
		assertTrue(contrast(CanvasPalette.DARK.text(), CanvasPalette.DARK.canvas()) >= 7);
		// and with the node fill, where labels are drawn
		assertTrue(contrast(CanvasPalette.LIGHT.text(), CanvasPalette.LIGHT.nodeFill()) >= 7);
		assertTrue(contrast(CanvasPalette.DARK.text(), CanvasPalette.DARK.nodeFill()) >= 7);
	}

	@Test
	public void barColourGoesFromLowToHigh() {
		CanvasPalette p = CanvasPalette.LIGHT;
		assertEquals(p.barLow(), p.barColor(0));
		assertEquals(p.barHigh(), p.barColor(1));
		assertEquals(p.barHigh(), p.barColor(5)); // clamped
		assertNotEquals(p.barLow(), p.barColor(0.5));
	}

	@Test
	public void darkPaletteKnowsItIsDark() {
		assertTrue(CanvasPalette.DARK.isDarkPalette());
		assertFalse(CanvasPalette.LIGHT.isDarkPalette());
	}

	private static double luminance(Color c) {
		double[] rgb = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
		for (int i = 0; i < 3; i++) {
			rgb[i] = rgb[i] <= 0.03928 ? rgb[i] / 12.92 : Math.pow((rgb[i] + 0.055) / 1.055, 2.4);
		}
		return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2];
	}

	private static double contrast(Color a, Color b) {
		double la = luminance(a), lb = luminance(b);
		return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
	}
}
