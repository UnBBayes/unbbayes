package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.RepaintManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import unbbayes.draw.CanvasZoom;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Zoom and pan of the network canvas on a real network (issue #59): hit testing, selection,
 * dragging, paste position, arcs, popups and repaints at zoom factors other than 100%.
 * <p>
 * Mouse events are built the way Swing delivers them to a shape: relative to where the
 * shape would be at 100% (Swing does not know about the zoom), so these tests exercise
 * the same correction a real click goes through.
 * <p>
 * Each test runs on the event dispatch thread (issues #462 and #591). Run from the JUnit thread,
 * the tests raced with work Swing posts to the EDT on its own, such as the layout a
 * {@code revalidate()} queues, which moves the scroll pane's viewport. When that work ran in the
 * middle of a test, the zoom started from another view position and the anchor test was off by the
 * zoom factor (270 against 135 or 540): 3 failures in 100 headless runs of the class, none in 450
 * on the EDT. See {@link EdtTestSupport}.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class CanvasZoomBehaviourTest {

	private ProbabilisticNetwork net;
	private NetworkWindow window;
	private GraphPane pane;

	@Before
	public void setUp() throws Throwable {
		net = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		// build the window on the EDT, then let the work it queued finish before the test (#462)
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				window = new NetworkWindow(net);
				pane = window.getGraphPane();
				pane.update();
			}
		});
		EdtTestSupport.settle();
	}

	/** Closes the window, so the events it still has queued do not run during the next test. */
	@After
	public void tearDown() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
	}

	/** A node, picked by name. */
	private Node node(String name) {
		Node n = net.getNode(name);
		assertNotNull(name, n);
		return n;
	}

	/** The (current) shape of a node; the canvas rebuilds shapes on some events. */
	private UShape shape(Node n) {
		UShape s = pane.getNodeUShape(n);
		assertNotNull(n.getName(), s);
		return s;
	}

	/**
	 * A mouse event for {@code target} at a point of the canvas given in view pixels,
	 * with the coordinates Swing would report: relative to the target's unscaled location.
	 */
	private static MouseEvent swingEvent(Component target, UCanvas canvas, int id, int button, int modifiers,
			Point view, Point screen) {
		Point raw = new Point(view);
		for (Component c = target; c != null && c != canvas; c = c.getParent()) {
			raw.translate(-c.getX(), -c.getY());
		}
		return new MouseEvent(target, id, System.currentTimeMillis(), modifiers, raw.x, raw.y,
				screen == null ? 0 : screen.x, screen == null ? 0 : screen.y, 1, false, button);
	}

	/** View pixel position of a model point at the current zoom. */
	private Point view(double modelX, double modelY) {
		return new Point((int) Math.round(modelX * pane.getZoom()), (int) Math.round(modelY * pane.getZoom()));
	}

	@Test
	public void zoomingKeepsNodeAndShapeCoordinates() {
		Map<Node, Rectangle> bounds = new HashMap<Node, Rectangle>();
		Map<Node, String> positions = new HashMap<Node, String>();
		for (Node n : net.getNodes()) {
			bounds.put(n, shape(n).getBounds());
			positions.put(n, n.getPosition().toString());
		}
		Dimension modelSize = pane.getModelPreferredSize();
		final List<Object> fired = new ArrayList<Object>();
		pane.addPropertyChangeListener(UCanvas.ZOOM_PROPERTY, e -> fired.add(e.getNewValue()));

		pane.setZoom(2.0);

		assertEquals(2.0, pane.getZoom(), 0);
		assertEquals(1, fired.size());
		assertEquals(2.0, (Double) fired.get(0), 0);
		for (Node n : net.getNodes()) {
			assertEquals(n.getName(), bounds.get(n), shape(n).getBounds());
			assertEquals(n.getName(), positions.get(n), n.getPosition().toString());
		}
		// the component grows with the zoom; the network area it covers does not
		assertEquals(modelSize, pane.getModelPreferredSize());
		assertTrue(pane.getPreferredSize().width >= 2 * modelSize.width - 1);

		pane.resetZoom();
		assertEquals(1.0, pane.getZoom(), 0);
		assertEquals(modelSize, pane.getModelPreferredSize());
	}

	@Test
	public void zoomCommandsStepAndClamp() {
		pane.zoomIn();
		assertEquals(1.1, pane.getZoom(), 1e-9);
		pane.zoomOut();
		pane.zoomOut();
		assertEquals(0.9, pane.getZoom(), 1e-9);
		pane.setZoom(100);
		assertEquals(CanvasZoom.MAX_ZOOM, pane.getZoom(), 0);
		pane.setZoom(0);
		assertEquals(CanvasZoom.MIN_ZOOM, pane.getZoom(), 0);
		// a wheel zoom landing next to 100% snaps to it
		pane.setZoom(1.003);
		assertEquals(1.0, pane.getZoom(), 0);
	}

	@Test
	public void hitTestingFindsTheShapeDrawnUnderThePointer() {
		for (double zoom : new double[] { 0.5, 2.0 }) {
			pane.setZoom(zoom);
			for (Node n : net.getNodes()) {
				Rectangle b = shape(n).getBounds();
				Point centre = view(b.getCenterX(), b.getCenterY());
				assertSame(n.getName() + " at " + zoom, shape(n), pane.getComponentAt(centre));
			}
		}
		// at 200%, the place where a node would be at 100% shows something else
		pane.setZoom(2.0);
		UShape s = shape(node("Smoker"));
		Rectangle b = s.getBounds();
		assertNotSame(s, pane.getComponentAt((int) b.getCenterX(), (int) b.getCenterY()));
	}

	@Test
	public void clickingSelectsTheNodeAtHalfAndDoubleZoom() {
		for (double zoom : new double[] { 0.5, 2.0 }) {
			pane.setZoom(zoom);
			pane.setShapeStateAll(UShape.STATE_NONE, null);
			Node n = node("Smoker");
			UShape s = shape(n);
			Rectangle b = s.getBounds();
			Point centre = view(b.getCenterX(), b.getCenterY());
			s.dispatchEvent(swingEvent(s, pane, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1,
					InputEvent.BUTTON1_DOWN_MASK, centre, null));
			s.dispatchEvent(swingEvent(s, pane, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1, 0, centre, null));
			assertEquals("zoom " + zoom, UShape.STATE_SELECTED, shape(n).getState());
			assertTrue(pane.getSelectedGroup().contains(n));
		}
	}

	@Test
	public void draggingMovesTheNodeByThePointerDistanceInModelUnits() {
		pane.setZoom(2.0);
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		Node n = node("Smoker");
		UShape s = shape(n);
		Rectangle before = s.getBounds();
		Point start = view(before.getCenterX(), before.getCenterY());
		Point end = new Point(start.x + 40, start.y + 20); // 40 x 20 screen pixels at 200%
		s.dispatchEvent(swingEvent(s, pane, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1,
				InputEvent.BUTTON1_DOWN_MASK, start, null));
		s.dispatchEvent(swingEvent(s, pane, MouseEvent.MOUSE_DRAGGED, MouseEvent.NOBUTTON,
				InputEvent.BUTTON1_DOWN_MASK, end, null));
		s.dispatchEvent(swingEvent(s, pane, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1, 0, end, null));
		Rectangle after = shape(n).getBounds();
		assertEquals(before.x + 20, after.x);
		assertEquals(before.y + 10, after.y);
	}

	@Test
	public void pasteLandsUnderThePointerAtAnyZoom() {
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		shape(node("Asia")).setState(UShape.STATE_SELECTED, null);
		pane.copySelection();

		// at 100%, pointer at model (300, 200)
		pane.dispatchEvent(swingEvent(pane, pane, MouseEvent.MOUSE_MOVED, MouseEvent.NOBUTTON, 0,
				new Point(300, 200), null));
		List<Node> before = new ArrayList<Node>(net.getNodes());
		pane.pasteFromClipboard();
		Node atActualSize = newNode(before);

		// at 200%, the same model point is at view (600, 400)
		pane.setZoom(2.0);
		pane.dispatchEvent(swingEvent(pane, pane, MouseEvent.MOUSE_MOVED, MouseEvent.NOBUTTON, 0,
				new Point(600, 400), null));
		before = new ArrayList<Node>(net.getNodes());
		pane.pasteFromClipboard();
		Node atDoubleSize = newNode(before);

		assertEquals(atActualSize.getPosition().getX(), atDoubleSize.getPosition().getX(), 1e-9);
		assertEquals(atActualSize.getPosition().getY(), atDoubleSize.getPosition().getY(), 1e-9);
	}

	private Node newNode(List<Node> before) {
		for (Node n : net.getNodes()) {
			if (!before.contains(n)) {
				return n;
			}
		}
		throw new AssertionError("nothing was pasted");
	}

	@Test
	public void arcsKeepTheirModelEndpointsAndAreHitAtTheirZoomedPosition() {
		Map<Edge, Rectangle> before = new HashMap<Edge, Rectangle>();
		List<UShapeLine> lines = new ArrayList<UShapeLine>();
		for (Component c : pane.getComponents()) {
			if (c instanceof UShapeLine && ((UShapeLine) c).getEdge() != null) {
				lines.add((UShapeLine) c);
				before.put(((UShapeLine) c).getEdge(), c.getBounds());
			}
		}
		assertFalse(lines.isEmpty());
		pane.setZoom(2.0);
		for (UShapeLine line : lines) {
			line.update();
			assertEquals(before.get(line.getEdge()), line.getBounds());
			// the arc runs between the centres of its nodes, in model coordinates
			UShape source = line.getSource();
			UShape target = line.getTarget();
			double midX = (source.getCenterX() + target.getCenterX()) / 2.0;
			double midY = (source.getCenterY() + target.getCenterY()) / 2.0;
			assertTrue(line.getEdge().toString(), line.contain(midX, midY));
			// and Swing finds it under the zoomed midpoint
			Point raw = view(midX, midY);
			raw.translate(-line.getX(), -line.getY());
			assertTrue(line.getEdge().toString(), line.contains(raw.x, raw.y));
		}
	}

	@Test
	public void popupsOpenUnderThePointer() {
		final Object[] shown = new Object[3];
		JPopupMenu popup = new JPopupMenu() {
			private static final long serialVersionUID = 1L;

			@Override
			public void show(Component invoker, int x, int y) {
				shown[0] = invoker;
				shown[1] = x;
				shown[2] = y;
			}
		};
		UShape s = shape(node("Smoker"));
		pane.showPopup(popup, s, 10, 5);
		assertSame(s, shown[0]); // 100%: unchanged
		assertEquals(10, shown[1]);

		pane.setZoom(2.0);
		s = shape(node("Smoker"));
		pane.showPopup(popup, s, 10, 5);
		assertSame(pane, shown[0]);
		assertEquals((s.getX() + 10) * 2, shown[1]);
		assertEquals((s.getY() + 5) * 2, shown[2]);
	}

	/** In a scroll pane, laid out but not shown (validate() needs a peer, so lay out by hand). */
	private JScrollPane scrollPane(int width, int height) {
		JScrollPane scroll = new JScrollPane(pane);
		scroll.setSize(width, height);
		scroll.doLayout();
		scroll.getViewport().doLayout();
		return scroll;
	}

	@Test
	public void zoomKeepsTheModelPointUnderTheAnchorInAScrollPane() {
		JScrollPane scroll = scrollPane(300, 200);
		JViewport viewport = scroll.getViewport();
		viewport.setViewPosition(new Point(120, 60));
		Point anchor = new Point(150, 80);
		double modelX = (120 + 150) / 1.0;
		double modelY = (60 + 80) / 1.0;

		pane.setZoom(2.0, anchor);

		Point p = viewport.getViewPosition();
		assertEquals(modelX, (p.x + anchor.x) / 2.0, 0.5);
		assertEquals(modelY, (p.y + anchor.y) / 2.0, 0.5);

		// zooming back out around the same point returns to the same place
		pane.setZoom(1.0, anchor);
		p = viewport.getViewPosition();
		assertEquals(modelX, p.x + anchor.x, 1);
		assertEquals(modelY, p.y + anchor.y, 1);
	}

	@Test
	public void zoomToFitShowsEveryNode() {
		JScrollPane scroll = scrollPane(300, 200);
		pane.zoomToFit();
		Rectangle content = pane.getContentBounds();
		assertEquals(CanvasZoom.fitZoom(content, scroll.getViewport().getExtentSize()), pane.getZoom(), 1e-9);
		Rectangle visible = scroll.getViewport().getViewRect();
		Rectangle contentInView = CanvasZoom.toView(content, pane.getZoom());
		assertTrue(visible + " should contain " + contentInView, visible.contains(contentInView));
	}

	@Test
	public void ctrlWheelZoomsAndThePlainWheelScrolls() {
		JScrollPane scroll = scrollPane(300, 200);
		Point at = new Point(100, 100);
		MouseWheelEvent zoomOut = new MouseWheelEvent(pane, MouseEvent.MOUSE_WHEEL, 0L, InputEvent.CTRL_DOWN_MASK,
				at.x, at.y, 0, 0, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1, 1.0);
		pane.dispatchEvent(zoomOut);
		assertTrue(pane.getZoom() < 1.0);

		pane.resetZoom();
		scroll.getViewport().setViewPosition(new Point(0, 0));
		MouseWheelEvent down = new MouseWheelEvent(pane, MouseEvent.MOUSE_WHEEL, 0L, 0, at.x, at.y, 0, 0, 0, false,
				MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1, 1.0);
		pane.dispatchEvent(down);
		assertEquals(1.0, pane.getZoom(), 0);
		assertTrue(scroll.getViewport().getViewPosition().y > 0);
	}

	@Test
	public void middleDragPansEvenWhenItStartsOnANode() {
		JScrollPane scroll = scrollPane(300, 200);
		pane.setZoom(2.0);
		JViewport viewport = scroll.getViewport();
		viewport.setViewPosition(new Point(200, 100));
		UShape s = shape(node("Smoker"));
		Rectangle before = s.getBounds();
		Point onNode = view(before.getCenterX(), before.getCenterY());
		Point screen = new Point(500, 500);

		s.dispatchEvent(swingEvent(s, pane, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON2,
				InputEvent.BUTTON2_DOWN_MASK, onNode, screen));
		assertTrue(pane.isNavigating());
		s.dispatchEvent(swingEvent(s, pane, MouseEvent.MOUSE_DRAGGED, MouseEvent.NOBUTTON,
				InputEvent.BUTTON2_DOWN_MASK, onNode, new Point(470, 480)));
		s.dispatchEvent(swingEvent(s, pane, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON2, 0, onNode,
				new Point(470, 480)));

		// the content follows the pointer: 30 px left, 20 px up means scrolling right and down
		assertEquals(new Point(230, 120), viewport.getViewPosition());
		assertFalse(pane.isNavigating());
		assertEquals(before, shape(node("Smoker")).getBounds()); // the node did not move
	}

	@Test
	public void actualSizeIsUsedForImagesAndThenRestored() {
		scrollPane(300, 200);
		pane.setZoom(2.0);
		final double[] during = new double[1];
		pane.runAtActualSize(() -> during[0] = pane.getZoom());
		assertEquals(1.0, during[0], 0);
		assertEquals(2.0, pane.getZoom(), 0);
	}

	@Test
	public void shapeRepaintsGoToTheScaledArea() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final List<Object[]> dirty = new ArrayList<Object[]>();
		RepaintManager original = RepaintManager.currentManager(pane);
		JFrame frame = new JFrame();
		try {
			frame.add(new JScrollPane(pane));
			frame.setSize(400, 300);
			frame.setVisible(true);
			pane.setZoom(2.0);
			RepaintManager.setCurrentManager(new RepaintManager() {
				@Override
				public void addDirtyRegion(JComponent c, int x, int y, int w, int h) {
					dirty.add(new Object[] { c, new Rectangle(x, y, w, h) });
				}
			});
			UShape s = shape(node("Asia"));
			s.repaint();
			assertEquals(1, dirty.size());
			assertSame(pane, dirty.get(0)[0]);
			Rectangle area = (Rectangle) dirty.get(0)[1];
			Rectangle zoomed = CanvasZoom.toView(s.getBounds(), 2.0);
			assertTrue(area + " should cover " + zoomed, area.contains(zoomed));
		} finally {
			RepaintManager.setCurrentManager(original);
			frame.dispose();
		}
	}
}
