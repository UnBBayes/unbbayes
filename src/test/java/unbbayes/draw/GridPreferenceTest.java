package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.prefs.Preferences;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

/**
 * Tests for {@link GridPreference} and how {@link UCanvas} follows it (issue #32). The
 * setting is stored in a throw-away preference node, so the user's real choice is left
 * alone.
 */
public class GridPreferenceTest {

	private Preferences node;

	@Before
	public void useScratchPreferences() {
		node = Preferences.userRoot().node("unbbayes-tests/grid-" + System.nanoTime());
		GridPreference.useNodeForTests(node);
	}

	@After
	public void restorePreferences() throws Exception {
		GridPreference.useNodeForTests(null);
		node.removeNode();
	}

	@Test
	public void gridIsOnByDefault() {
		assertTrue(GridPreference.DEFAULT);
		assertTrue(GridPreference.isShowGrid());
	}

	@Test
	public void choiceIsSavedInThePreferences() {
		GridPreference.setShowGrid(false);
		assertFalse(GridPreference.isShowGrid());
		assertFalse(node.getBoolean(GridPreference.KEY, true));

		// read back after a "restart": the cache is dropped, the stored value stays
		GridPreference.useNodeForTests(node);
		assertFalse(GridPreference.isShowGrid());

		GridPreference.setShowGrid(true);
		assertTrue(node.getBoolean(GridPreference.KEY, false));
	}

	@Test
	public void savedValueIsReadOnFirstUse() {
		node.putBoolean(GridPreference.KEY, false);
		GridPreference.useNodeForTests(node);
		assertFalse(GridPreference.isShowGrid());
	}

	@Test
	public void canvasFollowsThePreferenceUnlessSetOnIt() {
		UCanvas canvas = new UCanvas();
		assertTrue(canvas.isShowGrid());
		GridPreference.setShowGrid(false);
		assertFalse("follows the View menu", canvas.isShowGrid());

		canvas.setShowGrid(true);
		assertTrue("its own setting wins", canvas.isShowGrid());
		GridPreference.setShowGrid(false);
		assertTrue(canvas.isShowGrid());

		canvas.useGridPreference();
		assertFalse("follows the View menu again", canvas.isShowGrid());
	}

	@Test
	public void suppressingTheGridKeepsTheSetting() {
		UCanvas canvas = new UCanvas();
		canvas.setGridSuppressed(true);
		assertTrue(canvas.isGridSuppressed());
		assertTrue("the setting itself is unchanged", canvas.isShowGrid());
		canvas.setGridSuppressed(false);
		assertFalse(canvas.isGridSuppressed());
	}

	/** Paints an empty canvas and returns the colour of a grid-dot position. */
	private static Color gridPixel(UCanvas canvas) {
		canvas.setSize(100, 100);
		BufferedImage img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		canvas.paint(g);
		g.dispose();
		// dots every GRID_SPACING px, starting at half a step
		int at = NodeStyle.GRID_SPACING / 2 + NodeStyle.GRID_SPACING;
		return new Color(img.getRGB(at, at));
	}

	@Test
	public void paintsTheGridOnlyWhenShownAndNotSuppressed() {
		FlatLightLaf.setup();
		CanvasPalette palette = CanvasPalette.current();
		UCanvas canvas = new UCanvas();
		assertEquals(palette.grid(), gridPixel(canvas));

		GridPreference.setShowGrid(false);
		assertEquals(palette.canvas(), gridPixel(canvas));

		GridPreference.setShowGrid(true);
		canvas.setGridSuppressed(true);
		assertEquals(palette.canvas(), gridPixel(canvas));
	}
}
