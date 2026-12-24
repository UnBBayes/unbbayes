package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.UShape;
import unbbayes.gui.EditMenu.Command;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.clipboard.InternalClipboard;

/**
 * Pasting nodes whose table is calculated from a distribution (issue #3483): a copy keeps its distribution, with the names that
 * its parents have now, or it isn't pasted. The network is Hot (yes, no) → Temp, a number → Alarm (on, off).
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class NumericNodePasteTest {

	private NetworkWindow window;
	private NetworkWindow other;
	private ProbabilisticNetwork net;
	private final List<String> warnings = new ArrayList<String>();

	@Before
	public void build() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				FlatLightLaf.setup();
				net = new ProbabilisticNetwork("Numbers");
				Node hot = add(net, new ProbabilisticNode(), "Hot", "yes", "no");
				table(hot).setValue(0, 0.5f);
				table(hot).setValue(1, 0.5f);
				number("Temp", "case { Hot = yes -> normal(10, 1); else -> normal(0, 1) }", hot);
				choice("Alarm", "case { Temp > 5 -> on; else -> off }", net.getNode("Temp"));
				NumericEdit.update(net, "Build", null);
				window = open(net);
				InternalClipboard.getInstance().putToClipboard(null);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
		if (other != null) {
			EdtTestSupport.disposeAndSettle(other);
		}
	}

	private NetworkWindow open(ProbabilisticNetwork network) {
		NetworkWindow opened = new NetworkWindow(network);
		opened.getGraphPane().update();
		opened.getGraphPane().setPasteWarningHandler(warnings::addAll);
		return opened;
	}

	private static Node add(ProbabilisticNetwork network, Node node, String name, String... states) throws Exception {
		node.setName(name);
		node.setPosition(100 + 150 * network.getNodes().size(), 100); // side by side, so that an arc can be drawn to each
		for (String state : states) {
			node.appendState(state);
		}
		if (node instanceof ProbabilisticNode) {
			((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
		} else if (node instanceof UtilityNode) {
			((UtilityNode) node).getProbabilityFunction().addVariable(node);
		}
		network.addNode(node);
		return node;
	}

	private void number(String name, String text, Node... parents) throws Exception {
		ProbabilisticNode node = (ProbabilisticNode) add(net, new ProbabilisticNode(), name, "a", "b");
		link(node, parents);
		node.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text, NumericType.REAL, types(parents)),
				Collections.<Double>emptyList(), 4));
	}

	private void choice(String name, String text, Node... parents) throws Exception {
		ProbabilisticNode node = (ProbabilisticNode) add(net, new ProbabilisticNode(), name, "on", "off");
		link(node, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, Arrays.asList("on", "off"), types(parents))));
	}

	private void link(Node child, Node... parents) throws Exception {
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, child));
		}
	}

	private static ParentTypes types(Node... parents) {
		Map<String, NumericType> numbers = new LinkedHashMap<String, NumericType>();
		Map<String, List<String>> states = new LinkedHashMap<String, List<String>>();
		for (Node parent : parents) {
			NumericPart part = ((ProbabilisticNode) parent).getNumericPart();
			if (part != null && part.isNumeric()) {
				numbers.put(parent.getName(), part.getType());
			} else {
				states.put(parent.getName(), states(parent));
			}
		}
		return ParentTypes.of(numbers, states);
	}

	private static List<String> states(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	private static PotentialTable table(Node node) {
		return ((ProbabilisticNode) node).getProbabilityFunction();
	}

	private static float[] cells(ProbabilisticNetwork network, String name) {
		PotentialTable table = table(network.getNode(name));
		return Arrays.copyOf(table.getValues(), table.tableSize());
	}

	private static String text(ProbabilisticNetwork network, String name) {
		return ((ProbabilisticNode) network.getNode(name)).getNumericPart().getDistribution().toString();
	}

	/** each node with its states, parents, numeric part and table */
	private static String all(ProbabilisticNetwork network) {
		Map<String, String> all = new TreeMap<String, String>();
		for (Node node : network.getNodes()) {
			Collection<String> parents = new ArrayList<String>();
			for (Node parent : node.getParents()) {
				parents.add(parent.getName());
			}
			all.put(node.getName(), states(node) + " " + parents + (node instanceof ProbabilisticNode
					? " " + (((ProbabilisticNode) node).getNumericPart() == null ? "" : text(network, node.getName()))
							+ Arrays.toString(cells(network, node.getName())) : ""));
		}
		return all.toString();
	}

	private void copy(String... names) {
		GraphPane pane = window.getGraphPane();
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		for (String name : names) {
			pane.getNodeUShape(net.getNode(name)).setState(UShape.STATE_SELECTED, null);
		}
		EditMenu.performOnCanvas(Command.COPY, pane);
	}

	private void paste() {
		EditMenu.performOnCanvas(Command.PASTE, window.getGraphPane());
	}

	private ProbabilisticNetwork pasteElsewhere() {
		ProbabilisticNetwork target = new ProbabilisticNetwork("Other");
		other = open(target);
		EditMenu.performOnCanvas(Command.PASTE, other.getGraphPane());
		return target;
	}

	/** The parents that are copied too have a new name, and the distributions use it. One undo takes all of it back. */
	@Test
	public void copiesKeepTheirDistributionWithTheNewNames() {
		String before = all(net);
		copy("Hot", "Temp", "Alarm");
		paste();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals("case { Hot_1 = yes -> normal(mean: 10, sd: 1); else -> normal(mean: 0, sd: 1) }", text(net, "Temp_1"));
		assertEquals("case { Temp_1 > 5 -> on; else -> off }", text(net, "Alarm_1"));
		assertEquals(states(net.getNode("Temp")), states(net.getNode("Temp_1")));
		assertArrayEquals(cells(net, "Temp"), cells(net, "Temp_1"), 0);
		assertArrayEquals(cells(net, "Alarm"), cells(net, "Alarm_1"), 0);

		String after = all(net);
		window.getGraphPane().undo();
		assertEquals(before, all(net));
		assertFalse("one step", window.getGraphPane().canUndo());
		window.getGraphPane().redo();
		assertEquals(after, all(net));
	}

	/** A parent that wasn't copied but is still here keeps its arc and its name. */
	@Test
	public void aCopyKeepsAParentThatIsStillInTheNetwork() {
		copy("Alarm");
		paste();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals("case { Temp > 5 -> on; else -> off }", text(net, "Alarm_1"));
		assertArrayEquals(cells(net, "Alarm"), cells(net, "Alarm_1"), 0);
	}

	/** Without its parent a number can't be calculated, and then neither can its child. One warning names both, with the reason. */
	@Test
	public void aNodeWithoutItsParentIsLeftOutAndSoIsItsChild() {
		copy("Temp", "Alarm");
		ProbabilisticNetwork target = pasteElsewhere();
		assertEquals(0, target.getNodes().size());
		assertFalse("nothing to undo", other.getGraphPane().canUndo());
		assertEquals(Arrays.asList("Temp wasn't pasted: its distribution uses Hot, which isn't in this network.",
				"Alarm wasn't pasted: its distribution uses Temp, which isn't in this network."), warnings);
	}

	/** The other nodes are pasted. */
	@Test
	public void theOtherNodesArePasted() throws Throwable {
		copy("Hot", "Alarm");
		ProbabilisticNetwork target = pasteElsewhere();
		assertEquals("[Hot]", target.getNodes().toString().replaceAll("[^\\[\\],A-Za-z_]", ""));
		assertEquals(1, warnings.size());
	}

	@Test
	public void aWholeGroupCanGoToAnotherNetwork() {
		copy("Hot", "Temp", "Alarm");
		ProbabilisticNetwork target = pasteElsewhere();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals(all(net), all(target));
	}

	/** What counts is the network when Copy was used: a later rename or another distribution changes nothing in the copy but names. */
	@Test
	public void aCopyHasTheDistributionFromWhenItWasCopied() {
		copy("Temp");
		float[] cells = cells(net, "Temp");
		ProbabilisticNode temp = (ProbabilisticNode) net.getNode("Temp");
		Node hot = net.getNode("Hot");
		hot.setName("Warm");
		hot.setStateAt("so", 0);
		NumericEdit.change(net, Collections.singletonMap(temp, temp.getNumericPart().withDistribution(
				NumericParser.numeric("normal(3, 1)", NumericType.REAL, types(hot)))), "Change", null);
		paste();
		assertEquals("case { Warm = so -> normal(mean: 10, sd: 1); else -> normal(mean: 0, sd: 1) }", text(net, "Temp_1"));
		assertArrayEquals(cells, cells(net, "Temp_1"), 0);
	}

	/** Two parents can swap their names between Copy and Paste. */
	@Test
	public void parentsThatSwapNamesStayThemselves() throws Exception {
		add(net, new ProbabilisticNode(), "Wet", "yes", "no");
		table(net.getNode("Wet")).setValue(0, 1);
		number("Both", "case { Hot = yes -> normal(10, 1); Wet = yes -> normal(5, 1); else -> normal(0, 1) }", net.getNode("Hot"),
				net.getNode("Wet"));
		NumericEdit.update(net, "Build", null);
		window.getGraphPane().update();
		copy("Both");
		Node hot = net.getNode("Hot");
		Node wet = net.getNode("Wet");
		hot.setName("Middle");
		wet.setName("Hot");
		hot.setName("Wet");
		ProbabilisticNode temp = (ProbabilisticNode) net.getNode("Temp"); // it uses Hot too
		temp.setNumericPart(temp.getNumericPart().withDistribution(NumericParser.numeric(
				"case { Wet = yes -> normal(10, 1); else -> normal(0, 1) }", NumericType.REAL, types(hot))));
		ProbabilisticNode both = (ProbabilisticNode) net.getNode("Both");
		both.setNumericPart(both.getNumericPart().withDistribution(NumericParser.numeric(
				"case { Wet = yes -> normal(10, 1); Hot = yes -> normal(5, 1); else -> normal(0, 1) }", NumericType.REAL, types(hot, wet))));
		paste();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals(text(net, "Both"), text(net, "Both_1"));
		assertArrayEquals(cells(net, "Both"), cells(net, "Both_1"), 0);
	}

	/** If a table can't be calculated afterwards, nothing is pasted, and the user reads which one it is. */
	@Test
	public void aPasteThatCannotBeCalculatedIsTakenBack() {
		copy("Alarm");
		net.getNode("Hot").setName("Warm"); // Temp's distribution still says Hot
		String before = all(net);
		paste();
		assertEquals(before, all(net));
		assertFalse("no step", window.getGraphPane().canUndo());
		assertEquals(Arrays.asList("With this change, the table of Temp couldn't be calculated."), warnings);
	}

	@Test
	public void aLongListOfNodesIsCutShort() throws Exception {
		String[] names = new String[10];
		for (int i = 0; i < names.length; i++) {
			names[i] = "N" + i;
			choice(names[i], "case { Temp > 5 -> on; else -> off }", net.getNode("Temp"));
		}
		NumericEdit.update(net, "Build", null);
		window.getGraphPane().update();
		copy(names);
		pasteElsewhere();
		assertEquals(9, warnings.size());
		assertEquals("And 2 more.", warnings.get(8));
	}

	/** A decision or a utility node can't use a number yet, whether the arc is drawn or turned. */
	@Test
	public void anArcFromANumberToADecisionOrAUtilityNodeIsRefused() throws Exception {
		Node decision = add(net, new DecisionNode(), "Act", "do", "wait");
		add(net, new UtilityNode(), "Gain", "value");
		number("Free", "normal(0, 1)");
		Edge below = new Edge(decision, net.getNode("Free"));
		net.addEdge(below);
		NumericEdit.update(net, "Build", null);
		window.getGraphPane().update();
		List<String> messages = new ArrayList<String>();
		window.getGraphPane().setArcRefusalHandler((title, message) -> messages.add(title + ": " + message));
		String before = all(net);
		draw("Temp", "Act");
		draw("Temp", "Gain");
		window.getGraphPane().turnArc(below);
		assertEquals(before, all(net));
		assertFalse(window.getGraphPane().canUndo());
		assertEquals(Arrays.asList("Arc not added: A decision can't use a number yet. Put a node with states between them.",
				"Arc not added: A utility node can't use a number yet. Put a node with states between them.",
				"Arc not inverted: A decision can't use a number yet. Put a node with states between them."), messages);
	}

	/** Releases the mouse over {@code to} with the arc tool, after pressing it on {@code from}. */
	private void draw(String from, String to) {
		GraphPane pane = window.getGraphPane();
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		pane.getNodeUShape(net.getNode(from)).setState(UShape.STATE_SELECTED, null);
		UShape target = pane.getNodeUShape(net.getNode(to));
		pane.setState(unbbayes.draw.UCanvas.STATE_CONNECT_COMP);
		try {
			pane.onDrawConnectLineReleased(null, target.getX() + target.getWidth() / 2, target.getY() + target.getHeight() / 2);
		} finally {
			pane.setState(unbbayes.draw.UCanvas.STATE_NONE);
		}
	}

	/** An ordinary node is pasted as before: without the parent, with its table averaged. */
	@Test
	public void anOrdinaryNodeStillLosesTheParent() throws Exception {
		link(add(net, new ProbabilisticNode(), "Plain", "yes", "no"), net.getNode("Hot"));
		window.getGraphPane().update();
		copy("Plain");
		ProbabilisticNetwork target = pasteElsewhere();
		assertNull(((ProbabilisticNode) target.getNode("Plain")).getNumericPart());
		assertEquals(1, warnings.size());
		assertTrue(warnings.get(0), warnings.get(0).startsWith("Plain is not linked to Hot"));
	}
}
