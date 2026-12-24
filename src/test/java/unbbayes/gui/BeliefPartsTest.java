package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.PathIterator;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.BeliefCard;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeBeliefs;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShapeProbabilisticNode;
import unbbayes.io.NetIO;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.PercentText;

/** The parts that show beliefs (#2881, #2989). Nothing here needs a display. */
public class BeliefPartsTest {

	private LookAndFeel before;
	private ProbabilisticNetwork net;
	private Shown shown;
	private BeliefCanvas canvas;
	private final List<String> clicked = new ArrayList<String>();

	/** What a window would say about its network. */
	private static class Shown implements NodeBeliefs {
		final Map<Node, Integer> observed = new IdentityHashMap<Node, Integer>();
		final Map<Node, Integer> hidden = new IdentityHashMap<Node, Integer>();
		Node readOnly, warned;

		@Override
		public String getName(Node node) {
			return node.getDescription();
		}

		@Override
		public List<Integer> getStates(Node node) {
			List<Integer> states = new ArrayList<Integer>();
			for (int i = 0; i < node.getStatesSize(); i++) {
				if (!Integer.valueOf(i).equals(hidden.get(node))) {
					states.add(i);
				}
			}
			return states;
		}

		@Override
		public double getBelief(Node node, int state) {
			return ((ProbabilisticNode) node).getMarginalAt(state);
		}

		@Override
		public boolean isObserved(Node node, int state) {
			return Integer.valueOf(state).equals(observed.get(node));
		}

		@Override
		public boolean isObservable(Node node) {
			return node != readOnly;
		}

		@Override
		public boolean isWarning(Node node, int state) {
			return node == warned && state == 0;
		}
	}

	@Before
	public void openAsia() throws Exception {
		before = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel(new FlatLightLaf());
		net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
		net.compile();
		shown = new Shown();
		canvas = canvas();
	}

	@After
	public void restoreTheTheme() throws Exception {
		UIManager.setLookAndFeel(before);
	}

	private BeliefCanvas canvas() {
		BeliefCanvas canvas = new BeliefCanvas(shown, new PercentText(1, Locale.ENGLISH));
		canvas.setNodes(net.getNodes(), Node::getParentNodes);
		canvas.setObserver((node, state) -> clicked.add(node.getName() + "=" + node.getStateAt(state)));
		canvas.setSize(canvas.getPreferredSize());
		return canvas;
	}

	private Rectangle boxOf(BeliefCanvas canvas, String name) {
		return canvas.boxOf(net.getNode(name));
	}

	/** Presses and lets go as Swing tells it: with the place on the screen. */
	private static void click(Component on, int x, int y, int count) {
		on.dispatchEvent(new MouseEvent(on, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK, x, y, count, false,
				MouseEvent.BUTTON1));
		on.dispatchEvent(new MouseEvent(on, MouseEvent.MOUSE_RELEASED, 0, 0, x, y, count, false, MouseEvent.BUTTON1));
	}

	private static Point row(Rectangle card, int row) {
		return new Point(card.x + 20, card.y + NodeStyle.HEADER_HEIGHT + row * NodeStyle.STATE_ROW_HEIGHT + 5);
	}

	private static void press(JComponent on, int key) {
		Object name = on.getInputMap().get(KeyStroke.getKeyStroke(key, 0));
		assertNotNull("a key for " + key, name);
		on.getActionMap().get(name).actionPerformed(null);
	}

	private static BufferedImage paint(Component c) {
		layOut(c);
		BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		c.printAll(g);
		g.dispose();
		return image;
	}

	private static void layOut(Component c) {
		c.doLayout();
		if (c instanceof Container) {
			for (Component child : ((Container) c).getComponents()) {
				layOut(child);
			}
		}
	}

	private static int count(BufferedImage image, Rectangle where, Color color) {
		int found = 0;
		for (int x = where.x; x < where.x + where.width; x++) {
			for (int y = where.y; y < where.y + where.height; y++) {
				found += (image.getRGB(x, y) & 0xffffff) == (color.getRGB() & 0xffffff) ? 1 : 0;
			}
		}
		return found;
	}

	// ---------------------------------------------------------------- where the cards are

	@Test
	public void aCauseIsAboveItsEffectAndNoCardCoversAnother() {
		for (Node node : net.getNodes()) {
			Rectangle box = canvas.boxOf(node);
			for (INode parent : node.getParentNodes()) {
				assertTrue(parent + " above " + node, canvas.boxOf((Node) parent).getMaxY() < box.y);
			}
			for (Node other : net.getNodes()) {
				assertTrue(node + ", " + other, node == other || !box.intersects(canvas.boxOf(other)));
			}
			assertTrue(new Rectangle(canvas.getPreferredSize()).contains(box));
		}
	}

	/** An arc that ran behind a card would seem to belong to it. */
	@Test
	public void noArcRunsThroughACard() {
		ProbabilisticNetwork wide = wide(23);
		canvas.setNodes(wide.getNodes(), Node::getParentNodes);
		assertArcsAreClear(wide.getNodes());
		canvas.setNodes(net.getNodes(), Node::getParentNodes);
		assertArcsAreClear(net.getNodes());
	}

	/** One node with many parents, each of which has the same parent. */
	private static ProbabilisticNetwork wide(int parents) {
		ProbabilisticNetwork wide = new ProbabilisticNetwork("wide");
		ProbabilisticNode first = node(wide, "first"), last = node(wide, "last");
		for (int i = 0; i < parents; i++) {
			ProbabilisticNode node = node(wide, "parent" + i);
			join(first, node);
			join(node, last);
		}
		join(first, last);
		return wide;
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		node.appendState("yes");
		node.appendState("no");
		node.initMarginalList();
		net.addNode(node);
		return node;
	}

	private static void join(Node parent, Node child) {
		child.getParentNodes().add(parent);
		parent.getChildNodes().add(child);
	}

	private void assertArcsAreClear(List<Node> nodes) {
		BeliefLayout layout = new BeliefLayout(nodes, Node::getParentNodes,
				node -> new BeliefCard(shown, new PercentText()).getSize(node));
		int arcs = 0;
		for (Node node : nodes) {
			arcs += node.getParentNodes().size();
		}
		assertEquals(arcs, layout.arcs.size());
		double[] at = new double[6];
		for (BeliefLayout.Arc arc : layout.arcs) {
			for (PathIterator way = arc.path.getPathIterator(null, 0.5); !way.isDone(); way.next()) {
				way.currentSegment(at);
				for (Node other : nodes) {
					if (other != arc.parent && other != arc.child) {
						assertFalse(arc.parent + " -> " + arc.child + " behind " + other, layout.boxes.get(other).contains(at[0], at[1]));
					}
				}
			}
		}
	}

	@Test
	public void manyParentsStandInRowsThatCanBeRead() {
		ProbabilisticNetwork wide = wide(23);
		canvas.setNodes(wide.getNodes(), Node::getParentNodes);
		Dimension size = canvas.getPreferredSize();
		assertTrue(size.toString(), size.width < 2 * size.height);
	}

	@Test
	public void onlyTheNodesItGetsAreShown() {
		Node lung = net.getNode("L"), smoking = net.getNode("S"), xRay = net.getNode("X");
		canvas.setNodes(Arrays.asList(smoking, lung), Node::getParentNodes);
		assertTrue(canvas.shows(lung));
		assertFalse(canvas.shows(xRay));
		assertNull(canvas.boxOf(xRay));
		canvas.setNodes(Collections.<Node>emptyList(), Node::getParentNodes);
		assertNull(canvas.getContentBounds());
		paint(canvas);
	}

	@Test
	public void theNodesKeepTheirOwnPlaces() {
		Point place = new Point((int) net.getNode("L").getPosition().getX(), (int) net.getNode("L").getPosition().getY());
		canvas.setNodes(net.getNodes(), Node::getParentNodes);
		assertEquals(place, new Point((int) net.getNode("L").getPosition().getX(), (int) net.getNode("L").getPosition().getY()));
	}

	// ---------------------------------------------------------------- the user

	@Test
	public void aClickOnAStateTellsTheObserverOnce() {
		Point yes = row(boxOf(canvas, "S"), 0);
		click(canvas, yes.x, yes.y, 1);
		assertEquals("[S=" + net.getNode("S").getStateAt(0) + "]", clicked.toString());
		click(canvas, yes.x, yes.y, 2); // the second click of a double-click
		assertEquals(1, clicked.size());
		assertNull(canvas.getSelectedNode());
	}

	@Test
	public void aClickFindsItsStateWhenTheCanvasIsZoomed() {
		canvas.setZoom(1.5);
		Point no = row(boxOf(canvas, "S"), 1);
		click(canvas, (int) (no.x * 1.5), (int) (no.y * 1.5), 1);
		assertEquals("[S=" + net.getNode("S").getStateAt(1) + "]", clicked.toString());
	}

	@Test
	public void aStateThatIsHiddenDoesNotShiftTheClick() {
		shown.hidden.put(net.getNode("S"), 0);
		canvas.beliefsChanged();
		Point first = row(boxOf(canvas, "S"), 0);
		click(canvas, first.x, first.y, 1);
		assertEquals("[S=" + net.getNode("S").getStateAt(1) + "]", clicked.toString());
	}

	@Test
	public void aNodeThatCanOnlyBeReadIsSelectedInstead() {
		shown.readOnly = net.getNode("S");
		Point yes = row(boxOf(canvas, "S"), 0);
		click(canvas, yes.x, yes.y, 1);
		assertTrue(clicked.isEmpty());
		assertSame(shown.readOnly, canvas.getSelectedNode());
	}

	@Test
	public void aClickOnTheTitleSelectsAndTellsTheListeners() {
		int[] told = {0};
		canvas.addChangeListener(e -> told[0]++);
		canvas.setSelectedNode(net.getNode("L"));
		assertEquals("only what the user selects is told", 0, told[0]);
		Rectangle card = boxOf(canvas, "S");
		click(canvas, card.x + 20, card.y + 8, 1);
		assertSame(net.getNode("S"), canvas.getSelectedNode());
		assertEquals(1, told[0]);
	}

	@Test
	public void theArrowsGoFromNodeToNode() {
		press(canvas, KeyEvent.VK_DOWN);
		Node first = canvas.getSelectedNode();
		assertNotNull("the first one, when none is selected", first);
		press(canvas, KeyEvent.VK_DOWN);
		assertTrue(canvas.boxOf(first).y < canvas.boxOf(canvas.getSelectedNode()).y);
		assertEquals(canvas.getSelectedNode().getDescription(), canvas.getAccessibleContext().getAccessibleDescription());
	}

	@Test
	public void aNodeThatIsOutOfSightIsBroughtIntoView() {
		ProbabilisticNetwork wide = wide(23);
		canvas.setNodes(wide.getNodes(), Node::getParentNodes);
		JScrollPane pane = new JScrollPane();
		JViewport viewport = pane.getViewport();
		viewport.setView(canvas);
		pane.setSize(300, 200);
		layOut(pane);
		canvas.setSize(canvas.getPreferredSize());
		Node last = wide.getNode("last");
		assertFalse(viewport.getViewRect().contains(canvas.boxOf(last)));
		canvas.showNode(last);
		assertTrue(viewport.getViewRect() + " " + canvas.boxOf(last), viewport.getViewRect().contains(canvas.boxOf(last)));
	}

	@Test
	public void theCanvasIsNeverLargerThanItsCardsNeed() {
		JScrollPane pane = new JScrollPane(canvas);
		pane.setSize(900, 700);
		layOut(pane);
		Dimension size = canvas.getPreferredSize();
		canvas.zoomToFit();
		layOut(pane);
		assertTrue(canvas.getPreferredSize() + " " + pane.getViewport().getExtentSize(),
				canvas.getPreferredSize().width <= pane.getViewport().getExtentSize().width);
		canvas.zoomIn();
		canvas.zoomOut();
		canvas.zoomOut();
		canvas.zoomOut();
		canvas.resetZoom();
		assertEquals("the empty space around the cards isn't a part of the network", size, canvas.getPreferredSize());
	}

	// ---------------------------------------------------------------- the colours

	@Test
	public void onlyTheMostLikelyStateHasTheAccentAndGreenMeansObserved() {
		CanvasPalette palette = CanvasPalette.current();
		BufferedImage image = paint(canvas);
		Rectangle card = boxOf(canvas, "A");
		Rectangle top = new Rectangle(card.x, row(card, 0).y - 5, card.width, NodeStyle.STATE_ROW_HEIGHT);
		Rectangle below = new Rectangle(card.x, row(card, 1).y - 5, card.width, NodeStyle.STATE_ROW_HEIGHT);
		assertEquals(0, count(image, top, palette.mostLikely())); // yes, 1%
		assertTrue(count(image, below, palette.mostLikely()) > 100);
		assertEquals(0, count(image, card, palette.observed()));
		shown.observed.put(net.getNode("A"), 0);
		canvas.beliefsChanged();
		assertTrue(count(paint(canvas), card, palette.observed()) > 100);
	}

	@Test
	public void aStateThatShouldNotBePossibleIsWarnedAbout() {
		CanvasPalette palette = CanvasPalette.current();
		Rectangle card = boxOf(canvas, "A");
		assertEquals(0, count(paint(canvas), card, palette.warning()));
		shown.warned = net.getNode("A");
		assertTrue(count(paint(canvas), card, palette.warning()) > 0);
	}

	/** The card is a class of its own: the shape of today's window keeps its colours, and painting a card changes nothing of its node. */
	@Test
	public void theCardOfTodaysWindowLooksAsBefore() {
		CanvasPalette palette = CanvasPalette.current();
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("A"); // yes 1%, no 99%
		node.setDisplayMode(Node.DISPLAY_MODE_BAR);
		BufferedImage before = todaysCard(node);
		Rectangle all = new Rectangle(before.getWidth(), before.getHeight());
		assertTrue("the ramp of colours", count(before, all, palette.barColor(node.getMarginalAt(1))) > 100);
		assertEquals("not the new accent", 0, count(before, all, palette.mostLikely()));
		Rectangle place = new Rectangle((int) node.getPosition().x, (int) node.getPosition().y, node.getWidth(), node.getHeight());
		shown.observed.put(node, 0);
		paint(canvas());
		assertEquals(place, new Rectangle((int) node.getPosition().x, (int) node.getPosition().y, node.getWidth(), node.getHeight()));
		assertEquals(Node.DISPLAY_MODE_BAR, node.getDisplayMode());
		BufferedImage after = todaysCard(node);
		for (int x = 0; x < all.width; x++) {
			for (int y = 0; y < all.height; y++) {
				assertEquals(x + "," + y, before.getRGB(x, y), after.getRGB(x, y));
			}
		}
	}

	private static BufferedImage todaysCard(Node node) {
		UShapeProbabilisticNode shape = new UShapeProbabilisticNode(new UCanvas(), node, 0, 0, 160, 60);
		shape.setSize(Math.max(1, shape.getWidth()), Math.max(1, shape.getHeight()));
		return paint(shape);
	}

	// ---------------------------------------------------------------- the bars of one node

	private NodeBars bars() {
		NodeBars bars = new NodeBars(shown, new PercentText(1, Locale.ENGLISH));
		bars.setObserver((node, state) -> clicked.add(node.getName() + "=" + node.getStateAt(state)));
		bars.setNode(net.getNode("S"));
		bars.setSize(240, bars.getPreferredSize().height);
		return bars;
	}

	@Test
	public void theBarsWorkWithTheMouseAndWithTheKeyboard() {
		NodeBars bars = bars();
		String yes = "S=" + net.getNode("S").getStateAt(0), no = "S=" + net.getNode("S").getStateAt(1);
		click(bars, 30, 10, 1);
		click(bars, 30, 10, 2);
		assertEquals(Arrays.asList(yes), clicked);
		press(bars, KeyEvent.VK_DOWN);
		press(bars, KeyEvent.VK_SPACE);
		press(bars, KeyEvent.VK_DOWN); // there is no third one
		press(bars, KeyEvent.VK_ENTER);
		assertEquals(Arrays.asList(yes, no, no), clicked);
		assertTrue(bars.getAccessibleContext().getAccessibleDescription(),
				bars.getAccessibleContext().getAccessibleDescription().contains("50.0%"));
		shown.readOnly = net.getNode("S");
		bars.setNode(net.getNode("S"));
		assertFalse(bars.isFocusable());
		click(bars, 30, 10, 1);
		assertEquals(3, clicked.size());
	}

	// ---------------------------------------------------------------- the list of nodes with a value

	private static ResourceBundle words(boolean english) {
		return ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(),
				english ? Locale.ENGLISH : new Locale("pt", "BR"));
	}

	private NodeValueList.Row row(String name, boolean removable) {
		return new NodeValueList.Row(net.getNode(name), net.getNode(name).getDescription(), "yes", null, true, removable);
	}

	private static List<AbstractButton> buttons(Container in, String name) {
		List<AbstractButton> found = new ArrayList<AbstractButton>();
		for (Component c : in.getComponents()) {
			if (name.equals(c.getName())) {
				found.add((AbstractButton) c);
			} else if (c instanceof Container) {
				found.addAll(buttons((Container) c, name));
			}
		}
		return found;
	}

	@Test
	public void theListOfValuesShowsAFewRowsAndThenAll() {
		NodeValueList list = new NodeValueList(words(true));
		List<Node> chosen = new ArrayList<Node>(), removed = new ArrayList<Node>();
		list.setChooser(chosen::add);
		list.setRemover(removed::add);
		List<NodeValueList.Group> groups = Arrays.asList(
				new NodeValueList.Group("Added here", 5, Arrays.asList(row("A", true))),
				new NodeValueList.Group("From the file", 2, Arrays.asList(row("S", false), row("L", false), row("T", false), row("B", false))));
		list.setGroups(groups);
		assertEquals(3, buttons(list, "nodeValue").size());
		assertEquals("only what was added can be taken back", 1, buttons(list, "takeBack").size());
		buttons(list, "nodeValue").get(1).doClick(0);
		buttons(list, "takeBack").get(0).doClick(0);
		assertEquals(Arrays.asList(net.getNode("S")), chosen);
		assertEquals(Arrays.asList(net.getNode("A")), removed);

		assertEquals("Show all 4", buttons(list, "nodeValuesAll").get(0).getText());
		buttons(list, "nodeValuesAll").get(0).doClick(0);
		assertEquals(5, buttons(list, "nodeValue").size());
		list.setGroups(groups);
		assertEquals("it stays open", 5, buttons(list, "nodeValue").size());
	}

	/** The pictures for the review: -Dunbbayes.test.shots=folder writes them. */
	@Test
	public void thePartsPaintInBothThemes() throws Exception {
		for (String theme : new String[] {"light", "dark"}) {
			UIManager.setLookAndFeel("light".equals(theme) ? new FlatLightLaf() : new FlatDarkLaf());
			shown.observed.put(net.getNode("S"), 0);
			canvas = canvas();
			canvas.setSelectedNode(net.getNode("L"));
			write(paint(canvas), "canvas-" + theme);
			NodeValueList list = new NodeValueList(words(true));
			list.setGroups(Arrays.asList(new NodeValueList.Group("Added here", 5, Arrays.asList(row("A", true), row("E", true))),
					new NodeValueList.Group("From the file", 2, Arrays.asList(row("S", false), row("L", false), row("T", false), row("B", false)))));
			javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.BorderLayout(20, 20));
			panel.setBorder(javax.swing.BorderFactory.createEmptyBorder(14, 14, 14, 14));
			panel.add(list, java.awt.BorderLayout.WEST);
			panel.add(bars(), java.awt.BorderLayout.CENTER);
			panel.add(new ZoomBox(canvas, words(false)), java.awt.BorderLayout.SOUTH);
			list.setPreferredSize(new Dimension(250, 260));
			panel.setSize(560, 340);
			write(paint(panel), "parts-" + theme);
		}
	}

	private static void write(BufferedImage image, String name) throws Exception {
		String folder = System.getProperty("unbbayes.test.shots");
		if (folder != null) {
			javax.imageio.ImageIO.write(image, "png", new File(folder, name + ".png"));
		}
	}
}
