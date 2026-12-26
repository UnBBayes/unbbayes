package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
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
		window.getGraphPane().setRefusalHandler((title, message) -> messages.add(title + ": " + message));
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

	private static final String OTHER_STEPS = " wasn't pasted: its table was filled in for other calculation steps than Temp has in this network.";

	/** an ordinary node below Temp, with a chance of yes for each of its steps */
	private Node typedIn(String name, double... yes) throws Exception {
		Node node = add(net, new ProbabilisticNode(), name, "yes", "no");
		link(node, net.getNode("Temp"));
		assertEquals("one for each step", net.getNode("Temp").getStatesSize(), yes.length);
		for (int i = 0; i < yes.length; i++) {
			table(node).setValue(2 * i, (float) yes[i]);
			table(node).setValue(2 * i + 1, (float) (1 - yes[i]));
		}
		window.getGraphPane().update();
		return node;
	}

	private void cut(String... names) {
		copy(names);
		EditMenu.performOnCanvas(Command.CUT, window.getGraphPane());
	}

	private void hot(double yes) {
		table(net.getNode("Hot")).setValue(0, (float) yes);
		table(net.getNode("Hot")).setValue(1, (float) (1 - yes));
		NumericEdit.update(net, "Edit", null);
	}

	private void temp(NumericPart part) {
		NumericEdit.change(net, Collections.singletonMap((ProbabilisticNode) net.getNode("Temp"), part), "Change", null);
	}

	private NumericPart temp() {
		return ((ProbabilisticNode) net.getNode("Temp")).getNumericPart();
	}

	private static NumericPart steps(NumericPart part, int steps, Double... edges) {
		return NumericPart.numeric(part.getType(), part.getDistribution(), Arrays.asList(edges), steps);
	}

	private double yes(String name) throws Exception {
		net.compile();
		return ((ProbabilisticNode) net.getNode(name)).getMarginalAt(0);
	}

	/** Undo and Redo of the paste give the same networks. */
	private void undoAndRedo(String before) {
		String after = all(net);
		window.getGraphPane().undo();
		assertEquals(before, all(net));
		window.getGraphPane().redo();
		assertEquals(after, all(net));
	}

	/** Nothing holds Temp's steps while Hand is cut, so they move. The paste gives them back, or 0.2 would count for other values. */
	@Test
	public void cutAndPasteGiveATypedInTableItsStepsBack() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		hot(0.9);
		String all = all(net);
		assertEquals(0.33, yes("Hand"), 1e-3);
		List<String> steps = states(net.getNode("Temp"));

		cut("Hand");
		assertNotEquals("the steps move", steps, states(net.getNode("Temp")));
		String cut = all(net);
		paste();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals(steps, states(net.getNode("Temp")));
		assertEquals(all, all(net));
		assertEquals(0.33, yes("Hand"), 1e-3);
		undoAndRedo(cut);
		assertEquals(0.33, yes("Hand"), 1e-3);
		window.getGraphPane().undo();
		window.getGraphPane().undo();
		assertEquals("before the cut", all, all(net));
	}

	@Test
	public void theStepsComeBackAlsoAfterAnotherTableChanged() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		List<String> steps = states(net.getNode("Temp"));
		copy("Hand");
		EditMenu.performOnCanvas(Command.DELETE, window.getGraphPane());
		hot(0.9);
		String before = all(net);
		assertNotEquals(steps, states(net.getNode("Temp")));
		paste();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals(steps, states(net.getNode("Temp")));
		assertEquals(0.33, yes("Hand"), 1e-3);
		undoAndRedo(before);
	}

	/** Two tables hang on the same steps, and a calculated node is pasted with them. */
	@Test
	public void severalNodesBelowOneNumber() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		typedIn("Foot", 0.4, 0.3, 0.2, 0.1);
		hot(0.9);
		String all = all(net);
		cut("Hand", "Alarm", "Foot");
		String cut = all(net);
		paste();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals(all, all(net));
		undoAndRedo(cut);
	}

	/** Another number of steps, which moved by themselves: Alarm's 5 was an edge of its own. */
	@Test
	public void anotherNumberOfSteps() throws Exception {
		temp(steps(temp(), 1));
		assertEquals("below and above 5", 2, net.getNode("Temp").getStatesSize());
		typedIn("Hand", 0.1, 0.4);
		String all = all(net);
		cut("Alarm", "Hand");
		assertEquals(1, net.getNode("Temp").getStatesSize());
		String cut = all(net);
		paste();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals(all, all(net));
		undoAndRedo(cut);
	}

	/** Hand's steps can't come back, for the reason that {@code change} makes. It is left out, and Alarm is pasted. */
	private void handIsLeftOut(Runnable change) {
		change.run();
		List<String> steps = states(net.getNode("Temp"));
		paste();
		assertEquals(Arrays.asList("Hand" + OTHER_STEPS), warnings);
		assertNull(net.getNode("Hand_1"));
		assertNull(net.getNode("Hand"));
		assertEquals(steps, states(net.getNode("Temp")));
		assertNotNull(net.getNode("Alarm_1"));
	}

	@Test
	public void leftOutWhenAnotherTypedInTableHoldsTheNewSteps() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		copy("Hand", "Alarm");
		net.removeNode(net.getNode("Hand"));
		hot(0.9);
		Node foot = typedIn("Foot", 0.4, 0.3, 0.2, 0.1);
		handIsLeftOut(() -> { });
		assertEquals(0.4, table(foot).getValue(0), 1e-6);
	}

	@Test
	public void leftOutWhenTheUserChoseAnotherNumberOfSteps() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		copy("Hand", "Alarm");
		net.removeNode(net.getNode("Hand"));
		handIsLeftOut(() -> temp(steps(temp(), 6)));
	}

	@Test
	public void leftOutWhenTheUserChoseAnEdge() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		copy("Hand", "Alarm");
		net.removeNode(net.getNode("Hand"));
		handIsLeftOut(() -> temp(steps(temp(), 4, 7.0)));
	}

	/** Also when the edge from the copy is one that the user has taken away since. */
	@Test
	public void leftOutWhenTheUserTookAnEdgeAway() throws Exception {
		temp(steps(temp(), 4, 7.0));
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		copy("Hand", "Alarm");
		net.removeNode(net.getNode("Hand"));
		handIsLeftOut(() -> temp(steps(temp(), 4)));
	}

	/** A number that has become a node with states, and the other way round. */
	@Test
	public void leftOutWhenTheParentIsAnotherKindOfNode() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		copy("Hand");
		net.removeNode(net.getNode("Hand"));
		net.removeNode(net.getNode("Alarm"));
		hot(0.9);
		NumericPart number = temp();
		temp(null);
		paste();
		assertEquals(Arrays.asList("Hand" + OTHER_STEPS), warnings);

		warnings.clear();
		typedIn("Foot", 0.1, 0.2, 0.3, 0.4);
		copy("Foot");
		net.removeNode(net.getNode("Foot"));
		temp(steps(number, 6));
		paste();
		assertEquals(Arrays.asList("Foot" + OTHER_STEPS), warnings);
		assertEquals(2, net.getNodes().size());
	}

	/** Hand hangs on two numbers. Temp could get its steps back, Load can't: then Temp keeps the steps it has. */
	@Test
	public void aNodeThatIsLeftOutChangesNoSteps() throws Exception {
		number("Load", "case { Hot = yes -> normal(10, 1); else -> normal(0, 1) }", net.getNode("Hot"));
		NumericEdit.update(net, "Build", null);
		Node hand = add(net, new ProbabilisticNode(), "Hand", "yes", "no");
		link(hand, net.getNode("Temp"), net.getNode("Load"));
		window.getGraphPane().update();
		cut("Hand");
		hot(0.9);
		ProbabilisticNode load = (ProbabilisticNode) net.getNode("Load");
		NumericEdit.change(net, Collections.singletonMap(load, steps(load.getNumericPart(), 6)), "Change", null);
		String before = all(net);
		paste();
		assertEquals(Arrays.asList("Hand" + OTHER_STEPS.replace("Temp", "Load")), warnings);
		assertEquals(before, all(net));
	}

	/** Cold compares Temp with 7, which wasn't an edge when Hand was copied. */
	@Test
	public void leftOutWhenACalculatedNodeNeedsAnotherStep() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		copy("Hand", "Alarm");
		net.removeNode(net.getNode("Hand"));
		choice("Cold", "case { Temp < 7 -> on; else -> off }", net.getNode("Temp"));
		window.getGraphPane().update();
		handIsLeftOut(() -> NumericEdit.update(net, "Edit", null));
	}

	/** With the steps from the copy, Fan's standard deviation would be negative in the lowest one. */
	@Test
	public void leftOutWhenAnotherTableCantBeCalculatedWithTheSteps() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		copy("Hand");
		net.removeNode(net.getNode("Hand"));
		hot(0.9);
		number("Fan", "normal(0, Temp + 0.4)", net.getNode("Temp"));
		NumericEdit.update(net, "Edit", null);
		window.getGraphPane().update();
		String before = all(net);
		paste();
		assertEquals(Arrays.asList("Hand wasn't pasted: with the calculation steps of Temp that its table was filled in for, "
				+ "the table of Fan couldn't be calculated."), warnings);
		assertEquals(before, all(net));
	}

	/** A copy isn't linked to another network's Temp, so its table is averaged: over the steps from when it was copied. */
	@Test
	public void anotherNetworkHasNoStepsToFit() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		net.compile();
		double yes = yes("Hand");
		copy("Hand");
		net.removeNode(net.getNode("Hand"));
		temp(steps(temp(), 6));
		ProbabilisticNetwork target = pasteElsewhere();
		assertEquals(1, warnings.size());
		assertTrue(warnings.get(0), warnings.get(0).startsWith("Hand is not linked to Temp"));
		assertEquals(yes, table(target.getNode("Hand")).getValue(0), 1e-5);
	}

	/** A finding stands for a step. It goes away when the steps change, so it never stands for other values. */
	@Test
	public void aFindingOnTheNumberIsRemovedWithItsStep() throws Exception {
		typedIn("Hand", 0.1, 0.2, 0.3, 0.4);
		hot(0.9);
		cut("Hand");
		ProbabilisticNode temp = (ProbabilisticNode) net.getNode("Temp");
		net.compile();
		temp.addFinding(1);
		assertTrue(temp.hasEvidence());
		paste();
		assertFalse(temp.hasEvidence());
	}
}
