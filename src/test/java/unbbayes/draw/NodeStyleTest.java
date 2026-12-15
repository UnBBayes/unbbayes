package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import org.junit.Test;

/** Unit tests for {@link NodeStyle}. */
public class NodeStyleTest {

	private static final CanvasPalette P = CanvasPalette.LIGHT;
	private static final Color LINE = new Color(1, 2, 3);

	@Test
	public void borderShowsHoverSelectionAndEvidence() {
		assertEquals(LINE, NodeStyle.borderColor(P, LINE, false, false, false));
		assertEquals(P.nodeBorder(), NodeStyle.borderColor(P, null, false, false, false));
		assertEquals(P.accent(), NodeStyle.borderColor(P, LINE, true, false, false));
		assertEquals(P.accent(), NodeStyle.borderColor(P, LINE, false, true, false));
		assertEquals(P.evidence(), NodeStyle.borderColor(P, LINE, false, false, true));
		// selection wins over evidence, so you can see what you clicked
		assertEquals(P.accent(), NodeStyle.borderColor(P, LINE, false, true, true));

		assertEquals(NodeStyle.BORDER_WIDTH, NodeStyle.borderWidth(false, false, false), 0);
		assertEquals(NodeStyle.EMPHASIS_WIDTH, NodeStyle.borderWidth(true, false, false), 0);
		assertEquals(NodeStyle.EMPHASIS_WIDTH, NodeStyle.borderWidth(false, false, true), 0);
	}

	/**
	 * The compiled card's size, shared by the canvas and {@code layout_network} (#2046): at least
	 * {@link NodeStyle#CARD_MIN_WIDTH} wide, wider nodes keep their width, and one row per state.
	 */
	@Test
	public void cardSizeIsSharedAndGrowsWithStates() {
		assertEquals(NodeStyle.CARD_MIN_WIDTH, NodeStyle.cardWidth(80));
		assertEquals(NodeStyle.CARD_MIN_WIDTH, NodeStyle.cardWidth(NodeStyle.CARD_MIN_WIDTH));
		assertEquals(400, NodeStyle.cardWidth(400));
		assertEquals(NodeStyle.cardHeight(2) + 4 * NodeStyle.STATE_ROW_HEIGHT, NodeStyle.cardHeight(6));
		assertEquals(NodeStyle.cardHeight(6), NodeStyle.cardHeight(6, NodeStyle.STATE_ROW_HEIGHT));
		// the margin above and below, the title row and the bottom padding, with no state rows
		assertEquals(UShape.GAP * 2 + NodeStyle.HEADER_HEIGHT + NodeStyle.CARD_BOTTOM_PADDING,
				NodeStyle.cardHeight(0, 99));
		// the headless copy the layout uses has the canvas's own margin
		assertEquals(UShape.GAP, unbbayes.prs.NodeCardSize.MARGIN);
		assertEquals(NodeStyle.cardHeight(3), unbbayes.prs.NodeCardSize.height(3));
	}

	@Test
	public void haloIsTranslucentAccent() {
		Color halo = NodeStyle.haloColor(P);
		assertEquals(NodeStyle.HALO_ALPHA, halo.getAlpha());
		assertEquals(P.accent().getRGB() & 0xFFFFFF, halo.getRGB() & 0xFFFFFF);
	}

	@Test
	public void barFillIsProportionalAndKeepsSmallValuesVisible() {
		assertEquals(0, NodeStyle.barFill(0, 100));
		assertEquals(0, NodeStyle.barFill(Double.NaN, 100));
		assertEquals(0, NodeStyle.barFill(-1, 100));
		assertEquals(2, NodeStyle.barFill(0.001, 100));
		assertEquals(50, NodeStyle.barFill(0.5, 100));
		assertEquals(100, NodeStyle.barFill(1, 100));
		assertEquals(100, NodeStyle.barFill(3, 100));
		assertEquals(0, NodeStyle.barFill(0.5, 0));
	}

	@Test
	public void shapesKeepTheClassicTypesApart() {
		double x = 10, y = 10, w = 60, h = 40;
		Shape pill = NodeStyle.outline(NodeStyle.Kind.CHANCE, x, y, w, h);
		Shape decision = NodeStyle.outline(NodeStyle.Kind.DECISION, x, y, w, h);
		Shape utility = NodeStyle.outline(NodeStyle.Kind.UTILITY, x, y, w, h);
		double cx = x + w / 2, cy = y + h / 2;
		for (Shape s : new Shape[] {pill, decision, utility}) {
			assertTrue(s.contains(cx, cy));
			assertFalse(s.contains(x - 1, cy));
			assertEquals(new Rectangle2D.Double(x, y, w, h), s.getBounds2D());
		}
		// near a corner: only the rectangle-like decision node reaches it
		assertTrue(decision.contains(x + w - 4, y + 4));
		assertFalse(pill.contains(x + w - 4, y + 4));
		assertFalse(utility.contains(x + w - 4, y + 4));
		// the pill reaches further sideways than the diamond at the same height
		assertTrue(pill.contains(x + 5, y + h / 2 - 8));
		assertFalse(utility.contains(x + 5, y + h / 2 - 8));
	}

	@Test
	public void cardHeightGrowsByOneRowPerState() {
		assertEquals(UShape.GAP * 2 + NodeStyle.HEADER_HEIGHT + NodeStyle.CARD_BOTTOM_PADDING,
				NodeStyle.cardHeight(0));
		assertEquals(NodeStyle.STATE_ROW_HEIGHT * 3, NodeStyle.cardHeight(3) - NodeStyle.cardHeight(0));
		assertEquals(NodeStyle.cardHeight(0), NodeStyle.cardHeight(-2));
	}

	@Test
	public void fitShortensWithAnEllipsisOnlyWhenNeeded() {
		FontMetrics fm = metrics();
		assertEquals("Smoker", NodeStyle.fit(fm, "Smoker", 500));
		String fitted = NodeStyle.fit(fm, "Tuberculosis or cancer", 60);
		assertTrue(fitted, fitted.endsWith("…"));
		assertTrue(fm.stringWidth(fitted) <= 60);
		assertTrue(fitted.length() > 1);
		assertEquals("…", NodeStyle.fit(fm, "Tuberculosis", 1));
	}

	@Test
	public void labelIsCentredUnlessItWouldHitTheBadge() {
		// short label: centred on the node
		assertEquals(10 + (60 - 10) / 2, NodeStyle.labelX(10, 60, 10));
		// long label: starts right of the badge
		int x = NodeStyle.labelX(10, 60, 40);
		assertTrue(x >= 10 + NodeStyle.LABEL_INSET_LEFT);
	}

	@Test
	public void arrowHeadPointsAtTheTarget() {
		Shape head = NodeStyle.arrowHead(0, 0, 100, 0, 1f);
		Rectangle2D b = head.getBounds2D();
		assertEquals(100, b.getMaxX(), 1e-9);
		assertEquals(100 - NodeStyle.ARROW_LENGTH, b.getMinX(), 1e-9);
		assertEquals(NodeStyle.ARROW_HALF_WIDTH * 2, b.getHeight(), 1e-9);
		// the first point is the tip
		double[] c = new double[6];
		PathIterator it = head.getPathIterator(null);
		it.currentSegment(c);
		assertEquals(100, c[0], 1e-9);
		assertEquals(0, c[1], 1e-9);
		// thicker arcs get bigger heads
		Rectangle2D thick = NodeStyle.arrowHead(0, 0, 100, 0, 3f).getBounds2D();
		assertTrue(thick.getWidth() > b.getWidth());
	}

	@Test
	public void fontsHaveTheDocumentedStyles() {
		assertEquals(Font.PLAIN, NodeStyle.labelFont().getStyle());
		assertEquals(Font.BOLD, NodeStyle.titleFont().getStyle());
		assertTrue(NodeStyle.stateFont().getSize2D() < NodeStyle.labelFont().getSize2D());
	}

	private static FontMetrics metrics() {
		BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setFont(NodeStyle.labelFont());
		FontMetrics fm = g.getFontMetrics();
		g.dispose();
		return fm;
	}
}
