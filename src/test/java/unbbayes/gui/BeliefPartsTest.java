package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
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
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.LookAndFeel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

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

/**
 * The parts that show beliefs (#2881, #2989). Nothing here needs a display. Everything runs on the event thread, as in the program: a scroll
 * pane also gets events there, and beside a test on another thread they can put the view back where it was (#3936).
 */
@RunWith(EdtTestSupport.OnEdt.class)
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
		double before = Double.NaN;

		@Override
		public double getBeliefBefore(Node node, int state) {
			return state == 0 ? before : 1 - before;
		}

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
	public void openAsia() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			before = UIManager.getLookAndFeel();
			UIManager.setLookAndFeel(new FlatLightLaf());
			net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
			net.compile();
			shown = new Shown();
			canvas = canvas();
		});
	}

	@After
	public void restoreTheTheme() throws Throwable {
		EdtTestSupport.runOnEdt(() -> UIManager.setLookAndFeel(before));
	}

	private BeliefCanvas canvas() {
		BeliefCanvas canvas = new BeliefCanvas(shown, new PercentText(1, Locale.ENGLISH));
		canvas.setNodes(net.getNodes(), Node::getParentNodes);
		canvas.setObserver((node, state) -> clicked.add(node.getName() + "=" + node.getStateAt(state)));
		canvas.setSize(canvas.getPreferredSize());
		return canvas;
	}

	/** The MEBN editor doesn't ask for moves (#2989). */
	@Test
	public void theCardsStayUnlessAWindowLetsThemMove() {
		BeliefCanvas canvas = canvas();
		Node node = net.getNodes().get(0);
		Rectangle before = canvas.boxOf(node);
		Point from = new Point(before.x + 10, before.y + 5);
		for (Runnable listener : new Runnable[] {null, () -> clicked.add("moved")}) {
			canvas.setMoveListener(listener);
			canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK, from.x, from.y, 1, false,
					MouseEvent.BUTTON1));
			canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_DRAGGED, 0, MouseEvent.BUTTON1_DOWN_MASK, from.x - 9, from.y, 0, false,
					MouseEvent.NOBUTTON));
			canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_RELEASED, 0, 0, from.x - 9, from.y, 1, false, MouseEvent.BUTTON1));
			assertEquals(listener != null, canvas.hasMovedCards());
			assertEquals(before.x - (listener == null ? 0 : 9), canvas.boxOf(node).x);
		}
		assertEquals(Arrays.asList("moved"), clicked);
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

	/** Beside a taller card, an arc that turned at the bottom of its own card ran behind the taller one. */
	@Test
	public void noArcRunsBehindATallerCardBesideItsOwn() {
		ProbabilisticNetwork uneven = new ProbabilisticNetwork("uneven");
		ProbabilisticNode left = node(uneven, "left"), tall = node(uneven, "tall"), right = node(uneven, "right");
		for (int i = 0; i < 6; i++) {
			tall.appendState("state" + i);
		}
		tall.initMarginalList();
		ProbabilisticNode first = node(uneven, "first"), second = node(uneven, "second"), third = node(uneven, "third");
		for (ProbabilisticNode child : new ProbabilisticNode[] {first, second, third}) {
			join(left, child);
			join(tall, child);
			join(right, child);
		}
		assertArcsAreClear(uneven.getNodes());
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

	/** Eight parents stand in two rows, so the arcs of the upper row go through the gaps of the lower one. */
	@Test
	public void arcsInTheSameGapDoNotCross() {
		List<Node> nodes = new ArrayList<Node>();
		for (int i = 0; i < 9; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("n" + i);
			nodes.add(node);
		}
		List<Node> parents = nodes.subList(0, 8);
		BeliefLayout layout = new BeliefLayout(nodes, node -> node == nodes.get(8) ? parents : Collections.<Node>emptyList(),
				node -> new Dimension(150, 90));
		List<double[]> passes = new ArrayList<double[]>(); // where an arc comes from, where it goes through
		for (BeliefLayout.Arc arc : layout.arcs) {
			double[] c = new double[6];
			double x = 0, before = 0;
			for (PathIterator i = arc.path.getPathIterator(null); !i.isDone(); i.next()) {
				int kind = i.currentSegment(c);
				if (kind == PathIterator.SEG_LINETO) {
					passes.add(new double[] {before, c[0]});
				}
				before = kind == PathIterator.SEG_CUBICTO ? x : before;
				x = kind == PathIterator.SEG_CUBICTO ? c[4] : c[0];
			}
		}
		assertEquals(4, passes.size());
		int together = 0;
		for (double[] one : passes) {
			for (double[] other : passes) {
				if (one != other && Math.abs(one[1] - other[1]) < 12) {
					together++;
					assertTrue("they keep their order", (one[0] < other[0]) == (one[1] < other[1]));
				}
			}
		}
		assertTrue("the case has two arcs in a gap", together > 0);
	}

	@Test
	public void aLongNameOnACardIsInItsTooltip() {
		Node node = net.getNode("A");
		node.setDescription("TheDistanceFromOneStarshipToAnotherOne(ST1, T0)");
		canvas.setNodes(net.getNodes(), Node::getParentNodes);
		Rectangle box = canvas.boxOf(node);
		MouseEvent over = new MouseEvent(canvas, MouseEvent.MOUSE_MOVED, 0, 0, box.x + 20, box.y + 5, 0, false);
		assertTrue(canvas.getToolTipText(over), canvas.getToolTipText(over).startsWith(node.getDescription()));
		box = canvas.boxOf(net.getNode("S"));
		over = new MouseEvent(canvas, MouseEvent.MOUSE_MOVED, 0, 0, box.x + 20, box.y + 5, 0, false);
		assertEquals(shown.getHint(net.getNode("S")), canvas.getToolTipText(over));
	}

	@Test
	public void theFocusFromTheKeyboardAlwaysHasACard() {
		canvas.setSelectedNode(null);
		gainFocus(canvas);
		Node first = canvas.getSelectedNode();
		assertTrue(first != null);
		for (Node node : net.getNodes()) {
			assertTrue("it is in the top row", canvas.boxOf(node).y >= canvas.boxOf(first).y);
		}
	}

	@Test
	public void aRowOfTheBarsSaysThatItIsObservedAndShowsThePointer() {
		Node node = net.getNode("S");
		NodeBars bars = bars();
		bars.setSize(200, bars.getPreferredSize().height);
		int plain = paint(bars).getRGB(100, 3);
		assertEquals(node.getStateAt(0) + " 50.0%", bars.getAccessibleContext().getAccessibleDescription());
		MouseEvent move = new MouseEvent(bars, MouseEvent.MOUSE_MOVED, 0, 0, 100, 10, 0, false);
		for (MouseMotionListener listener : bars.getMouseMotionListeners()) {
			listener.mouseMoved(move);
		}
		assertTrue("the tint", plain != paint(bars).getRGB(100, 3));
		shown.observed.put(node, 0);
		bars.setNode(node);
		assertEquals(node.getStateAt(0) + " 50.0%, observed", bars.getAccessibleContext().getAccessibleDescription());
	}

	/** Every change makes new buttons, and the keyboard's focus must not get lost with the old ones. */
	@Test
	public void theListKeepsTheFocus() {
		NodeValueList list = new NodeValueList(words(true));
		List<String> added = new ArrayList<String>(Arrays.asList("A", "E", "X"));
		Runnable show = () -> {
			List<NodeValueList.Row> rows = new ArrayList<NodeValueList.Row>();
			for (String name : added) {
				rows.add(row(name, true));
			}
			List<NodeValueList.Group> groups = new ArrayList<NodeValueList.Group>();
			if (!rows.isEmpty()) {
				groups.add(new NodeValueList.Group("Added here", 5, rows, "Clear", null));
			}
			groups.add(new NodeValueList.Group("From the file", 2, Arrays.asList(row("S", false), row("L", false), row("T", false), row("B", false))));
			list.setGroups(groups);
		};
		show.run();
		assertNull("nothing takes the focus by itself", list.getFocused());
		list.setRemover(node -> {
			added.remove(node.getName());
			show.run();
		});
		gainFocus(buttons(list, "takeBack").get(1));
		buttons(list, "takeBack").get(1).doClick(0);
		assertEquals("the next one that can be taken back", buttons(list, "takeBack").get(1), list.getFocused());
		list.getFocused().doClick(0);
		assertEquals("the last one", buttons(list, "takeBack").get(0), list.getFocused());
		list.getFocused().doClick(0);
		assertEquals("the first row", buttons(list, "nodeValue").get(0), list.getFocused());

		gainFocus(buttons(list, "nodeValuesAll").get(0));
		buttons(list, "nodeValuesAll").get(0).doClick(0);
		assertEquals("the first new row", buttons(list, "nodeValue").get(2), list.getFocused());
		show.run();
		assertEquals("the same row", buttons(list, "nodeValue").get(2), list.getFocused());
	}

	/** A card outside the canvas, such as in a shape of today's window, needs nothing but the painter (#2989). */
	@Test
	public void theCardWorksWithoutTheCanvas() {
		Node node = net.getNode("A");
		BeliefCard card = new BeliefCard(shown, new PercentText(1, Locale.ENGLISH));
		Rectangle place = new Rectangle(new Point(30, 40), card.getSize(node));
		assertEquals(-1, card.getStateAt(node, place, 40, 45));
		assertEquals(0, card.getStateAt(node, place, 40, 40 + NodeStyle.HEADER_HEIGHT + 3));
		assertEquals(1, card.getStateAt(node, place, 40, 40 + NodeStyle.HEADER_HEIGHT + NodeStyle.STATE_ROW_HEIGHT + 3));
		BufferedImage image = new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		card.paint(g, node, place, false, -1);
		int outside = image.getRGB(place.x - 4, place.y + place.height / 2);
		card.paintFocus(g, node, place, 1);
		g.dispose();
		assertEquals("the outline is 3 px outside", CanvasPalette.current().text().getRGB(), image.getRGB(place.x - 4, place.y + place.height / 2));
		assertTrue(outside != image.getRGB(place.x - 4, place.y + place.height / 2));
	}

	/** The outline of the focus is for the keyboard. With the mouse, the pointer says where one is. */
	@Test
	public void theSelectedCardShowsTheKeyboardsFocus() {
		canvas.setSelectedNode(net.getNode("L"));
		Rectangle box = canvas.boxOf(net.getNode("L"));
		Point edge = new Point(box.x - 4, box.y + box.height / 2);
		int text = CanvasPalette.current().text().getRGB();
		assertTrue(paint(canvas).getRGB(edge.x, edge.y) != text);
		gainFocus(canvas);
		assertEquals(text, paint(canvas).getRGB(edge.x, edge.y));
		click(canvas, box.x + 10, box.y + 5, 1);
		assertTrue(paint(canvas).getRGB(edge.x, edge.y) != text);
	}

	/** A second click takes an observation back, so the card has to be where it was, also when it or another one has fewer states now. */
	@Test
	public void theCardsStayInPlaceWhenAStateIsHidden() {
		Map<Node, Point> before = new IdentityHashMap<Node, Point>();
		for (Node node : net.getNodes()) {
			before.put(node, canvas.boxOf(node).getLocation());
		}
		int high = canvas.boxOf(net.getNode("A")).height;
		Dimension size = canvas.getPreferredSize();
		shown.hidden.put(net.getNode("A"), 0);
		canvas.beliefsChanged();
		assertEquals(high - NodeStyle.STATE_ROW_HEIGHT, canvas.boxOf(net.getNode("A")).height);
		for (Node node : net.getNodes()) {
			assertEquals(before.get(node), canvas.boxOf(node).getLocation());
		}
		canvas.setNodes(net.getNodes(), Node::getParentNodes);
		assertEquals("the room is there from the start", size, canvas.getPreferredSize());
		assertEquals(before.get(net.getNode("X")), canvas.boxOf(net.getNode("X")).getLocation());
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

	/** The scroll pane isn't laid out again between the two calls, as when a node that was hidden is chosen in a list (#3936). */
	@Test
	public void aNodeThatHasJustComeIsBroughtIntoView() {
		ProbabilisticNetwork wide = wide(23);
		Node last = wide.getNode("last");
		canvas.setNodes(Collections.singletonList(wide.getNode("first")), Node::getParentNodes);
		JScrollPane pane = new JScrollPane(canvas);
		JViewport viewport = pane.getViewport();
		pane.setSize(300, 200);
		layOut(pane);
		canvas.setNodes(wide.getNodes(), Node::getParentNodes);
		canvas.showNode(last);
		layOut(pane);
		assertTrue(viewport.getViewRect() + " " + canvas.boxOf(last), viewport.getViewRect().contains(canvas.boxOf(last)));

		// and back: a canvas that is smaller again doesn't leave the view behind its end
		canvas.setNodes(Collections.singletonList(wide.getNode("first")), Node::getParentNodes);
		canvas.showNode(wide.getNode("first"));
		layOut(pane);
		assertEquals(new Point(), viewport.getViewPosition());
		assertTrue(viewport.getViewRect().contains(canvas.boxOf(wide.getNode("first"))));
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

	/** On a sharper screen the words are drawn a little wider than they are measured: the last letter of a link was cut. */
	@Test
	public void aLinkShowsItsLastLetterOnASharperScreen() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (String words : new String[] {"Edit in Model", "Editar no Modelo", "See all 72"}) {
				javax.swing.JButton link = NodeValueList.link(words);
				int width = link.getPreferredSize().width;
				assertEquals(words, ink(link, width + 40), ink(link, width));
			}
		});
	}

	/** @return how many pixels the button paints at two pixels to the point, at this width */
	private static int ink(javax.swing.JButton button, int width) {
		button.setSize(width, button.getPreferredSize().height);
		java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(width * 2, button.getHeight() * 2,
				java.awt.image.BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		button.print(g);
		g.dispose();
		int painted = 0;
		for (int pixel : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())) {
			painted += pixel >>> 24 > 128 ? 1 : 0;
		}
		return painted;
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
		click(bars, bars.getWidth() - 2, 10, 1); // the whole row takes the click, also where its percentage ends
		assertEquals(yes, clicked.remove(3));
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
		return new NodeValueList.Row(net.getNode(name), net.getNode(name).getDescription(), "yes", null, NodeValueList.Mark.CHECK, removable);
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

	/** <i>Clear what I added</i> stands beside the title of its group. */
	@Test
	public void aGroupCanHaveALinkBesideItsTitle() {
		NodeValueList list = new NodeValueList(words(true));
		int[] ran = {0};
		list.setGroups(Arrays.asList(new NodeValueList.Group("Added here", 5, Arrays.asList(row("A", true)), "Clear", () -> ran[0]++),
				new NodeValueList.Group("From the file", 5, Arrays.asList(row("S", false)))));
		list.setSize(250, 200);
		layOut(list);
		assertEquals(1, buttons(list, "nodeValuesAction").size());
		assertEquals("before the first row", list.getComponent(0), buttons(list, "nodeValuesAction").get(0).getParent());
		buttons(list, "nodeValuesAction").get(0).doClick(0);
		assertEquals(1, ran[0]);
	}

	@Test
	public void anObservedNodeAmongOthersSaysSo() {
		NodeValueList list = new NodeValueList(words(true));
		list.setGroups(Arrays.asList(new NodeValueList.Group(null, 5, Arrays.asList(
				new NodeValueList.Row(net.getNode("A"), "Asia", "yes", null, NodeValueList.Mark.TICK, false),
				new NodeValueList.Row(net.getNode("S"), "Smoker", "yes 50.0%", null, NodeValueList.Mark.NONE, false)))));
		assertEquals("Asia, yes, observed", buttons(list, "nodeValue").get(0).getAccessibleContext().getAccessibleName());
		assertEquals("Asia, yes, observed", buttons(list, "nodeValue").get(0).getToolTipText(null));
		assertEquals("Smoker, yes 50.0%", buttons(list, "nodeValue").get(1).getAccessibleContext().getAccessibleName());
	}

	@Test
	public void aLongNameKeepsWhatIsInItsBrackets() {
		FontMetrics metrics = new Canvas().getFontMetrics(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
		String name = "DistFromOwn(ST1, T0)";
		assertEquals(name, NodeStyle.fitInTheMiddle(metrics, name, metrics.stringWidth(name)));
		int room = metrics.stringWidth("DistFr\u2026(ST1, T0)");
		String cut = NodeStyle.fitInTheMiddle(metrics, name, room);
		assertTrue(cut, cut.startsWith("Dist") && cut.endsWith("\u2026(ST1, T0)"));
		for (String each : new String[] {name, "A long name without brackets", "f(a, very, long, list, of, arguments)"}) {
			for (int width = 20; width < 200; width += 10) {
				assertTrue(each + " in " + width, metrics.stringWidth(NodeStyle.fitInTheMiddle(metrics, each, width)) <= width);
			}
		}
	}

	/** The pictures for the review: -Dunbbayes.test.shots=folder writes them. */
	@Test
	public void thePartsPaintInBothThemes() throws Exception {
		Node s = net.getNode("S"), l = net.getNode("L"), a = net.getNode("A");
		for (String theme : new String[] {"light", "dark"}) {
			UIManager.setLookAndFeel("light".equals(theme) ? new FlatLightLaf() : new FlatDarkLaf());
			shown = new Shown();
			shown.observed.put(s, 0);
			canvas = canvas();
			canvas.setSelectedNode(l);
			write(paint(canvas), "canvas-" + theme);

			JPanel sheet = new JPanel(null);
			sheet.setBackground(CanvasPalette.current().nodeFill());
			sheet.setSize(1130, 700);
			shown = new Shown();
			put(sheet, "Card", card(a, false, -1), 0, 0, 200);
			put(sheet, "Under the pointer", card(a, false, 0), 220, 0, 200);
			put(sheet, "Selected", card(a, true, -1), 440, 0, 200);
			shown.observed.put(a, 0);
			put(sheet, "Observed", card(a, false, -1), 660, 0, 200);
			shown.observed.clear();
			shown.warned = a;
			put(sheet, "A state in the warning colour", card(a, false, -1), 880, 0, 200);
			shown.warned = null;
			shown.hidden.put(a, 0);
			put(sheet, "A state that is hidden", card(a, false, -1), 0, 125, 200);
			shown.hidden.clear();
			put(sheet, "The keyboard's focus on the card", focusedCard(a, -1), 220, 125, 200);
			put(sheet, "And on a state", focusedCard(a, 1), 440, 125, 200);
			put(sheet, "Zoom", new ZoomBox(canvas, words(false)), 660, 125, 200);

			put(sheet, "Bars", bars(), 0, 260, 200);
			NodeBars hovered = bars();
			for (MouseMotionListener listener : hovered.getMouseMotionListeners()) {
				listener.mouseMoved(new MouseEvent(hovered, MouseEvent.MOUSE_MOVED, 0, 0, 10, 50, 0, false));
			}
			put(sheet, "Bars under the pointer", hovered, 880, 135, 200);
			NodeBars focused = bars();
			gainFocus(focused);
			put(sheet, "With the keyboard's focus", focused, 220, 260, 200);
			shown.before = 0.35;
			put(sheet, "With the mark: before", bars(), 440, 260, 200);
			shown.before = Double.NaN;
			shown.observed.put(s, 0);
			put(sheet, "Observed", bars(), 660, 260, 200);
			shown.readOnly = s;
			put(sheet, "Observed, only to be read", bars(), 880, 260, 200);

			NodeValueList list = new NodeValueList(words(true));
			list.setGroups(Arrays.asList(
					new NodeValueList.Group("Added here", 5, Arrays.asList(row("A", true), row("E", true)), "Clear what I added", () -> { }),
					new NodeValueList.Group("From the file", 2, Arrays.asList(row("S", false), row("L", false), row("T", false), row("B", false)))));
			buttons(list, "nodeValue").get(1).getModel().setRollover(true);
			gainFocus(buttons(list, "nodeValue").get(2));
			put(sheet, "Values: pointer on the 2nd, focus on the 3rd", list, 0, 400, 260);
			NodeValueList mixed = new NodeValueList(words(true));
			mixed.setGroups(Arrays.asList(new NodeValueList.Group(null, 5, Arrays.asList(
					new NodeValueList.Row(a, "HarmPotential(ST1, T0)", "false 95.0%", null, NodeValueList.Mark.NONE, false),
					new NodeValueList.Row(s, "HarmPotential(ST2, T0)", "true", null, NodeValueList.Mark.TICK, false),
					new NodeValueList.Row(l, "DistanceFromOwnStarship(ST3, T0)", "Phaser2Range", null, NodeValueList.Mark.TICK, false)))));
			put(sheet, "Values of any nodes", mixed, 300, 400, 260);
			NodeListPanel nodes = new NodeListPanel(words(true));
			nodes.setKindShown(false);
			nodes.setObserved(node -> node == s);
			nodes.setTexts(node -> "DistanceFromOwn(" + node.getName() + ", T0)", node -> node == s ? "TorpedoRange" : "Phaser2Range 70.2%");
			nodes.setNodes(net.getNodes());
			nodes.setSelectedNode(l);
			put(sheet, "Nodes with their beliefs", nodes, 600, 400, 260);
			write(paint(sheet), "parts-" + theme);
		}
	}

	private JComponent card(Node node, boolean selected, int hovered) {
		BeliefCard card = new BeliefCard(shown, new PercentText(1, Locale.ENGLISH));
		Dimension size = card.getSize(node);
		BufferedImage image = new BufferedImage(size.width + 16, size.height + 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics(); // now, because what is shown changes for the next one
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		card.paint(g, node, new Rectangle(8, 8, size.width, size.height), selected, hovered);
		g.dispose();
		return new JLabel(new ImageIcon(image), SwingConstants.LEFT);
	}

	private JComponent focusedCard(Node node, int state) {
		JLabel label = (JLabel) card(node, true, -1);
		Graphics2D g = ((BufferedImage) ((ImageIcon) label.getIcon()).getImage()).createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		BeliefCard card = new BeliefCard(shown, new PercentText(1, Locale.ENGLISH));
		card.paintFocus(g, node, new Rectangle(new Point(8, 8), card.getSize(node)), state);
		g.dispose();
		return label;
	}

	private void gainFocus(JComponent c) {
		for (FocusListener listener : c.getFocusListeners()) {
			listener.focusGained(new FocusEvent(c, FocusEvent.FOCUS_GAINED));
		}
	}

	/** On Linux, a screen at 150% or 200% had letters wider than Swing had measured, and the bold part covered the space before it. */
	@Test
	public void theSpaceBeforeABoldNameStaysAtEveryScale() {
		for (String words : new String[] {"The observation lowered ", "A observa\u00e7\u00e3o reduziu "}) {
			WrappedText whole = new WrappedText(false), start = new WrappedText(false);
			whole.setWords(words, "s1", " from 10.0%");
			start.setWords(words);
			for (WrappedText each : new WrappedText[] {whole, start}) {
				each.setSize(600, 40);
			}
			double bold;
			try {
				bold = whole.modelToView2D(words.length()).getX();
			} catch (javax.swing.text.BadLocationException e) {
				throw new AssertionError(e);
			}
			for (double scale : new double[] {1, 1.25, 1.5, 2}) {
				double gap = bold - inkEnd(start, scale);
				assertTrue(words + "at " + scale + ": " + gap, gap > 2.5 && gap < 9);
			}
		}
	}

	/** @return where the last letter ends, in the part's own pixels */
	private static double inkEnd(JComponent part, double scale) {
		BufferedImage image = new BufferedImage((int) (part.getWidth() * scale), (int) (part.getHeight() * scale), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(CanvasPalette.current().nodeFill());
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		g.scale(scale, scale);
		part.printAll(g);
		g.dispose();
		int empty = image.getRGB(image.getWidth() - 1, image.getHeight() - 1);
		for (int x = image.getWidth() - 1; x >= 0; x--) {
			for (int y = 0; y < image.getHeight(); y++) {
				if (image.getRGB(x, y) != empty) {
					return (x + 1) / scale;
				}
			}
		}
		return 0;
	}

	/** Puts a picture of a part, as it is now, under its caption. */
	private void put(JPanel sheet, String caption, JComponent part, int x, int y, int width) {
		JLabel title = new JLabel(caption);
		title.setBounds(x + 16, y + 12, width + 60, 18);
		sheet.add(title);
		part.setSize(width, part instanceof NodeListPanel ? 270 : part.getPreferredSize().height);
		JLabel picture = new JLabel(new ImageIcon(paint(part, CanvasPalette.current().nodeFill())));
		picture.setBounds(x + 16, y + 36, part.getWidth(), part.getHeight());
		sheet.add(picture);
	}

	private static BufferedImage paint(Component c, Color behind) {
		layOut(c);
		BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(behind);
		g.fillRect(0, 0, c.getWidth(), c.getHeight());
		c.printAll(g);
		g.dispose();
		return image;
	}

	private static void write(BufferedImage image, String name) throws Exception {
		String folder = System.getProperty("unbbayes.test.shots");
		if (folder != null) {
			javax.imageio.ImageIO.write(image, "png", new File(folder, name + ".png"));
		}
	}
}
