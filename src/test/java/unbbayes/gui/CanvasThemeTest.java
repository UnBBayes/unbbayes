package unbbayes.gui;

import static org.junit.Assert.assertEquals;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.swing.UIManager;

import org.junit.AfterClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.GridPreferenceTestSupport;
import unbbayes.draw.UShape;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Paints a real network canvas off-screen in the light and dark look and feel and checks
 * that it uses {@link CanvasPalette} (issue #6).
 * <p>
 * Runs on the event dispatch thread, so the window's own layout cannot redraw the canvas
 * in the middle of a test (issue #64).
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class CanvasThemeTest {

	@AfterClass
	public static void restoreLightLaf() {
		FlatLightLaf.setup();
	}

	private GraphPane paintCanvas() throws Exception {
		File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
		NetworkWindow window = new NetworkWindow(net);
		GraphPane pane = window.getGraphPane();
		pane.setSize(800, 600);
		pane.update();
		return pane;
	}

	private static Color pixel(GraphPane pane, int x, int y) {
		BufferedImage img = new BufferedImage(pane.getWidth(), pane.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		pane.paint(g);
		g.dispose();
		return new Color(img.getRGB(x, y));
	}

	private void checkTheme(CanvasPalette expected) throws Exception {
		assertEquals(expected, CanvasPalette.current());
		GraphPane pane = paintCanvas();
		// bottom-right corner is empty canvas in ChestClinic2
		assertEquals(expected.canvas(), pixel(pane, pane.getWidth() - 3, pane.getHeight() - 3));
		assertEquals(expected.canvas(), pane.getBackground());
		Node first = pane.getController().getNetwork().getNodes().get(0);
		UShape shape = pane.getNodeUShape(first);
		assertEquals(expected.nodeBorder(), shape.getLineColor());
		// the model's colour must not change with the theme
		assertEquals(Color.yellow, first.getColor());
	}

	@Test
	public void lightLookAndFeelPaintsLightCanvas() throws Exception {
		FlatLightLaf.setup();
		checkTheme(CanvasPalette.LIGHT);
	}

	@Test
	public void darkLookAndFeelPaintsDarkCanvas() throws Exception {
		FlatDarkLaf.setup();
		checkTheme(CanvasPalette.DARK);
	}

	@Test
	public void canvasFollowsALiveThemeSwitch() throws Exception {
		FlatLightLaf.setup();
		GraphPane pane = paintCanvas();
		assertEquals(CanvasPalette.LIGHT.canvas(), pane.getBackground());
		FlatDarkLaf.setup();
		assertEquals(UIManager.getLookAndFeel().getName(), "FlatLaf Dark");
		assertEquals(CanvasPalette.DARK.canvas(), pane.getBackground());
	}

	/**
	 * Resize handles of a selected node are filled with the palette accent, like the
	 * selection frame (visual review: they used to be a white-to-blue gradient).
	 */
	@Test
	public void resizeHandlesUseTheAccentColour() throws Exception {
		for (boolean dark : new boolean[] { false, true }) {
			if (dark) {
				FlatDarkLaf.setup();
			} else {
				FlatLightLaf.setup();
			}
			CanvasPalette palette = CanvasPalette.current();
			GraphPane pane = paintCanvas();
			Node first = pane.getController().getNetwork().getNodes().get(0);
			UShape shape = pane.getNodeUShape(first);
			shape.setState(UShape.STATE_SELECTED, null);
			unbbayes.draw.UShapeSizeBtn handle = null;
			for (java.awt.Component child : shape.getComponents()) {
				if (child instanceof unbbayes.draw.UShapeSizeBtn) {
					handle = (unbbayes.draw.UShapeSizeBtn) child;
					break;
				}
			}
			org.junit.Assert.assertNotNull("a selected node shows resize handles", handle);
			BufferedImage img = new BufferedImage(handle.getWidth(), handle.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = img.createGraphics();
			handle.paintComponent(g);
			g.dispose();
			assertEquals(palette.accent(), new Color(img.getRGB(handle.getWidth() / 2, handle.getHeight() / 2)));
		}
	}

	/**
	 * The canvas paints a quiet dot grid, which can be turned off (it is left out of
	 * exported images).
	 */
	@Test
	public void canvasPaintsADotGridThatCanBeTurnedOff() throws Exception {
		// the grid follows the user's View menu choice: test against the default, not
		// whatever the person running the tests picked (issue #32)
		GridPreferenceTestSupport.useScratchNode();
		try {
			checkDotGrid();
		} finally {
			GridPreferenceTestSupport.restore();
		}
	}

	private void checkDotGrid() throws Exception {
		for (boolean dark : new boolean[] { false, true }) {
			if (dark) {
				FlatDarkLaf.setup();
			} else {
				FlatLightLaf.setup();
			}
			CanvasPalette palette = CanvasPalette.current();
			GraphPane pane = paintCanvas();
			// a grid dot near the empty bottom-right corner (dots every 20 px from 10 px)
			int x = 790, y = 590;
			assertEquals(palette.grid(), pixel(pane, x, y));
			assertEquals(palette.canvas(), pixel(pane, x + 5, y + 5));
			pane.setShowGrid(false);
			assertEquals(palette.canvas(), pixel(pane, x, y));
		}
	}
}
