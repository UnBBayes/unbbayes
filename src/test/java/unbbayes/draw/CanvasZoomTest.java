package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.junit.Test;

/**
 * Tests the zoom and pan arithmetic of {@link CanvasZoom} (issue #59).
 */
public class CanvasZoomTest {

	private static final double EPS = 1e-9;

	@Test
	public void clampKeepsZoomInRange() {
		assertEquals(CanvasZoom.MIN_ZOOM, CanvasZoom.clamp(0.01), EPS);
		assertEquals(CanvasZoom.MAX_ZOOM, CanvasZoom.clamp(100), EPS);
		assertEquals(1.5, CanvasZoom.clamp(1.5), EPS);
		assertEquals(1.0, CanvasZoom.clamp(Double.NaN), EPS);
		assertEquals(1.0, CanvasZoom.clamp(Double.POSITIVE_INFINITY), EPS);
	}

	@Test
	public void zoomInAndOutStepThroughTheLadder() {
		assertEquals(1.1, CanvasZoom.zoomIn(1.0), EPS);
		assertEquals(0.9, CanvasZoom.zoomOut(1.0), EPS);
		// from between two steps, go to the next one in that direction
		assertEquals(1.25, CanvasZoom.zoomIn(1.2), EPS);
		assertEquals(1.1, CanvasZoom.zoomOut(1.2), EPS);
		// ends of the ladder
		assertEquals(CanvasZoom.MAX_ZOOM, CanvasZoom.zoomIn(CanvasZoom.MAX_ZOOM), EPS);
		assertEquals(CanvasZoom.MIN_ZOOM, CanvasZoom.zoomOut(CanvasZoom.MIN_ZOOM), EPS);
		// in then out returns to 100%
		assertEquals(1.0, CanvasZoom.zoomOut(CanvasZoom.zoomIn(1.0)), EPS);
	}

	@Test
	public void wheelTowardsTheUserZoomsOut() {
		double out = CanvasZoom.wheelZoom(1.0, 1);
		double in = CanvasZoom.wheelZoom(1.0, -1);
		assertTrue(out < 1.0);
		assertTrue(in > 1.0);
		// one notch out then one notch in is back where it started
		assertEquals(1.0, CanvasZoom.wheelZoom(out, -1), EPS);
		// trackpads send fractions of a notch: small steps
		assertTrue(Math.abs(CanvasZoom.wheelZoom(1.0, 0.1) - 1.0) < 0.02);
		// never leaves the range
		assertEquals(CanvasZoom.MIN_ZOOM, CanvasZoom.wheelZoom(CanvasZoom.MIN_ZOOM, 50), EPS);
	}

	/**
	 * The model point under the anchor is the same before and after the zoom, for several
	 * zoom pairs and anchors: the defining property of "zoom around the pointer".
	 */
	@Test
	public void anchoredZoomKeepsThePointUnderTheAnchor() {
		Point[] viewPositions = { new Point(0, 0), new Point(250, 130), new Point(1200, 40) };
		Point[] anchors = { new Point(0, 0), new Point(400, 300), new Point(17, 523) };
		double[][] zooms = { { 1, 2 }, { 2, 1 }, { 1, 0.5 }, { 0.33, 4 }, { 1.37, 0.81 } };
		for (Point v : viewPositions) {
			for (Point a : anchors) {
				for (double[] z : zooms) {
					double modelX = (v.x + a.x) / z[0];
					double modelY = (v.y + a.y) / z[0];
					Point v2 = CanvasZoom.anchoredViewPosition(v, a, z[0], z[1]);
					// rounding to whole pixels moves the point by at most half a pixel
					assertEquals(modelX, (v2.x + a.x) / z[1], 0.5 / z[1] + EPS);
					assertEquals(modelY, (v2.y + a.y) / z[1], 0.5 / z[1] + EPS);
				}
			}
		}
	}

	@Test
	public void anchoredZoomExample() {
		// pointer 100 px into the viewport, scrolled 50 px: model x = 150 at 100%;
		// at 200% that is view x 300, so the viewport must scroll to 300 - 100 = 200
		assertEquals(new Point(200, 0), CanvasZoom.anchoredViewPosition(new Point(50, 0), new Point(100, 0), 1, 2));
	}

	@Test
	public void viewPositionIsClampedToTheCanvas() {
		Dimension view = new Dimension(1000, 800);
		Dimension extent = new Dimension(300, 200);
		assertEquals(new Point(0, 0), CanvasZoom.clampViewPosition(new Point(-5, -40), view, extent));
		assertEquals(new Point(700, 600), CanvasZoom.clampViewPosition(new Point(900, 900), view, extent));
		assertEquals(new Point(10, 20), CanvasZoom.clampViewPosition(new Point(10, 20), view, extent));
		// canvas smaller than the viewport: stays at the origin
		assertEquals(new Point(0, 0),
				CanvasZoom.clampViewPosition(new Point(10, 20), new Dimension(100, 100), extent));
	}

	@Test
	public void fitZoomShowsTheWholeContentWithAMargin() {
		Rectangle content = new Rectangle(0, 0, 1000, 500);
		Dimension extent = new Dimension(548, 548);
		// width limits: (548 - 2 * 24) / 1000
		assertEquals(0.5, CanvasZoom.fitZoom(content, extent), EPS);
		// a tiny network is not blown up past the fit maximum
		assertEquals(CanvasZoom.MAX_FIT_ZOOM, CanvasZoom.fitZoom(new Rectangle(0, 0, 10, 10), extent), EPS);
		// a huge one stops at the minimum
		assertEquals(CanvasZoom.MIN_ZOOM, CanvasZoom.fitZoom(new Rectangle(0, 0, 100000, 10), extent), EPS);
		// nothing to fit: 100%
		assertEquals(1.0, CanvasZoom.fitZoom(new Rectangle(), extent), EPS);
		assertEquals(1.0, CanvasZoom.fitZoom(null, extent), EPS);
	}

	@Test
	public void modelAndViewConversionsAreInverse() {
		Point2D model = new Point2D.Double(123.5, 77);
		for (double zoom : new double[] { 0.1, 0.5, 1, 1.75, 4 }) {
			Point2D view = CanvasZoom.toView(model, zoom);
			assertEquals(123.5 * zoom, view.getX(), EPS);
			Point2D back = CanvasZoom.toModel(view, zoom);
			assertEquals(model.getX(), back.getX(), EPS);
			assertEquals(model.getY(), back.getY(), EPS);
		}
	}

	@Test
	public void viewRectangleCoversTheModelRectangle() {
		Rectangle2D model = new Rectangle2D.Double(10.3, 20.6, 33.3, 7.1);
		for (double zoom : new double[] { 0.33, 0.5, 1, 1.5, 2.5 }) {
			Rectangle view = CanvasZoom.toView(model, zoom);
			assertTrue(view.getX() <= model.getX() * zoom);
			assertTrue(view.getY() <= model.getY() * zoom);
			assertTrue(view.getMaxX() >= model.getMaxX() * zoom - EPS);
			assertTrue(view.getMaxY() >= model.getMaxY() * zoom - EPS);
			// and not by more than a pixel on each side
			assertTrue(view.getWidth() <= model.getWidth() * zoom + 2);
		}
		assertEquals(new Rectangle(20, 40, 160, 120), CanvasZoom.toView(new Rectangle(10, 20, 80, 60), 2));
	}

	/**
	 * A component at model (100, 40) on a 200% canvas is drawn at view (200, 80). Swing
	 * measures the pointer from (100, 40) (where it would be at 100%): a pointer at view
	 * (230, 100) is reported at (130, 60), and is really model (115, 50), i.e. (15, 10)
	 * inside the component.
	 */
	@Test
	public void unzoomLocalCorrectsSwingCoordinates() {
		assertEquals(15, CanvasZoom.unzoomLocal(130, 100, 2), EPS);
		assertEquals(10, CanvasZoom.unzoomLocal(60, 40, 2), EPS);
		// at 50%: drawn at view (50, 20); pointer at view (60, 25) is reported at (-40, -15)
		assertEquals(20, CanvasZoom.unzoomLocal(-40, 100, 0.5), EPS);
		assertEquals(10, CanvasZoom.unzoomLocal(-15, 40, 0.5), EPS);
		// at 100% nothing changes
		assertEquals(7, CanvasZoom.unzoomLocal(7, 100, 1), EPS);
	}

	@Test
	public void formatShowsWholePercent() {
		assertEquals("100%", CanvasZoom.format(1));
		assertEquals("67%", CanvasZoom.format(0.67));
		assertEquals("50%", CanvasZoom.format(0.5));
		assertEquals("400%", CanvasZoom.format(4));
		assertEquals("88%", CanvasZoom.format(0.8781));
	}

	@Test
	public void gridIsThinnedWhenZoomedOut() {
		assertEquals(NodeStyle.GRID_SPACING, UCanvas.gridStep(1));
		assertEquals(NodeStyle.GRID_SPACING, UCanvas.gridStep(2));
		for (double zoom : new double[] { 0.1, 0.25, 0.33, 0.5 }) {
			int step = UCanvas.gridStep(zoom);
			assertTrue(step * zoom >= UCanvas.MIN_GRID_SCREEN_SPACING);
			assertEquals(0, step % NodeStyle.GRID_SPACING);
		}
	}
}
