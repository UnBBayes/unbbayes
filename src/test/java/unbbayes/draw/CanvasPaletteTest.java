package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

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
			assertEquals(p.decisionFill(), p.themed(Color.orange, Role.FILL));
			assertEquals(p.utilityFill(), p.themed(Color.cyan, Role.FILL));
			assertEquals(p.nodeBorder(), p.themed(Color.blue, Role.LINE));
			assertEquals(p.text(), p.themed(Color.blue, Role.TEXT));
			assertEquals(p.accent(), p.themed(Color.red, Role.LINE));
			assertEquals(p.canvas(), p.themed(Color.white, Role.BACKGROUND));
			assertEquals(p.nodeFillTop(), p.themed(Color.white, Role.FILL));
		}
	}

	/**
	 * Red and blue fills are colours someone chose ("colour L red"), not the legacy outline
	 * colours: they stay, in both themes, while red and blue outlines still follow the theme
	 * (#1683: a red node showed the accent blue).
	 */
	@Test
	public void redAndBlueFillsStay() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			assertEquals(Color.red, p.themed(Color.red, Role.FILL));
			assertEquals(Color.blue, p.themed(Color.blue, Role.FILL));
			assertEquals(p.accent(), p.themed(Color.red, Role.LINE));
			assertEquals(p.nodeBorder(), p.themed(Color.blue, Role.LINE));
		}
	}

	/**
	 * The selection border (the accent) against common chosen fills (#1683, the Product
	 * designer's check). Many are under 3:1 against the border (red 1.3:1 in light, magenta
	 * 1.2:1 in dark). The border still stands at 3:1 or more against the canvas (4.8:1 light,
	 * 7.3:1 dark), so a selected node's edge is always visible; the halo adds a soft glow
	 * outside it but, at alpha 70, is not 3:1 on its own. Java's named colours stand in for
	 * the picker's swatches: the canvas uses Swing's JColorChooser, which has no fixed eight.
	 */
	@Test
	public void selectionStaysVisibleOnChosenFills() {
		// pure yellow, green, orange and cyan are the node types' legacy default fills, mapped to
		// the theme on purpose (mapsLegacyColoursToThePalette); the others are kept as chosen
		Color[] kept = {Color.red, Color.blue, Color.magenta, Color.gray, new Color(0xE11D48)};
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			assertTrue(CanvasPalette.contrast(p.accent(), p.canvas()) >= 3);
			for (Color fill : kept) {
				assertEquals(fill, p.themed(fill, Role.FILL));
				assertTrue(fill.toString(), !fill.equals(p.accent()));
			}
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
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			// WCAG contrast of at least 7:1 (AAA) for canvas text
			assertAtLeast(7, p.text(), p.canvas());
			// and on every default node fill, where labels are drawn
			assertAtLeast(7, p.text(), p.nodeFill());
			assertAtLeast(7, p.text(), p.explanationFill());
			assertAtLeast(7, p.text(), p.decisionFill());
			assertAtLeast(7, p.text(), p.utilityFill());
			// secondary text (probabilities) still meets AA on cards
			assertAtLeast(4.5, p.mutedText(), p.nodeFill());
		}
	}

	@Test
	public void graphicsContrastWithTheirBackground() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			// WCAG 1.4.11: 3:1 for meaningful graphics
			assertAtLeast(3, p.arc(), p.canvas());
			assertAtLeast(3, p.accent(), p.canvas());
			assertAtLeast(3, p.accent(), p.nodeFill());
			assertAtLeast(3, p.evidence(), p.nodeFill());
			for (NodeStyle.Kind kind : NodeStyle.Kind.values()) {
				assertAtLeast(3, p.badge(kind), p.nodeFill());
			}
		}
	}

	@Test
	public void gridAndCardsAreQuietButVisible() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			double grid = CanvasPalette.contrast(p.grid(), p.canvas());
			assertTrue("grid visible: " + grid, grid > 1.1);
			assertTrue("grid quiet: " + grid, grid < 1.6);
			// cards stand apart from the canvas without a heavy outline
			assertNotEquals(p.canvas(), p.nodeFill());
		}
	}

	@Test
	public void typeBadgesAreDistinct() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			assertNotEquals(p.badge(NodeStyle.Kind.CHANCE), p.badge(NodeStyle.Kind.DECISION));
			assertNotEquals(p.badge(NodeStyle.Kind.DECISION), p.badge(NodeStyle.Kind.UTILITY));
			assertNotEquals(p.badge(NodeStyle.Kind.CHANCE), p.badge(NodeStyle.Kind.UTILITY));
			assertNotEquals(p.decisionFill(), p.utilityFill());
		}
	}

	@Test
	public void contrastMatchesWcag() {
		assertEquals(21, CanvasPalette.contrast(Color.black, Color.white), 0.01);
		assertEquals(1, CanvasPalette.contrast(Color.gray, Color.gray), 0.0001);
		assertEquals(0, CanvasPalette.relativeLuminance(Color.black), 0);
		assertEquals(1, CanvasPalette.relativeLuminance(Color.white), 0.0001);
	}

	@Test
	public void textOnPicksAReadableColourForAnyFill() {
		// the theme's own text where it reads
		assertEquals(CanvasPalette.DARK.text(), CanvasPalette.DARK.textOn(CanvasPalette.DARK.nodeFill()));
		assertEquals(CanvasPalette.LIGHT.text(), CanvasPalette.LIGHT.textOn(null));
		// a yellow node in the dark theme gets dark text, a navy node in the light theme white
		assertEquals(CanvasPalette.LIGHT.text(), CanvasPalette.DARK.textOn(Color.yellow));
		assertEquals(Color.white, CanvasPalette.LIGHT.textOn(new Color(0x1A3670)));
		for (Color fill : new Color[] {Color.yellow, Color.orange, Color.cyan, Color.red, Color.blue,
				Color.black, Color.white, Color.gray, new Color(0x1A3670)}) {
			for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
				assertAtLeast(4.5, p.textOn(fill), fill);
			}
		}
	}

	/**
	 * The MFrag node colours (#2876), in both themes: each line is at least 3:1 against the canvas and its own
	 * fill, and both text colours at least 4.5:1 on the fill.
	 */
	@Test
	public void mfragNodesHaveEnoughContrast() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			Set<Color> lines = new HashSet<Color>();
			for (CanvasPalette.MFragNode kind : CanvasPalette.MFragNode.values()) {
				assertAtLeast(3, p.line(kind), p.canvas());
				assertAtLeast(3, p.line(kind), p.fill(kind));
				assertAtLeast(4.5, p.text(), p.fill(kind));
				assertAtLeast(4.5, p.mutedText(), p.fill(kind));
				assertTrue("a line of its own: " + kind, lines.add(p.line(kind)));
			}
		}
	}

	/** Decision and utility nodes look the same in an MFrag as in an influence diagram. */
	@Test
	public void medgNodesMatchTheInfluenceDiagram() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			assertEquals(p.badge(NodeStyle.Kind.DECISION), p.line(CanvasPalette.MFragNode.DECISION));
			assertEquals(p.decisionFill(), p.fill(CanvasPalette.MFragNode.DECISION));
			assertEquals(p.badge(NodeStyle.Kind.UTILITY), p.line(CanvasPalette.MFragNode.UTILITY));
			assertEquals(p.utilityFill(), p.fill(CanvasPalette.MFragNode.UTILITY));
		}
	}

	/** Card outlines are at least 3:1 where they are drawn, which the decorative border is not. */
	@Test
	public void outlineIsVisibleAndTheOldBorderStays() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			assertAtLeast(3, p.outline(), p.canvas());
			assertAtLeast(3, p.outline(), p.nodeFill());
		}
		assertEquals(new Color(0xCDD3DC), CanvasPalette.LIGHT.nodeBorder());
		assertEquals(new Color(0x343A46), CanvasPalette.DARK.nodeBorder());
	}

	/** The roles of Core 5.0's windows (#2980), against the backgrounds that the design page names. */
	@Test
	public void newWindowRolesHaveEnoughContrast() {
		for (CanvasPalette p : new CanvasPalette[] {CanvasPalette.LIGHT, CanvasPalette.DARK}) {
			for (Color role : new Color[] {p.controlOutline(), p.observed(), p.mostLikely(), p.otherStates()}) {
				assertAtLeast(3, role, p.canvas());
				assertAtLeast(3, role, p.nodeFill());
			}
			assertAtLeast(4.5, p.mostLikely(), p.canvas());
			for (Color background : new Color[] {p.canvas(), p.nodeFill()}) {
				assertAtLeast(4.5, p.text(), background);
				assertAtLeast(4.5, p.mutedText(), background);
			}
		}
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

	private static void assertAtLeast(double min, Color a, Color b) {
		double ratio = CanvasPalette.contrast(a, b);
		assertTrue(a + " on " + b + ": " + ratio, ratio >= min);
	}
}
