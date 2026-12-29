package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFrame;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.MainController;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Which arc gets the mouse where the rectangles of several arcs lie over each other: the one whose line is there (issue #4369).
 * Alarm has 46 arcs, and 15 of them couldn't be selected with a click in their middle.
 */
public class ArcUnderMouseTest {

	private static final double[] ZOOMS = {1, 0.5, 2};

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private GraphPane canvas;

	@Before
	public void openAlarm() throws Throwable {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		EdtTestSupport.runOnEdt(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/alarm.net")));
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
			canvas = window.getGraphPane();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
	}

	private List<UShapeLine> arcs() {
		List<UShapeLine> ret = new ArrayList<UShapeLine>();
		for (Component each : canvas.getComponents()) {
			if (each instanceof UShapeLine) {
				ret.add((UShapeLine) each);
			}
		}
		assertEquals(46, ret.size());
		return ret;
	}

	/** The line of an arc on the canvas. Its rectangle has a margin around the two ends. */
	private static Line2D line(UShapeLine arc) {
		Rectangle all = arc.getBounds();
		all.grow(-UShape.GAP, -UShape.GAP);
		boolean toTheRight = arc.getSource().getCenterX() <= arc.getTarget().getCenterX();
		boolean down = arc.getSource().getCenterY() <= arc.getTarget().getCenterY();
		return new Line2D.Double(toTheRight ? all.x : all.getMaxX(), down ? all.y : all.getMaxY(),
				toTheRight ? all.getMaxX() : all.x, down ? all.getMaxY() : all.y);
	}

	private static Point2D middle(UShapeLine arc) {
		Line2D line = line(arc);
		return new Point2D.Double((line.getX1() + line.getX2()) / 2, (line.getY1() + line.getY2()) / 2);
	}

	/** Beside the middle of the arc, so many pixels of the screen away from its line. */
	private Point2D beside(UShapeLine arc, double pixels) {
		Line2D line = line(arc);
		double length = line.getP1().distance(line.getP2());
		double away = pixels / canvas.getZoom() / length;
		return new Point2D.Double(middle(arc).getX() - (line.getY2() - line.getY1()) * away,
				middle(arc).getY() + (line.getX2() - line.getX1()) * away);
	}

	private boolean isOnNode(Point2D place, int margin) {
		for (Component each : canvas.getComponents()) {
			Rectangle all = each.getBounds();
			all.grow(margin, margin);
			if (!(each instanceof UShapeLine) && all.contains(place)) {
				return true;
			}
		}
		return false;
	}

	private double nearestOther(UShapeLine arc, Point2D place) {
		double ret = Double.MAX_VALUE;
		for (UShapeLine other : arcs()) {
			ret = other == arc ? ret : Math.min(ret, line(other).ptSegDist(place));
		}
		return ret;
	}

	/** @return what gets the mouse there, found as Swing finds it */
	private Component at(Point2D place) {
		Point2D seen = canvas.toView(place);
		return canvas.findComponentAt((int) Math.round(seen.getX()), (int) Math.round(seen.getY()));
	}

	/** An event as Swing sends it to a part of the canvas: Swing doesn't know the zoom. */
	private void send(Component to, int id, Point2D place, int button) {
		Point2D seen = canvas.toView(place);
		Point corner = to == canvas ? new Point() : to.getLocation();
		int down = button == MouseEvent.BUTTON1 ? InputEvent.BUTTON1_DOWN_MASK : InputEvent.BUTTON3_DOWN_MASK;
		boolean held = id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_DRAGGED;
		to.dispatchEvent(new MouseEvent(to, id, System.currentTimeMillis(), held ? down : 0,
				(int) Math.round(seen.getX()) - corner.x, (int) Math.round(seen.getY()) - corner.y, 1, false,
				id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : button));
	}

	private void click(Point2D place, int button) {
		Component to = at(place);
		send(to, MouseEvent.MOUSE_PRESSED, place, button);
		send(to, MouseEvent.MOUSE_RELEASED, place, button);
		send(to, MouseEvent.MOUSE_CLICKED, place, button);
	}

	private List<UShapeLine> selectedArcs() {
		List<UShapeLine> ret = new ArrayList<UShapeLine>();
		for (UShapeLine arc : arcs()) {
			if (UShape.STATE_SELECTED.equals(arc.getState())) {
				ret.add(arc);
			}
		}
		return ret;
	}

	/** Places on empty canvas that are in the rectangles of at least two arcs. */
	private List<Point2D> emptyPlacesInRectangles() {
		List<Point2D> ret = new ArrayList<Point2D>();
		for (UShapeLine arc : arcs()) {
			Rectangle all = arc.getBounds();
			for (int x = all.x + 3; x < all.getMaxX(); x += 15) {
				for (int y = all.y + 3; y < all.getMaxY(); y += 15) {
					Point2D place = new Point2D.Double(x, y);
					int rectangles = 0;
					double nearest = Double.MAX_VALUE;
					for (UShapeLine each : arcs()) {
						rectangles += each.getBounds().contains(place) ? 1 : 0;
						nearest = Math.min(nearest, line(each).ptSegDist(place));
					}
					// 16 on the canvas are 8 pixels of the screen at 50 %
					if (rectangles >= 2 && nearest > 16 && !isOnNode(place, 3)) {
						ret.add(place);
					}
				}
			}
		}
		assertTrue("there are such places: " + ret.size(), ret.size() > 5);
		return ret;
	}

	@Test
	public void aClickInTheMiddleOfAnArcSelectsThatArc() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (double zoom : ZOOMS) {
				canvas.setZoom(zoom);
				int tried = 0;
				for (UShapeLine arc : arcs()) {
					Point2D middle = middle(arc);
					if (isOnNode(middle, 0) || nearestOther(arc, middle) < 1.5) {
						continue; // something else is really there
					}
					tried++;
					click(middle, MouseEvent.BUTTON1);
					assertEquals(arc.getSource().getName() + "-" + arc.getTarget().getName() + " at " + zoom,
							java.util.Collections.singletonList(arc), selectedArcs());
				}
				assertTrue("nearly all of the 46: " + tried, tried >= 40);
			}
		});
	}

	@Test
	public void theReachIsTheSameOnTheScreenAtEveryZoom() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (double zoom : ZOOMS) {
				canvas.setZoom(zoom);
				int tried = 0;
				for (UShapeLine arc : arcs()) {
					for (int side : new int[] {-1, 1}) {
						Point2D near = beside(arc, 4.5 * side);
						Point2D far = beside(arc, 7.5 * side);
						if (isOnNode(near, 0) || isOnNode(far, 0) || nearestOther(arc, near) < 30 || nearestOther(arc, far) < 30) {
							continue;
						}
						tried++;
						assertSame("near, at " + zoom, arc, at(near));
						assertSame("far, at " + zoom, canvas, at(far));
					}
				}
				assertTrue("arcs that are alone there: " + tried, tried >= 10);
			}
		});
	}

	@Test
	public void emptyCanvasInTheRectanglesOfArcsIsEmptyCanvas() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (double zoom : ZOOMS) {
				canvas.setZoom(zoom);
				int drags = 0;
				for (Point2D place : emptyPlacesInRectangles()) {
					arcs().get(0).setState(UShape.STATE_SELECTED, null);
					click(place, MouseEvent.BUTTON1);
					assertEquals("a click clears the selection at " + zoom, 0, selectedArcs().size() + canvas.getSelectedGroup().size());
				}
				for (Point2D place : emptyPlacesInRectangles().subList(0, 5)) {
					Rectangle toTheEnd = new Rectangle((int) place.getX(), (int) place.getY(), 3000, 3000);
					Component to = at(place);
					send(to, MouseEvent.MOUSE_PRESSED, place, MouseEvent.BUTTON1);
					Point2D end = new Point2D.Double(toTheEnd.getMaxX(), toTheEnd.getMaxY());
					send(to, MouseEvent.MOUSE_DRAGGED, end, MouseEvent.BUTTON1);
					canvas.paint(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()); // painting measures the rectangle
					send(to, MouseEvent.MOUSE_RELEASED, end, MouseEvent.BUTTON1);
					drags += canvas.getSelectedGroup().size() > 0 ? 1 : 0;
				}
				assertEquals("a drag selects the nodes in its rectangle at " + zoom, 5, drags);
			}
		});
	}

	@Test
	public void theMenuIsThatOfTheSameArc() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (double zoom : ZOOMS) {
				canvas.setZoom(zoom);
				int tried = 0;
				for (UShapeLine arc : arcs()) {
					Point2D middle = middle(arc);
					if (isOnNode(middle, 0) || nearestOther(arc, middle) < 1.5) {
						continue;
					}
					tried++;
					click(middle, MouseEvent.BUTTON3);
					javax.swing.MenuElement[] open = javax.swing.MenuSelectionManager.defaultManager().getSelectedPath();
					assertTrue("a menu is open at " + zoom, open.length > 0);
					assertSame("an arc's menu belongs to the canvas", canvas, ((javax.swing.JPopupMenu) open[0]).getInvoker());
					assertEquals(java.util.Collections.singletonList(arc), selectedArcs());
					javax.swing.MenuSelectionManager.defaultManager().clearSelectedPath();
				}
				assertTrue("nearly all of the 46: " + tried, tried >= 40);
			}
		});
	}
}
