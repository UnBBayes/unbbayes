package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.draw.UShapeSizeBtn;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The handles of a node and the thickness of an arc in the new window of Core 5.0 (#2985). */
public class HandlesAndArcsTest {

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private String styleBefore;
	private LookAndFeel lookBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
	}

	@After
	public void tearDown() throws Throwable {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		close();
		EdtTestSupport.runOnEdt(() -> UIManager.setLookAndFeel(lookBefore));
	}

	private void close() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
	}

	private void open(String style, FlatLaf look) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			UIManager.setLookAndFeel(look);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow((ProbabilisticNetwork) new NetIO()
					.load(new File(getClass().getResource("/testCases/asia.net").toURI())));
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().setZoom(1));
	}

	private Node node(String name) {
		return window.getSingleEntityNetwork().getNode(name);
	}

	private UShape shape(String name) {
		return window.getGraphPane().getNodeUShape(node(name));
	}

	private UShapeLine arc(String from, String to) {
		for (Component each : window.getGraphPane().getComponents()) {
			if (each instanceof UShapeLine && ((UShapeLine) each).getSource() == shape(from) && ((UShapeLine) each).getTarget() == shape(to)) {
				return (UShapeLine) each;
			}
		}
		throw new AssertionError(from + "-" + to);
	}

	/** An event as Swing sends it: x and y are pixels of the screen from the corner of the component. */
	private void send(Component to, int id, int x, int y) {
		double zoom = window.getGraphPane().getZoom();
		Point at = new Point(x, y);
		if (zoom != 1) { // Swing doesn't know the zoom: the place on the canvas is scaled, that of the component isn't
			int left = 0;
			int top = 0;
			for (Component c = to; c != window.getGraphPane(); c = c.getParent()) {
				left += c.getX();
				top += c.getY();
			}
			at = new Point((int) Math.round((left + x) * zoom) - left, (int) Math.round((top + y) * zoom) - top);
		}
		boolean button = id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_DRAGGED;
		boolean named = id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_RELEASED;
		to.dispatchEvent(new MouseEvent(to, id, System.currentTimeMillis(), button ? InputEvent.BUTTON1_DOWN_MASK : 0, at.x, at.y,
				named ? 1 : 0, false, named ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON));
	}

	private void click(Component to, int x, int y) {
		send(to, MouseEvent.MOUSE_PRESSED, x, y);
		send(to, MouseEvent.MOUSE_RELEASED, x, y);
	}

	private void drag(Component to, int x, int y) {
		send(to, MouseEvent.MOUSE_PRESSED, 5, 5);
		send(to, MouseEvent.MOUSE_DRAGGED, 5 + x / 2, 5 + y / 2);
		send(to, MouseEvent.MOUSE_DRAGGED, x, y);
		send(to, MouseEvent.MOUSE_RELEASED, x, y);
	}

	private static List<UShapeSizeBtn> handles(UShape shape) {
		List<UShapeSizeBtn> ret = new ArrayList<UShapeSizeBtn>();
		for (Component each : shape.getComponents()) {
			if (each instanceof UShapeSizeBtn && each.isVisible()) {
				ret.add((UShapeSizeBtn) each);
			}
		}
		return ret;
	}

	private String network() {
		StringBuilder all = new StringBuilder();
		for (Node node : window.getSingleEntityNetwork().getNodes()) {
			all.append(node.getName() + " " + node.getPosition() + " " + node.getWidth() + "x" + node.getHeight() + " "
					+ node.getParents() + "\n");
		}
		return all.toString();
	}

	/** Why the new window can leave them out (Uber TL on #4334). */
	@Test
	public void draggingAHandleOfAnArcDoesNothingInTheClassicWindow() throws Throwable {
		open("classic", new FlatLightLaf());
		for (int which = 0; which < 2; which++) {
			int handle = which;
			String[] before = new String[2];
			EdtTestSupport.runOnEdt(() -> {
				UShapeLine arc = arc("L", "E");
				arc.setState(UShape.STATE_SELECTED, null);
				before[0] = network();
				before[1] = arc.getBounds() + " " + arc.getState() + " " + window.getGraphPane().getState();
				assertEquals(2, handles(arc).size());
				drag(handles(arc).get(handle), 60, 45);
			});
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				UShapeLine arc = arc("L", "E");
				assertEquals(before[0], network());
				assertEquals(before[1], arc.getBounds() + " " + arc.getState() + " " + window.getGraphPane().getState());
				assertFalse(window.getGraphPane().getUndoManager().canUndo());
				assertFalse(window.hasUnsavedChanges());
			});
		}
	}

	@Test
	public void theHandlesShowWhileTheMouseIsOverTheNode() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			for (double zoom : new double[] {1, 0.5, 2}) {
				window.getGraphPane().setZoom(zoom);
				window.getGraphPane().setShapeStateAll(UShape.STATE_NONE, null);
				UShape e = shape("E");
				int right = e.getWidth();
				int below = e.getHeight();
				window.getGraphPane().selectNode(node("E"));
				assertEquals("selected, and the mouse is elsewhere", 0, handles(e).size());
				send(e, MouseEvent.MOUSE_ENTERED, right / 2, below / 2);
				send(e, MouseEvent.MOUSE_MOVED, right / 2, below / 2);
				assertEquals(8, handles(e).size());

				UShapeSizeBtn corner = handles(e).get(0);
				send(e, MouseEvent.MOUSE_EXITED, 5, 5); // Swing says so when the mouse goes to a handle
				assertEquals("over a handle", 8, handles(e).size());
				send(corner, MouseEvent.MOUSE_ENTERED, 5, 5);
				assertEquals(8, handles(e).size());
				send(corner, MouseEvent.MOUSE_EXITED, -3, 5);
				assertEquals("away over a corner", 0, handles(e).size());

				send(e, MouseEvent.MOUSE_ENTERED, right / 2, below - 2);
				assertEquals("back", 8, handles(e).size());
				send(e, MouseEvent.MOUSE_EXITED, right / 2, below + 4);
				assertEquals(0, handles(e).size());
			}
		});
	}

	@Test
	public void aTapSelectsANodeAndShowsItsHandles() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			UShape e = shape("E");
			click(e, e.getWidth() / 2, e.getHeight() / 2);
			assertEquals(UShape.STATE_SELECTED, e.getState());
			assertEquals(8, handles(e).size());
			window.getGraphPane().update(); // new shapes for the same nodes
			window.getGraphPane().selectNode(node("E"));
			assertEquals("drawn again", 8, handles(shape("E")).size());
		});
	}

	@Test
	public void withSeveralNodesOnlyTheOneUnderTheMouseHasHandlesAndAllAreResized() throws Throwable {
		open("new", new FlatLightLaf());
		int[] before = new int[4];
		EdtTestSupport.runOnEdt(() -> {
			UShape e = shape("E");
			UShape x = shape("X");
			e.setState(UShape.STATE_SELECTED, null);
			x.setState(UShape.STATE_SELECTED, null);
			send(e, MouseEvent.MOUSE_ENTERED, 30, 30);
			assertEquals("8 0", handles(e).size() + " " + handles(x).size());
			send(e, MouseEvent.MOUSE_EXITED, -5, 30);
			send(x, MouseEvent.MOUSE_ENTERED, 30, 30);
			assertEquals("0 8", handles(e).size() + " " + handles(x).size());

			before[0] = e.getWidth();
			before[1] = e.getHeight();
			before[2] = x.getWidth();
			before[3] = x.getHeight();
			UShapeSizeBtn corner = handles(x).get(0);
			for (UShapeSizeBtn each : handles(x)) {
				corner = each.getX() + each.getY() > corner.getX() + corner.getY() ? each : corner;
			}
			send(x, MouseEvent.MOUSE_EXITED, corner.getX() + 5, corner.getY() + 5);
			send(corner, MouseEvent.MOUSE_ENTERED, 5, 5);
			send(corner, MouseEvent.MOUSE_PRESSED, 5, 5);
			send(corner, MouseEvent.MOUSE_DRAGGED, 25, 15);
			send(corner, MouseEvent.MOUSE_EXITED, 25, 15);
			send(corner, MouseEvent.MOUSE_DRAGGED, 40, 20);
			assertEquals("while it is dragged", 8, handles(x).size());
			send(corner, MouseEvent.MOUSE_RELEASED, 40, 20);
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals((before[0] + 40) + "x" + (before[1] + 20), node("E").getWidth() + "x" + node("E").getHeight());
			assertEquals((before[2] + 40) + "x" + (before[3] + 20), node("X").getWidth() + "x" + node("X").getHeight());
			assertEquals("the mouse is still there", 8, handles(shape("X")).size());
			window.getGraphPane().dispatchEvent(new MouseEvent(window.getGraphPane(), MouseEvent.MOUSE_MOVED, 0, 0, 1, 1, 0, false));
			assertEquals("over the empty canvas", 0, handles(shape("X")).size());
		});
	}

	/** No event comes after the release then (review of #4365). */
	@Test
	public void theHandlesGoWhenADragEndsBeyondTheEdgeOfTheCanvas() throws Throwable {
		open("new", new FlatLightLaf());
		for (double zoom : new double[] {1, 0.5, 2}) {
			EdtTestSupport.runOnEdt(() -> {
				window.getGraphPane().setZoom(zoom);
				window.getGraphPane().selectNode(node("E"));
				UShape e = shape("E");
				send(e, MouseEvent.MOUSE_ENTERED, e.getWidth() / 2, e.getHeight() / 2);
				UShapeSizeBtn corner = handles(e).get(0);
				send(corner, MouseEvent.MOUSE_PRESSED, 5, 5);
				send(corner, MouseEvent.MOUSE_DRAGGED, -5000, 5);
				assertEquals("while it is dragged", 8, handles(e).size());
				send(corner, MouseEvent.MOUSE_RELEASED, -5000, 5);
				assertEquals("at zoom " + zoom, 0, handles(shape("E")).size());
				window.getGraphPane().getUndoManager().undo();
			});
			EdtTestSupport.settle();
		}
	}

	@Test
	public void theHandlesOfTheClassicWindowDoNotChange() throws Throwable {
		open("classic", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().selectNode(node("E"));
			assertEquals(8, handles(shape("E")).size());
			send(shape("E"), MouseEvent.MOUSE_EXITED, -5, 30);
			assertEquals(8, handles(shape("E")).size());
		});
	}

	/** Across the arc L-E in its middle: how many pixels of the screen it covers, and its colour. */
	private String across(double zoom) {
		window.getGraphPane().setZoom(zoom);
		UShapeLine arc = arc("L", "E");
		BufferedImage image = new BufferedImage((int) (1200 * zoom) + 10, (int) (1200 * zoom) + 10, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setClip(0, 0, image.getWidth(), image.getHeight());
		window.getGraphPane().paint(g);
		g.dispose();
		double fromX = arc.getSource().getCenterX(), fromY = arc.getSource().getCenterY();
		double toX = arc.getTarget().getCenterX(), toY = arc.getTarget().getCenterY();
		double length = Math.hypot(toX - fromX, toY - fromY);
		double middleX = arc.getBounds().getCenterX() * zoom, middleY = arc.getBounds().getCenterY() * zoom;
		Color canvas = CanvasPalette.current().canvas();
		Color blue = CanvasPalette.current().accent();
		Color own = CanvasPalette.current().arc();
		// how far each step across is from the canvas's colour adds up to the width, however the line is smoothed;
		// the mean of many places along the arc, because one alone depends on where the pixels lie
		Color darkest = canvas;
		List<Color> steps = new ArrayList<Color>();
		int places = 41;
		for (int place = 0; place < places; place++) {
			double along = (place - places / 2) * 0.25;
			for (double t = -6; t <= 6; t += 0.1) {
				Color c = new Color(image.getRGB((int) Math.floor(middleX + (toX - fromX) / length * along - (toY - fromY) / length * t),
						(int) Math.floor(middleY + (toY - fromY) / length * along + (toX - fromX) / length * t)));
				steps.add(c);
				darkest = distance(c, canvas) > distance(darkest, canvas) ? c : darkest;
			}
		}
		boolean isBlue = alike(darkest, blue, canvas) > alike(darkest, own, canvas);
		double covered = 0;
		for (Color c : steps) {
			covered += 0.1 / places * distance(c, canvas) / distance(isBlue ? blue : own, canvas);
		}
		return (isBlue ? "blue " : "own ") + covered;
	}

	/** How alike two colours are as seen from the canvas's: a line thinner than a pixel is a paler mix of both. 1 is the same. */
	private static double alike(Color a, Color b, Color canvas) {
		float[] from = canvas.getRGBColorComponents(null);
		float[] one = a.getRGBColorComponents(null);
		float[] other = b.getRGBColorComponents(null);
		double both = 0, first = 0, second = 0;
		for (int i = 0; i < 3; i++) {
			both += (one[i] - from[i]) * (other[i] - from[i]);
			first += (one[i] - from[i]) * (one[i] - from[i]);
			second += (other[i] - from[i]) * (other[i] - from[i]);
		}
		return both / Math.sqrt(first * second);
	}

	private static double distance(Color a, Color b) {
		return Math.abs(a.getRed() - b.getRed()) + Math.abs(a.getGreen() - b.getGreen()) + Math.abs(a.getBlue() - b.getBlue());
	}

	private static void assertThicker(String what, String plain, String now, String colour, double pixels) {
		assertEquals(what, colour, now.split(" ")[0]);
		assertEquals(what, pixels, Double.parseDouble(now.split(" ")[1]) - Double.parseDouble(plain.split(" ")[1]), 0.25);
	}

	@Test
	public void theMouseAndASelectionMakeAnArcThickerByPixelsOfTheScreen() throws Throwable {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", look);
			EdtTestSupport.runOnEdt(() -> {
				window.getGraphPane().setGridSuppressed(false);
				window.getGraphPane().setShowGrid(false);
				for (double zoom : new double[] {0.4, 1, 2}) {
					String at = "at " + zoom + ", dark " + look.isDark();
					UShapeLine arc = arc("L", "E");
					window.getGraphPane().setShapeStateAll(UShape.STATE_NONE, null);
					String plain = across(zoom);
					assertTrue(at, plain.startsWith("own"));
					Point middle = new Point(arc.getWidth() / 2, arc.getHeight() / 2);
					send(arc, MouseEvent.MOUSE_MOVED, middle.x, middle.y);
					assertThicker(at + " under the mouse", plain, across(zoom), "own", 1);
					window.getGraphPane().selectNode(node("E"));
					assertThicker(at + " of the selected node, under the mouse", plain, across(zoom), "blue", 1);
					send(arc, MouseEvent.MOUSE_EXITED, -5, -5);
					assertThicker(at + " of the selected node", plain, across(zoom), "blue", 0);
					click(arc, middle.x, middle.y);
					assertThicker(at + " selected", plain, across(zoom), "blue", 2);
					assertEquals("no handles", 0, handles(arc).size());
				}
			});
			close();
		}
	}

	/** A picture that is saved, or a page that is printed, has no mouse and no selection. */
	@Test
	public void aSavedPictureHasNoThickerArc() throws Throwable {
		open("new", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			GraphPane canvas = window.getGraphPane();
			canvas.setGridSuppressed(true);
			String plain = across(1);
			UShapeLine arc = arc("L", "E");
			send(arc, MouseEvent.MOUSE_MOVED, arc.getWidth() / 2, arc.getHeight() / 2);
			assertEquals(plain, across(1));
			click(arc, arc.getWidth() / 2, arc.getHeight() / 2);
			assertEquals(plain, across(1));
			canvas.setGridSuppressed(false);
		});
	}

	@Test
	public void theArcsOfTheClassicWindowDoNotChange() throws Throwable {
		open("classic", new FlatLightLaf());
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().setShowGrid(false);
			UShapeLine arc = arc("L", "E");
			String plain = across(1);
			send(arc, MouseEvent.MOUSE_MOVED, arc.getWidth() / 2, arc.getHeight() / 2);
			assertThicker("under the mouse", plain, across(1), "blue", 0);
			send(arc, MouseEvent.MOUSE_EXITED, -5, -5);
			click(arc, arc.getWidth() / 2, arc.getHeight() / 2);
			assertThicker("selected", plain, across(1), "own", 0);
			assertEquals(2, handles(arc).size());
		});
	}

	/** Not a check: pictures for the pull request. */
	@Test
	public void pictures() throws Throwable {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			open("new", look);
			EdtTestSupport.runOnEdt(() -> {
				String end = (look.isDark() ? "-dark-" : "-light-") + Locale.getDefault().getLanguage();
				window.getGraphPane().selectNode(node("E"));
				picture("node-selected" + end);
				send(shape("E"), MouseEvent.MOUSE_ENTERED, 30, 30);
				picture("node-under-mouse" + end);
				send(shape("E"), MouseEvent.MOUSE_EXITED, -5, 30);
				window.getGraphPane().setShapeStateAll(UShape.STATE_NONE, null);
				UShapeLine arc = arc("L", "E");
				send(arc, MouseEvent.MOUSE_MOVED, arc.getWidth() / 2, arc.getHeight() / 2);
				picture("arc-under-mouse" + end);
				send(arc, MouseEvent.MOUSE_EXITED, -5, -5);
				click(arc, arc.getWidth() / 2, arc.getHeight() / 2);
				picture("arc-selected" + end);
			});
			close();
		}
	}

	private void picture(String name) throws Exception {
		java.awt.Rectangle network = window.getGraphPane().getContentBounds();
		int width = network.x + network.width + 10;
		int height = network.y + network.height + 10;
		BufferedImage image = new BufferedImage(width * 2, height * 2, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		g.setClip(0, 0, width, height);
		window.getGraphPane().paint(g);
		g.dispose();
		File pictures = new File("target/screenshots");
		pictures.mkdirs();
		ImageIO.write(image, "png", new File(pictures, name + ".png"));
	}
}
