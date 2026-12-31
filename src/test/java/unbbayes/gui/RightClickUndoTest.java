package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.draw.UShapeProbabilisticNode;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Goes through every entry of the right-click menu of a node and of an arc, in both windows (#4973): an entry that changes the network
 * is one step, which Undo takes back and Redo does again. A new entry has to pass this, or be named in one of the lists below.
 */
public class RightClickUndoTest {

	private static final ResourceBundle WORDS = UShape.resource;

	/** Entries that change what is shown and not the network. */
	private static final List<String> VIEW_ONLY = words("popupBeliefBar", "popupDefaultShape", "popupLineSize1", "popupLineSize2", "popupLineSize3",
			"popupLineShapeDash", "popupLineShapeDash2");

	/** Entries that open a window, so that a click here would wait for a person: their step is tested apart. */
	private static final List<String> OPENS_A_WINDOW_WITH_A_STEP = words("popupColour", "popupColorChange", "properties",
			"explanationPhrases");

	private String style;

	private static List<String> words(String... keys) {
		List<String> words = new ArrayList<String>();
		for (String key : keys) {
			words.add(WORDS.getString(key));
		}
		return words;
	}

	@Before
	public void keepTheStyle() {
		Assume.assumeFalse("needs a display", java.awt.GraphicsEnvironment.isHeadless());
		style = System.getProperty(WindowStyle.PROPERTY);
	}

	@After
	public void restore() {
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	@Test
	public void everyEntryIsOneStepInTheNewWindow() throws Throwable {
		goThroughTheMenus("new");
	}

	@Test
	public void everyEntryIsOneStepInTheClassicWindow() throws Throwable {
		goThroughTheMenus("classic");
	}

	/** What <i>Color Change</i> does when its window is closed with <i>OK</i>: one step for all the chosen nodes. */
	@Test
	public void aNewColourIsOneStepInTheClassicWindow() throws Throwable {
		inAsia("classic", (window, shapes) -> {
			GraphPane pane = window.getGraphPane();
			List<Node> nodes = nodesOf(shapes.subList(0, 2));
			java.awt.Color before = nodes.get(0).getColor();
			choose(pane, nodes);
			pane.onShapeColorChanged(java.awt.Color.ORANGE);
			assertEquals(java.awt.Color.ORANGE, nodes.get(1).getColor());
			pane.undo();
			assertEquals(before, nodes.get(0).getColor());
			assertFalse("one step", pane.canUndo());
			pane.redo();
			assertEquals(java.awt.Color.ORANGE, nodes.get(0).getColor());
		});
	}

	/** Gaps need something between the first and the last: with one node chosen this divided by zero. */
	@Test
	public void equalGapsForOneNodeDoNothing() throws Throwable {
		inAsia("classic", (window, nodes) -> {
			GraphPane pane = window.getGraphPane();
			choose(pane, nodesOf(nodes.subList(0, 1)));
			String before = picture(pane);
			pane.onAlignNodes(unbbayes.draw.UCanvas.NODE_ALIGN_HORIZONTAL);
			pane.onAlignNodes(unbbayes.draw.UCanvas.NODE_ALIGN_VERTICAL);
			assertEquals(before, picture(pane));
			assertFalse(pane.canUndo());
		});
	}

	/** An entry that moves nothing adds no step. */
	@Test
	public void alignedNodesAlignedAgainAddNoStep() throws Throwable {
		inAsia("classic", (window, nodes) -> {
			GraphPane pane = window.getGraphPane();
			choose(pane, nodesOf(nodes.subList(0, 3)));
			pane.onAlignNodes(unbbayes.draw.UCanvas.NODE_ALIGN_LEFT);
			pane.onAlignNodes(unbbayes.draw.UCanvas.NODE_ALIGN_LEFT);
			pane.undo();
			assertFalse("only the first one is a step", pane.canUndo());
		});
	}

	private void goThroughTheMenus(String windowStyle) throws Throwable {
		inAsia(windowStyle, (window, shapes) -> {
			GraphPane pane = window.getGraphPane();
			List<Node> nodes = nodesOf(shapes);
			// one of them explains, so that its own entries are met too
			((unbbayes.prs.bn.ProbabilisticNode) nodes.get(1)).setInformationType(Node.EXPLANATION_TYPE);
			if ("new".equals(windowStyle)) { // only an explanation node has something that Notes doesn't
				String phrases = WORDS.getString("explanationPhrases");
				assertFalse(entries(rightClick(pane, nodes, nodes.get(0))).containsKey(phrases));
				assertTrue(entries(rightClick(pane, nodes, nodes.get(1))).containsKey(phrases));
				assertFalse(entries(rightClick(pane, nodes, nodes.get(1))).containsKey(WORDS.getString("properties")));
			}
			List<String> changed = new ArrayList<String>();
			for (int n = 0; n < 2; n++) {
				Node node = nodes.get(n);
				for (String path : entries(rightClick(pane, nodes, node)).keySet()) {
					tryEntry(pane, path, entries(rightClick(pane, nodes, node)).get(path), windowStyle, changed);
				}
			}
			Edge arc = ((ProbabilisticNetwork) pane.getController().getGraph()).getEdges().get(0);
			for (String path : entries(rightClick(pane, nodes, arc)).keySet()) {
				tryEntry(pane, path, entries(rightClick(pane, nodes, arc)).get(path), windowStyle, changed);
			}
			// resize, four sides, two equal gaps and two spreads, on each of two nodes, and turning the arc
			assertEquals(changed.toString(), 2 * 9 + 1, changed.size());
		});
	}

	private static List<Node> nodesOf(List<UShapeProbabilisticNode> shapes) {
		List<Node> nodes = new ArrayList<Node>();
		for (UShapeProbabilisticNode shape : shapes) {
			nodes.add(shape.getNode());
		}
		return nodes;
	}

	private static void tryEntry(GraphPane pane, String path, JMenuItem item, String windowStyle, List<String> changed) {
		String label = item.getText();
		if (VIEW_ONLY.contains(label) || OPENS_A_WINDOW_WITH_A_STEP.contains(label)) {
			return;
		}
		assertTrue(path + " can be chosen", item.isEnabled());
		String before = picture(pane);
		item.doClick(0);
		String after = picture(pane);
		assertNotEquals(path + " changes nothing here: say how it is tested", before, after);
		assertTrue(path + " is a step", pane.canUndo());
		pane.undo();
		assertEquals(path + ", undone", before, picture(pane));
		assertFalse(path + " is one step", pane.canUndo());
		pane.redo();
		assertEquals(path + ", done again", after, picture(pane));
		pane.undo();
		changed.add(path);
	}

	/**
	 * Puts three nodes where every entry has something to do, chooses them and right-clicks {@code on}: a node or an arc. The canvas is
	 * drawn again first, as after Undo, so the shapes are looked up each time.
	 */
	private static JPopupMenu rightClick(GraphPane pane, List<Node> nodes, Object on) {
		MenuSelectionManager.defaultManager().clearSelectedPath();
		int[][] places = { { 150, 150 }, { 180, 162 }, { 470, 380 } };
		for (int i = 0; i < places.length; i++) {
			nodes.get(i).setPosition(places[i][0], places[i][1]);
			// narrower than its name, so that "Resize to fit text" has something to do
			nodes.get(i).setSize(60, 40);
			nodes.get(i).setName("A node with quite a long name " + i);
		}
		pane.update();
		choose(pane, nodes.subList(0, 3));
		UShape shape = null;
		for (Component each : pane.getComponents()) {
			if (each instanceof UShapeLine && on == ((UShapeLine) each).getEdge()
					|| each instanceof UShapeProbabilisticNode && on == ((UShapeProbabilisticNode) each).getNode()) {
				shape = (UShape) each;
			}
		}
		shape.mouseClicked(new MouseEvent(shape, MouseEvent.MOUSE_CLICKED, 0L, 0, 1, 1, 1, false, MouseEvent.BUTTON3));
		for (MenuElement open : MenuSelectionManager.defaultManager().getSelectedPath()) {
			if (open instanceof JPopupMenu) {
				return (JPopupMenu) open;
			}
		}
		throw new AssertionError("no menu came up");
	}

	private static void choose(GraphPane pane, List<Node> nodes) {
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		for (Node node : nodes) {
			pane.getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
		}
	}

	private static Map<String, JMenuItem> entries(JPopupMenu popup) {
		Map<String, JMenuItem> entries = new LinkedHashMap<String, JMenuItem>();
		add(entries, "", popup.getComponents());
		return entries;
	}

	private static void add(Map<String, JMenuItem> entries, String under, Component[] items) {
		for (Component each : items) {
			if (each instanceof JMenu) {
				add(entries, under + ((JMenu) each).getText() + " > ", ((JMenu) each).getMenuComponents());
			} else if (each instanceof JMenuItem) {
				entries.put(under + ((JMenuItem) each).getText(), (JMenuItem) each);
			}
		}
	}

	/** What the network keeps: names, places, sizes, texts and arcs. */
	private static String picture(GraphPane pane) {
		ProbabilisticNetwork net = (ProbabilisticNetwork) pane.getController().getGraph();
		StringBuilder picture = new StringBuilder();
		for (Component each : pane.getComponents()) {
			if (each instanceof UShapeProbabilisticNode) { // where it was moved to, also when no step took care of that
				((UShapeProbabilisticNode) each).copyBoundsToNode();
			}
		}
		for (Node node : net.getNodes()) {
			picture.append(node.getName()).append(' ').append(node.getPosition()).append(' ').append(node.getWidth()).append('x')
					.append(node.getHeight()).append(' ').append(node.getDescription()).append('\n');
		}
		for (Edge edge : net.getEdges()) {
			picture.append(edge.getOriginNode().getName()).append("->").append(edge.getDestinationNode().getName()).append('\n');
		}
		return picture.toString();
	}

	private interface InWindow {
		void run(NetworkWindow window, List<UShapeProbabilisticNode> nodes) throws Exception;
	}

	/** Shows asia.net in a window of this style, does this on the interface thread, and closes. */
	private static void inAsia(String windowStyle, InWindow what) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, windowStyle);
		UnBBayesFrame[] frame = new UnBBayesFrame[1];
		NetworkWindow[] window = new NetworkWindow[1];
		EdtTestSupport.runOnEdt(() -> {
			frame[0] = new unbbayes.controller.MainController().getScreen();
			frame[0].setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
			window[0] = new NetworkWindow(
					(ProbabilisticNetwork) new unbbayes.io.NetIO().load(new java.io.File("examples/bn/net/asia.net")));
			frame[0].addWindow(window[0]);
			frame[0].setVisible(true);
			window[0].setVisible(true);
			frame[0].validate();
		});
		try {
			EdtTestSupport.settle();
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(() -> {
				List<UShapeProbabilisticNode> nodes = new ArrayList<UShapeProbabilisticNode>();
				for (Component each : window[0].getGraphPane().getComponents()) {
					if (each instanceof UShapeProbabilisticNode) {
						nodes.add((UShapeProbabilisticNode) each);
					}
				}
				what.run(window[0], nodes);
			});
		} finally {
			EdtTestSupport.runOnEdt(() -> {
				MenuSelectionManager.defaultManager().clearSelectedPath();
				frame[0].dispose();
			});
		}
	}
}
