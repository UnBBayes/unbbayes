package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.UShape;
import unbbayes.gui.EditMenu.Command;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.clipboard.InternalClipboard;

/**
 * Copy, cut, paste and delete on the canvas, checked on the network they leave and not only on its node count
 * (issue #1396, CORE-20): which edges survive, and the parents and probability tables of the nodes involved.
 *
 * <p>The network is {@code ChestClinic2.net}: Asia → Tuberculosis, Smoker → LungCancer, Smoker → Bronchitis,
 * Tuberculosis and LungCancer → TuberculosisOrCancer, TuberculosisOrCancer → Xray, and Bronchitis and
 * TuberculosisOrCancer → Dyspnoea; every node has three states and Smoker's prior is uniform. The expected
 * tables are worked out by hand from the file (see each test), not read back from the code under test.</p>
 *
 * <p>The rule every test relies on, from {@code ProbabilisticNode} when a parent goes away: the child's table
 * becomes the plain average of its rows over the removed parent's states.</p>
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class EditNetworkIntegrityTest {

	private static final float EPS = 1e-5f;

	private NetworkWindow window;
	private ProbabilisticNetwork net;

	@BeforeClass
	public static void useFlatLaf() {
		FlatLightLaf.setup();
	}

	@Before
	public void loadNetwork() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
				net = (ProbabilisticNetwork) new NetIO().load(input);
				window = new NetworkWindow(net);
				window.getGraphPane().update();
				InternalClipboard.getInstance().putToClipboard(null);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void closeWindow() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
	}

	// ---------------------------------------------------------------------------------------------------------
	// helpers

	/** What a network is, for comparison: per node name, its states, parents and table. */
	private static final class Snapshot {
		final Map<String, String> states = new TreeMap<String, String>();
		final Map<String, List<String>> parents = new TreeMap<String, List<String>>();
		final Map<String, float[]> cpts = new TreeMap<String, float[]>();
		int edges;
	}

	private static Snapshot snapshot(ProbabilisticNetwork net) {
		Snapshot s = new Snapshot();
		s.edges = net.getEdges().size();
		for (Node n : net.getNodes()) {
			StringBuilder st = new StringBuilder();
			for (int i = 0; i < n.getStatesSize(); i++) {
				st.append(n.getStateAt(i)).append('|');
			}
			s.states.put(n.getName(), st.toString());
			s.parents.put(n.getName(), parentNames(n));
			s.cpts.put(n.getName(), cpt(n));
		}
		return s;
	}

	private static void assertSameNetwork(String message, Snapshot expected, Snapshot actual) {
		assertEquals(message + ": nodes", expected.states.keySet(), actual.states.keySet());
		assertEquals(message + ": edges", expected.edges, actual.edges);
		for (String name : expected.states.keySet()) {
			assertEquals(message + ": states of " + name, expected.states.get(name), actual.states.get(name));
			assertEquals(message + ": parents of " + name, expected.parents.get(name), actual.parents.get(name));
			assertCells(message + ": table of " + name, expected.cpts.get(name), actual.cpts.get(name));
		}
	}

	private static List<String> parentNames(Node node) {
		List<String> names = new ArrayList<String>();
		for (INode parent : node.getParentNodes()) {
			names.add(parent.getName());
		}
		Collections.sort(names);
		return names;
	}

	private static float[] cpt(Node node) {
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		float[] cells = new float[table.tableSize()];
		for (int i = 0; i < cells.length; i++) {
			cells[i] = table.getValue(i);
		}
		return cells;
	}

	private static void assertCells(String message, float[] expected, float[] actual) {
		assertEquals(message + " (size)", expected.length, actual.length);
		for (int i = 0; i < expected.length; i++) {
			assertEquals(message + " cell " + i, expected[i], actual[i], EPS);
		}
	}

	/** Every row of the table (each combination of the parents' states) adds up to 1. */
	private static void assertRowsSumToOne(Node node) {
		float[] cells = cpt(node);
		int states = node.getStatesSize();
		for (int row = 0; row < cells.length / states; row++) {
			float sum = 0;
			for (int s = 0; s < states; s++) {
				sum += cells[row * states + s];
			}
			assertEquals(node.getName() + " row " + row, 1.0f, sum, 1e-4f);
		}
	}

	private Node node(String name) {
		Node n = net.getNode(name);
		assertTrue("no node " + name + " in " + net.getNodes(), n != null);
		return n;
	}

	private void select(String... names) {
		for (String name : names) {
			window.getGraphPane().getNodeUShape(node(name)).setState(UShape.STATE_SELECTED, null);
		}
	}

	private void deselect(String... names) {
		for (String name : names) {
			window.getGraphPane().getNodeUShape(node(name)).setState(UShape.STATE_NONE, null);
		}
	}

	private void run(Command command) {
		EditMenu.performOnCanvas(command, window.getGraphPane());
	}

	// ---------------------------------------------------------------------------------------------------------
	// copy and paste

	/**
	 * Copying Smoker, LungCancer and Bronchitis (a parent and two children) pastes three nodes whose edges are the
	 * ones between them: both children point at the pasted Smoker, nothing points at or from the originals, and the
	 * tables are the originals' cell by cell. The originals do not change.
	 */
	@Test
	public void copyingAConnectedGroupKeepsItsInternalEdgesAndTables() {
		Snapshot before = snapshot(net);
		select("Smoker", "LungCancer", "Bronchitis");
		run(Command.COPY);
		run(Command.PASTE);

		assertEquals(11, net.getNodeCount());
		assertEquals("8 edges + the 2 inside the copied group", 10, net.getEdges().size());
		assertEquals(Collections.<String>emptyList(), parentNames(node("Smoker_1")));
		assertEquals(Arrays.asList("Smoker_1"), parentNames(node("LungCancer_1")));
		assertEquals(Arrays.asList("Smoker_1"), parentNames(node("Bronchitis_1")));
		assertCells("Smoker_1", before.cpts.get("Smoker"), cpt(node("Smoker_1")));
		assertCells("LungCancer_1", before.cpts.get("LungCancer"), cpt(node("LungCancer_1")));
		assertCells("Bronchitis_1", before.cpts.get("Bronchitis"), cpt(node("Bronchitis_1")));
		assertEquals(before.states.get("LungCancer"), snapshot(net).states.get("LungCancer_1"));

		// the originals are untouched, and no pasted node is connected to them
		Snapshot after = snapshot(net);
		for (String name : before.states.keySet()) {
			assertEquals("parents of the original " + name, before.parents.get(name), after.parents.get(name));
			assertCells("table of the original " + name, before.cpts.get(name), after.cpts.get(name));
		}
		for (String copy : new String[] { "Smoker_1", "LungCancer_1", "Bronchitis_1" }) {
			for (INode child : node(copy).getChildNodes()) {
				assertTrue(copy + " has a child outside the copy: " + child, child.getName().endsWith("_1"));
			}
		}
	}

	/**
	 * Copying a node alone keeps its link to a parent that is still in the network (GraphPane: "not copied, but still
	 * here: keep the link"): the pasted LungCancer has Smoker as a parent, so one edge is added, and its table is the
	 * original's cell by cell. The original keeps Smoker and its table.
	 */
	@Test
	public void copyingANodeKeepsItsLinkToAParentThatIsStillThere() {
		Snapshot before = snapshot(net);
		select("LungCancer");
		run(Command.COPY);
		run(Command.PASTE);

		assertEquals(9, net.getNodeCount());
		assertEquals("one edge added: Smoker -> LungCancer_1", 9, net.getEdges().size());
		assertEquals(Arrays.asList("Smoker"), parentNames(node("LungCancer_1")));
		assertCells("LungCancer_1", before.cpts.get("LungCancer"), cpt(node("LungCancer_1")));
		assertEquals(Arrays.asList("Smoker"), parentNames(node("LungCancer")));
		assertCells("original LungCancer", before.cpts.get("LungCancer"), cpt(node("LungCancer")));
	}

	/**
	 * Copy LungCancer, delete its parent Smoker, then paste: the parent is gone, so the pasted node has none and the
	 * paste warns about it (the handler gets one message naming both nodes). Its table is the average of the three rows
	 * of {@code P(LungCancer | Smoker)}: {@code (0.99+0.95+0.8)/3, (0.005+0.04+0.1)/3, (0.005+0.01+0.1)/3}.
	 */
	@Test
	public void pastingAfterTheParentWasDeletedDropsTheLinkAveragesTheTableAndWarns() {
		final List<String> warnings = new ArrayList<String>();
		window.getGraphPane().setPasteWarningHandler(new java.util.function.Consumer<List<String>>() {
			public void accept(List<String> messages) {
				warnings.addAll(messages);
			}
		});
		select("LungCancer");
		run(Command.COPY);
		deselect("LungCancer");
		select("Smoker");
		run(Command.DELETE);
		run(Command.PASTE);

		assertEquals(Collections.<String>emptyList(), parentNames(node("LungCancer_1")));
		assertCells("LungCancer_1", new float[] { 2.74f / 3, 0.145f / 3, 0.115f / 3 }, cpt(node("LungCancer_1")));
		assertRowsSumToOne(node("LungCancer_1"));
		assertEquals(warnings.toString(), 1, warnings.size());
		assertTrue(warnings.get(0), warnings.get(0).contains("LungCancer_1") && warnings.get(0).contains("Smoker"));
	}

	/** Pasting twice makes two independent copies: {@code _1} and {@code _2}, each with its own edges. */
	@Test
	public void pastingTwiceMakesTwoIndependentCopies() {
		select("Asia", "Tuberculosis");
		run(Command.COPY);
		run(Command.PASTE);
		run(Command.PASTE);

		assertEquals(12, net.getNodeCount());
		assertEquals("8 edges + one Asia -> Tuberculosis per copy", 10, net.getEdges().size());
		assertEquals(Arrays.asList("Asia_1"), parentNames(node("Tuberculosis_1")));
		assertEquals(Arrays.asList("Asia_2"), parentNames(node("Tuberculosis_2")));
		assertEquals(Collections.<String>emptyList(), parentNames(node("Asia_1")));
		assertEquals(Collections.<String>emptyList(), parentNames(node("Asia_2")));
		assertCells("Tuberculosis_2", cpt(node("Tuberculosis")), cpt(node("Tuberculosis_2")));
	}

	// ---------------------------------------------------------------------------------------------------------
	// cut

	/**
	 * Cutting Asia and Tuberculosis removes them and the edges at them. The node left behind, TuberculosisOrCancer,
	 * loses its parent Tuberculosis, and its table becomes the average over Tuberculosis's three states: with
	 * LungCancer as the only parent each row of its original table block averaged, whose first cell is
	 * {@code (1+0+0)/3}.
	 */
	@Test
	public void cuttingNodesRemovesThemAndRewritesTheTableOfTheNodeLeftBehind() {
		select("Asia", "Tuberculosis");
		run(Command.CUT);

		assertEquals(6, net.getNodeCount());
		assertEquals(6, net.getEdges().size());
		assertTrue(net.getNode("Asia") == null && net.getNode("Tuberculosis") == null);
		Node left = node("TuberculosisOrCancer");
		assertEquals(Arrays.asList("LungCancer"), parentNames(left));
		assertEquals(9, cpt(left).length);
		assertEquals(1.0f / 3, cpt(left)[0], EPS);
		assertRowsSumToOne(left);
	}

	/**
	 * Cut, then paste in the same network, brings the two nodes back with their states, their edge to each other and
	 * their tables, as the originals had them. It does <em>not</em> bring back the edge to the node that was left
	 * behind (Tuberculosis → TuberculosisOrCancer) nor that node's old table: the clipboard holds only the cut group.
	 * This pins today's behaviour; undo is what restores the whole network (next test).
	 */
	@Test
	public void cutThenPasteRestoresTheCutGroupButNotItsLinksToTheNodesLeftBehind() {
		Snapshot before = snapshot(net);
		select("Asia", "Tuberculosis");
		run(Command.CUT);
		run(Command.PASTE);

		assertEquals(8, net.getNodeCount());
		Snapshot after = snapshot(net);
		for (String name : new String[] { "Asia", "Tuberculosis" }) {
			assertEquals("states of " + name, before.states.get(name), after.states.get(name));
			assertEquals("parents of " + name, before.parents.get(name), after.parents.get(name));
			assertCells("table of " + name, before.cpts.get(name), after.cpts.get(name));
		}
		assertEquals("the edge Asia -> Tuberculosis is back", Arrays.asList("Asia"), parentNames(node("Tuberculosis")));
		assertEquals("7 of the 8 original edges", 7, net.getEdges().size());
		assertEquals("the link to the node left behind is not restored", Arrays.asList("LungCancer"),
				parentNames(node("TuberculosisOrCancer")));
		for (String untouched : new String[] { "Xray", "Bronchitis", "Dyspnoea", "Smoker", "LungCancer" }) {
			assertEquals("parents of " + untouched, before.parents.get(untouched), after.parents.get(untouched));
			assertCells("table of " + untouched, before.cpts.get(untouched), after.cpts.get(untouched));
		}
	}

	/** Undo after a cut gives back the original network: structure, states and every table. */
	@Test
	public void undoAfterACutRestoresTheWholeNetwork() {
		Snapshot before = snapshot(net);
		select("Asia", "Tuberculosis");
		run(Command.CUT);
		run(Command.UNDO);

		assertSameNetwork("after cut and undo", before, snapshot(net));
	}

	// ---------------------------------------------------------------------------------------------------------
	// delete

	/**
	 * Deleting Smoker, the parent of LungCancer and Bronchitis: both lose their parent and keep their states, and
	 * each table becomes the average of its three rows. Bronchitis: {@code (0.6+0.2+0.1)/3, (0.4+0.7+0.3)/3,
	 * (0.0+0.1+0.6)/3}; LungCancer: {@code (0.99+0.95+0.8)/3, (0.005+0.04+0.1)/3, (0.005+0.01+0.1)/3}. The other
	 * nodes keep their parents and tables.
	 */
	@Test
	public void deletingAParentLeavesItsChildrenWithAveragedTables() {
		Snapshot before = snapshot(net);
		select("Smoker");
		run(Command.DELETE);

		assertEquals(7, net.getNodeCount());
		assertEquals("the two edges out of Smoker are gone", 6, net.getEdges().size());
		assertEquals(Collections.<String>emptyList(), parentNames(node("Bronchitis")));
		assertEquals(Collections.<String>emptyList(), parentNames(node("LungCancer")));
		assertCells("Bronchitis", new float[] { 0.3f, 1.4f / 3, 0.7f / 3 }, cpt(node("Bronchitis")));
		assertCells("LungCancer", new float[] { 2.74f / 3, 0.145f / 3, 0.115f / 3 }, cpt(node("LungCancer")));
		assertRowsSumToOne(node("Bronchitis"));
		assertRowsSumToOne(node("LungCancer"));
		assertEquals(before.states.get("Bronchitis"), snapshot(net).states.get("Bronchitis"));
		Snapshot after = snapshot(net);
		for (String name : new String[] { "Xray", "Dyspnoea", "Asia", "Tuberculosis", "TuberculosisOrCancer" }) {
			assertEquals("parents of " + name, before.parents.get(name), after.parents.get(name));
			assertCells("table of " + name, before.cpts.get(name), after.cpts.get(name));
		}
	}

	/**
	 * Deleting a node in the middle (Bronchitis: parent Smoker, child Dyspnoea): Dyspnoea keeps its other parent and
	 * its table loses the Bronchitis dimension (27 cells to 9, each row the average of the three Bronchitis blocks),
	 * and Smoker, the deleted node's parent, keeps its other child.
	 */
	@Test
	public void deletingAMiddleNodeKeepsTheOtherLinksAndShrinksTheChildsTable() {
		select("Bronchitis");
		run(Command.DELETE);

		assertEquals(7, net.getNodeCount());
		assertEquals(Arrays.asList("TuberculosisOrCancer"), parentNames(node("Dyspnoea")));
		assertEquals(9, cpt(node("Dyspnoea")).length);
		assertRowsSumToOne(node("Dyspnoea"));
		// first row of the original, for TuberculosisOrCancer = its first state, averaged over Bronchitis:
		// (0.9 + 0.2 + 0.1) / 3 for Dyspnoea = no
		assertEquals(1.2f / 3, cpt(node("Dyspnoea"))[0], EPS);
		assertEquals(Arrays.asList("LungCancer"), childNames(node("Smoker")));
	}

	/** Deleting a leaf changes nothing else: every other node keeps its parents and its table. */
	@Test
	public void deletingALeafChangesNothingElse() {
		Snapshot before = snapshot(net);
		select("Xray");
		run(Command.DELETE);

		Snapshot after = snapshot(net);
		assertEquals(7, net.getNodeCount());
		assertEquals(7, net.getEdges().size());
		for (String name : after.states.keySet()) {
			assertEquals("parents of " + name, before.parents.get(name), after.parents.get(name));
			assertCells("table of " + name, before.cpts.get(name), after.cpts.get(name));
		}
	}

	/** Undo after a delete gives back the original network: structure, states and every table. */
	@Test
	public void undoAfterADeleteRestoresTheWholeNetwork() {
		Snapshot before = snapshot(net);
		select("Smoker");
		run(Command.DELETE);
		run(Command.UNDO);

		assertSameNetwork("after delete and undo", before, snapshot(net));
	}

	private static List<String> childNames(Node node) {
		List<String> names = new ArrayList<String>();
		for (INode child : node.getChildNodes()) {
			names.add(child.getName());
		}
		Collections.sort(names);
		return names;
	}

	// ---------------------------------------------------------------------------------------------------------
	// turning an arc (issue #3483)

	/** Undo right after turning an arc turns it back, with the numbers of both tables. */
	@Test
	public void turningAnArcIsOneUndoStep() throws Throwable {
		Snapshot before = snapshot(net);
		Edge edge = arc("Smoker", "LungCancer");
		window.getGraphPane().turnArc(edge);
		assertEquals("LungCancer", edge.getOriginNode().getName());
		assertRowsSumToOne(net.getNode("Smoker"));
		assertRowsSumToOne(net.getNode("LungCancer"));
		Snapshot turned = snapshot(net);
		assertEquals("Invert Edge", window.getGraphPane().getUndoManager().getUndoPresentationName().replace("Undo ", ""));

		window.getGraphPane().undo();
		assertSameNetwork("undo", before, snapshot(net));
		assertTrue("and nothing else to undo", !window.getGraphPane().canUndo());
		window.getGraphPane().redo();
		assertSameNetwork("redo", turned, snapshot(net));
	}

	/** Smoker leads to Dyspnoea through both of its children, so an arc between them can't be turned. */
	@Test
	public void anArcThatWouldMakeACycleStaysAndSaysWhy() throws Throwable {
		Edge direct = new Edge(net.getNode("Smoker"), net.getNode("Dyspnoea"));
		net.addEdge(direct);
		Snapshot before = snapshot(net);
		List<String> messages = new ArrayList<String>();
		window.getGraphPane().setRefusalHandler((title, message) -> messages.add(title + ": " + message));
		window.getGraphPane().turnArc(direct);
		assertSameNetwork("refused", before, snapshot(net));
		assertTrue("a refused turn leaves no step", !window.getGraphPane().canUndo());
		assertEquals(1, messages.size());
		assertTrue(messages.get(0), messages.get(0).startsWith("Arc not inverted: The arc from Smoker to Dyspnoea can't be inverted:"));
	}

	/** The table of a compiled network must stay the one that was compiled. */
	@Test
	public void anArcStaysWhileTheNetworkIsCompiled() throws Throwable {
		assertTrue(window.getGraphPane().isArcTurnEnabled());
		assertTrue(window.getNetworkController().compileNetwork());
		window.changeToPNCompilationPane();
		assertTrue(!window.getGraphPane().isArcTurnEnabled());
		Snapshot before = snapshot(net);
		window.getGraphPane().turnArc(arc("Smoker", "LungCancer"));
		assertSameNetwork("compiled", before, snapshot(net));
	}

	/** An arc that makes a cycle, a second arc and a click without dragging add nothing: no arc, no line and no undo step. */
	@Test
	public void aDrawnArcThatCannotStayIsRefusedAndSaysWhy() throws Throwable {
		Snapshot before = snapshot(net);
		int lines = lines();
		List<String> messages = new ArrayList<String>();
		window.getGraphPane().setRefusalHandler((title, message) -> messages.add(title + ": " + message));
		draw("Dyspnoea", "Smoker");
		draw("Smoker", "LungCancer");
		draw("LungCancer", "Smoker");
		draw("Smoker", "Smoker");
		assertSameNetwork("refused", before, snapshot(net));
		assertEquals(lines, lines());
		assertTrue("no step", !window.getGraphPane().canUndo());
		assertEquals(Arrays.asList("Arc not added: An arc from Dyspnoea to Smoker would make a cycle: Smoker already leads to Dyspnoea.",
				"Arc not added: There is already an arc from Smoker to LungCancer.",
				"Arc not added: There is already an arc from Smoker to LungCancer. To turn it around, right-click it and choose Invert Edge."),
				messages);

		draw("Smoker", "Dyspnoea");
		assertEquals("no cycle, so it is drawn", before.edges + 1, net.getEdges().size());
		assertEquals(lines + 1, lines());
		assertEquals(3, messages.size());
	}

	/** What the Core 5.0 window says in the Undo step and about an arc that is there already: arc, not edge (#2986). */
	@Test
	public void theNewWindowSaysArcInTheUndoStepAndTheRefusal() throws Throwable {
		List<String> messages = new ArrayList<String>();
		window.getGraphPane().setRefusalHandler((title, message) -> messages.add(title + ": " + message));
		String style = System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			draw("LungCancer", "Smoker");
			window.getGraphPane().turnArc(arc("Smoker", "LungCancer"));
		} finally {
			if (style == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, style);
			}
		}
		assertEquals(Arrays.asList("Arc not added: There is already an arc from Smoker to LungCancer."
				+ " To turn it around, right-click it and choose Invert arc."), messages);
		assertEquals("Invert arc", window.getGraphPane().getUndoManager().getUndoPresentationName().replace("Undo ", ""));
	}

	/** A file can have a cycle already. The user can still draw, invert and delete arcs in it. */
	@Test
	public void aNetworkThatHasACycleCanBeRepaired() throws Throwable {
		Edge back = new Edge(net.getNode("Dyspnoea"), net.getNode("Smoker"));
		net.addEdge(back);
		window.getGraphPane().update();
		assertTrue(net.hasCycle());
		draw("Asia", "Xray");
		assertEquals(10, net.getEdges().size());
		window.getGraphPane().turnArc(back);
		assertTrue("inverted", !net.hasCycle());
		window.getGraphPane().undo();
		assertTrue(net.hasCycle());
		assertTrue("Compile still reports it", !compiles());
		net.removeEdge(back);
		assertTrue("deleted", !net.hasCycle());
	}

	private boolean compiles() {
		try {
			new unbbayes.prs.bn.JunctionTreeAlgorithm(net).run();
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	private int lines() {
		int count = 0;
		for (java.awt.Component component : window.getGraphPane().getComponents()) {
			count += component instanceof unbbayes.draw.UShapeLine ? 1 : 0;
		}
		return count;
	}

	/** Releases the mouse over {@code to} with the arc tool, after pressing it on {@code from}. */
	private void draw(String from, String to) {
		GraphPane pane = window.getGraphPane();
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		select(from);
		UShape target = pane.getNodeUShape(node(to));
		pane.setState(unbbayes.draw.UCanvas.STATE_CONNECT_COMP);
		try {
			pane.onDrawConnectLineReleased(null, target.getX() + target.getWidth() / 2, target.getY() + target.getHeight() / 2);
		} finally {
			pane.setState(unbbayes.draw.UCanvas.STATE_NONE);
		}
	}

	private Edge arc(String from, String to) {
		for (Edge edge : net.getEdges()) {
			if (edge.getOriginNode().getName().equals(from) && edge.getDestinationNode().getName().equals(to)) {
				return edge;
			}
		}
		throw new AssertionError("no arc from " + from + " to " + to);
	}
}
