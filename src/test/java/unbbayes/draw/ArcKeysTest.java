package unbbayes.draw;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.KeyStroke;
import javax.swing.LayoutFocusTraversalPolicy;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNode;

/** Dashed arcs, and arcs that the keyboard and a screen reader reach (#3133). */
public class ArcKeysTest {

	private UCanvas canvas;
	private UShapeLine across;
	private JFrame frame;
	private final List<String> heard = new ArrayList<String>();

	private final ArcKeys keys = new ArcKeys() {
		public String describe(Edge arc) {
			return "From " + arc.getOriginNode().getName() + " to " + arc.getDestinationNode().getName();
		}

		public void selected(Edge arc) {
			heard.add("selected " + (arc == null ? null : describe(arc)));
		}

		public void open(Edge arc) {
			heard.add("open " + describe(arc));
		}

		public void remove(Edge arc) {
			heard.add("remove " + describe(arc));
		}
	};

	@Before
	public void network() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			canvas = new UCanvas();
			canvas.setSize(600, 400);
			across = arc(node("A", 20, 180), node("B", 500, 180));
		});
	}

	@Test
	public void arcsTakeNoFocusUnlessACallerAsks() throws Exception {
		assumeFalse("Tab walks only a window that shows", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> assertFalse(reachedByTab(across)));
		SwingUtilities.invokeAndWait(() -> {
			canvas.setArcKeys(keys);
			assertTrue(reachedByTab(across));
			UShapeLine later = arc(node("C", 20, 20), node("D", 500, 20));
			assertTrue("an arc added afterwards too", reachedByTab(later));
			canvas.setArcKeys(null);
			assertFalse(reachedByTab(across));
		});
	}

	@Test
	public void anArcWithTheFocusIsSelectedReadAndUsed() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			canvas.setArcKeys(keys);
			assertEquals("From A to B", across.getAccessibleContext().getAccessibleName());
			focus(across);
			assertTrue(across.isSelectedState());
		});
		SwingUtilities.invokeAndWait(() -> {
			press(across, KeyEvent.VK_ENTER);
			press(across, KeyEvent.VK_DELETE);
			canvas.setShapeStateAll(UShape.STATE_NONE, null);
		});
		SwingUtilities.invokeAndWait(() -> assertEquals(
				"[selected From A to B, open From A to B, remove From A to B, selected null]", heard.toString()));
	}

	@Test
	public void aSelectedArcHasNoHandles() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			across.setState(UShape.STATE_SELECTED, null);
			assertTrue("handles without arc keys", handles() > 0);
			canvas.setArcKeys(keys);
			assertEquals("gone when the keys come", 0, handles());
			canvas.setShapeStateAll(UShape.STATE_NONE, null);
			across.setState(UShape.STATE_SELECTED, null);
			assertEquals(0, handles());
		});
	}

	private int handles() {
		int count = 0;
		for (Component each : across.getComponents()) {
			if (each instanceof UShapeSizeBtn && each.isVisible()) {
				count++;
			}
		}
		return count;
	}

	@Test
	public void deleteOnTheCanvasLeavesTheCallersArcThere() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			canvas.setArcKeys(keys);
			across.setState(UShape.STATE_SELECTED, null);
			canvas.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_DELETE, KeyEvent.CHAR_UNDEFINED));
			assertEquals(canvas, across.getParent());
			assertTrue(heard.toString(), heard.contains("remove From A to B"));
		});
	}

	@Test
	public void aDeselectedArcThatKeepsTheFocusIsLeftAlone() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			canvas.setArcKeys(keys);
			focus(across);
			canvas.setShapeStateAll(UShape.STATE_NONE, null);
			press(across, KeyEvent.VK_DELETE);
			press(across, KeyEvent.VK_ENTER);
			assertFalse(heard.toString(), heard.toString().contains("remove") || heard.toString().contains("open"));
		});
	}

	@Test
	public void deleteAsksForEverySelectedArcAlsoWithANodeSelected() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			canvas.setArcKeys(keys);
			UShape c = node("C", 20, 20);
			UShapeLine other = arc(c, node("D", 500, 20));
			UShape lone = node("E", 260, 300);
			across.setState(UShape.STATE_SELECTED, null);
			other.setState(UShape.STATE_SELECTED, null);
			press(across, KeyEvent.VK_DELETE);
			assertTrue(heard.toString(), heard.contains("remove From A to B") && heard.contains("remove From C to D"));
			heard.clear();
			lone.setState(UShape.STATE_SELECTED, null);
			press(across, KeyEvent.VK_DELETE);
			assertTrue(heard.toString(), heard.contains("remove From A to B") && heard.contains("remove From C to D"));
			assertEquals("the node is the canvas's", null, lone.getParent());
			assertEquals("an arc that the caller kept stays", canvas, across.getParent());
		});
	}

	@Test
	public void removingTheSelectedArcTellsTheCaller() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			canvas.setArcKeys(keys);
			focus(across);
		});
		SwingUtilities.invokeAndWait(() -> canvas.remove(across));
		SwingUtilities.invokeAndWait(() -> {
			assertEquals("[selected From A to B, selected null]", heard.toString());
			canvas.addShape(across);
			across.setState(UShape.STATE_NONE, null);
			across.setState(UShape.STATE_SELECTED, null);
		});
		SwingUtilities.invokeAndWait(() -> assertEquals("told again after an undo", "selected From A to B",
				heard.get(heard.size() - 1)));
	}

	@Test
	public void theCanvasKeysWorkWhileAnArcHasTheFocus() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			List<Integer> typed = new ArrayList<Integer>();
			canvas.addKeyListener(new KeyAdapter() {
				@Override
				public void keyPressed(KeyEvent e) {
					typed.add(e.getKeyCode());
				}
			});
			assertEquals("no name without arc keys", null, across.getAccessibleContext());
			canvas.setArcKeys(keys);
			press(across, KeyEvent.VK_F);
			assertEquals("[" + KeyEvent.VK_F + "]", typed.toString());
		});
	}

	@Test
	public void aDashedArcHasGapsAndIsStillClicked() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			int solid = coloured();
			canvas.setDashedArcs(edge -> true);
			assertTrue("gaps", coloured() < solid * 3 / 4);
			int y = (int) across.pointAt(0.5).getY() - across.getY();
			for (int x = 200; x < 220; x++) { // more than a dash and a gap
				assertTrue("at " + x, across.contains(x - across.getX(), y));
			}
		});
	}

	@Test
	public void theBoxOfASelectedArcHasNoAccentInAPicture() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			canvas.setArcLabels(edge -> "73%");
			BufferedImage plain = picture();
			across.setState(UShape.STATE_SELECTED, null);
			BufferedImage selected = picture();
			int x = (int) across.labelBox.getCenterX(), y = (int) across.labelBox.getMinY();
			assertEquals(plain.getRGB(x, y), selected.getRGB(x, y));
		});
	}

	/** @return the canvas as it is printed or saved */
	private BufferedImage picture() {
		BufferedImage image = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.setClip(0, 0, 600, 400);
		canvas.paintAtActualSize(g);
		g.dispose();
		return image;
	}

	@Test
	public void theContentIncludesABoxThatReachesBeyondTheNodes() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			int width = canvas.getContentBounds().width;
			canvas.setArcLabels(edge -> new String(new char[200]).replace('\0', 'w'));
			assertNotEquals("before anything is painted", width, canvas.getContentBounds().width);
			assertTrue(canvas.getContentBounds().contains(across.labelBox.getBounds()));
		});
	}

	@After
	public void close() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
	}

	private int coloured() {
		BufferedImage image = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		canvas.setShowGrid(false);
		canvas.paint(g);
		g.dispose();
		int background = image.getRGB(5, 5), count = 0;
		for (int x = 200; x < 400; x++) {
			for (int y = 190; y < 220; y++) {
				if (image.getRGB(x, y) != background) {
					count++;
				}
			}
		}
		return count;
	}

	private boolean reachedByTab(Component arc) {
		if (frame == null) {
			frame = new JFrame();
			frame.setFocusableWindowState(false); // it only has to be shown, for Tab to walk it
			frame.add(canvas);
			frame.pack();
			frame.setVisible(true);
		}
		LayoutFocusTraversalPolicy tab = new LayoutFocusTraversalPolicy();
		Component at = tab.getFirstComponent(frame);
		for (int i = 0; at != null && i < 20; i++, at = tab.getComponentAfter(frame, at)) {
			if (at == arc) {
				return true;
			}
		}
		return false;
	}

	private static void focus(UShapeLine arc) {
		for (java.awt.event.FocusListener each : arc.getFocusListeners()) {
			each.focusGained(new FocusEvent(arc, FocusEvent.FOCUS_GAINED));
		}
	}

	/** Delete goes to the arc's key listeners, Enter to its binding, as Swing sends them. */
	private static void press(UShapeLine arc, int key) {
		KeyEvent event = new KeyEvent(arc, KeyEvent.KEY_PRESSED, 0, 0, key, KeyEvent.CHAR_UNDEFINED);
		for (java.awt.event.KeyListener each : arc.getKeyListeners()) {
			each.keyPressed(event);
		}
		Object action = arc.getInputMap().get(KeyStroke.getKeyStroke(key, 0));
		if (action != null) {
			arc.getActionMap().get(action).actionPerformed(new ActionEvent(arc, ActionEvent.ACTION_PERFORMED, ""));
		}
	}

	private UShape node(String name, int x, int y) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		UShape shape = new UShapeProbabilisticNode(canvas, node, x, y, 80, 40);
		canvas.addShape(shape);
		return shape;
	}

	private UShapeLine arc(UShape from, UShape to) {
		UShapeLine line = new UShapeLine(canvas, from, to);
		line.setEdge(new Edge(from.getNode(), to.getNode()));
		canvas.addShape(line);
		line.update();
		return line;
	}
}
