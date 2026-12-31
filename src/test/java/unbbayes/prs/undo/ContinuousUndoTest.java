package unbbayes.prs.undo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import unbbayes.io.xmlbif.version6.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.NodeGroupSnapshot;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.hybridbn.CNNormalDistribution;
import unbbayes.prs.hybridbn.ContinuousNode;

/** Undo and redo give the old continuous nodes their means, variances and constants back (#4974). */
@RunWith(Parameterized.class)
public class ContinuousUndoTest {

	/** Two discrete parents with 2 and 3 states, one continuous parent, and both kinds. */
	@Parameterized.Parameters(name = "{0}")
	public static List<Object[]> parents() {
		return Arrays.asList(new Object[][] { { "discrete", new String[] { "D", "E" } }, { "continuous", new String[] { "X" } },
				{ "both", new String[] { "D", "E", "X" } } });
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final String[] parentNames;
	private final ProbabilisticNetwork net = new ProbabilisticNetwork("net");
	private final List<Node> parents = new ArrayList<Node>();
	private ContinuousNode child;

	public ContinuousUndoTest(String kind, String[] parentNames) {
		this.parentNames = parentNames;
	}

	@Before
	public void build() throws Exception {
		for (String name : parentNames) {
			Node parent = name.equals("X") ? new ContinuousNode() : new ProbabilisticNode();
			parent.setName(name);
			if (!name.equals("X")) {
				parent.appendState("a");
				parent.appendState("b");
				if (name.equals("E")) {
					parent.appendState("c");
				}
				((ProbabilisticNode) parent).getProbabilityFunction().addVariable(parent);
			}
			net.addNode(parent);
			parents.add(parent);
		}
		child = new ContinuousNode();
		child.setName("Y");
		net.addNode(child);
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, child));
		}
		number(child);
	}

	/** A different number in each place. */
	private static void number(ContinuousNode node) {
		CNNormalDistribution distribution = node.getCnNormalDistribution();
		for (int i = 0; i < distribution.functionSize(); i++) {
			distribution.setMean(7 + i, i);
			distribution.setVariance(3 + i, i);
			for (int j = 0; j < distribution.getConstantListSize(); j++) {
				distribution.setConstantAt(j, 100 + 10 * i + j, i);
			}
		}
	}

	private static String numbers(ContinuousNode node) {
		CNNormalDistribution distribution = node.getCnNormalDistribution();
		StringBuilder numbers = new StringBuilder();
		for (int i = 0; i < distribution.functionSize(); i++) {
			numbers.append(distribution.getMean(i)).append('/').append(distribution.getVariance(i));
			for (int j = 0; j < distribution.getConstantListSize(); j++) {
				numbers.append('/').append(distribution.getConstantAt(j, i));
			}
			numbers.append(' ');
		}
		return numbers.toString();
	}

	/** Deleting or cutting these nodes, then undo and redo twice: the numbers are back, and then as after the delete. */
	private void deleteAndUndo(Node... group) {
		String before = numbers(child);
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Arrays.asList(group), Collections.<Edge>emptyList());
		NodeGroupEdit edit = new NodeGroupEdit(snapshot, net, true, "delete", () -> { });
		snapshot.removeFrom(net);
		String after = net.getNodes().contains(child) ? numbers(child) : null;
		for (int i = 0; i < 2; i++) {
			edit.undo();
			assertEquals(before, numbers(child));
			edit.redo();
			if (after != null) {
				assertEquals(after, numbers(child));
			}
		}
	}

	@Test
	public void deletingTheNode() {
		deleteAndUndo(child);
	}

	@Test
	public void deletingAParent() {
		for (Node parent : new ArrayList<Node>(parents)) {
			deleteAndUndo(parent);
		}
	}

	@Test
	public void deletingAll() {
		List<Node> all = new ArrayList<Node>(parents);
		all.add(child);
		deleteAndUndo(all.toArray(new Node[0]));
	}

	@Test
	public void anArcIntoIt() throws Exception {
		ContinuousNode other = new ContinuousNode();
		other.setName("Z");
		net.addNode(other);
		String before = numbers(child);
		NodeGroupSnapshot.TableState childBefore = NodeGroupSnapshot.captureTables(Collections.singletonList(child));
		Edge edge = new Edge(other, child);
		net.addEdge(edge);
		String after = numbers(child);
		assertNotEquals(before, after);
		NodeGroupEdit edit = new NodeGroupEdit(
				NodeGroupSnapshot.capture(net, Collections.<Node>emptyList(), Collections.singletonList(edge)), net, false, "arc",
				() -> { }, childBefore);
		for (int i = 0; i < 2; i++) {
			edit.undo();
			assertEquals(before, numbers(child));
			edit.redo();
			assertEquals(after, numbers(child));
		}
	}

	@Test
	public void aStateMoreOrLessInADiscreteParent() {
		Node parent = net.getNode("E");
		if (parent == null) {
			return; // no discrete parent here
		}
		for (boolean isMore : new boolean[] { true, false }) {
			String before = numbers(child);
			NodeEdit.State state = NodeEdit.capture(net, parent);
			if (isMore) {
				parent.appendState("d");
			} else {
				parent.removeLastState();
			}
			child.getCnNormalDistribution().refreshParents(); // as the editor does
			String after = numbers(child);
			NodeEdit edit = NodeEdit.between(state, "state", null, () -> { });
			for (int i = 0; i < 2; i++) {
				edit.undo();
				assertEquals(before, numbers(child));
				edit.redo();
				assertEquals(after, numbers(child));
			}
			edit.undo();
		}
	}

	/** A typed number is no step yet, so undoing and redoing another edit of a node leaves it. */
	@Test
	public void anotherEditOfAParentLeavesTypedNumbers() {
		Node parent = parents.get(0);
		NodeEdit.State state = NodeEdit.capture(net, parent);
		parent.setDescription("changed");
		NodeEdit edit = NodeEdit.between(state, "description", null, () -> { });
		child.getCnNormalDistribution().setMean(42, 0);
		String typed = numbers(child);
		edit.undo();
		assertEquals(typed, numbers(child));
		edit.redo();
		assertEquals(typed, numbers(child));
	}

	/** Nor does removing a node that was added, and adding it again. */
	@Test
	public void anAddedNodeKeepsTypedNumbers() {
		ContinuousNode added = new ContinuousNode();
		added.setName("Z");
		net.addNode(added);
		NodeGroupEdit edit = new NodeGroupEdit(
				NodeGroupSnapshot.capture(net, Collections.<Node>singletonList(added), Collections.<Edge>emptyList()), net, false,
				"add", () -> { });
		added.getCnNormalDistribution().setMean(42, 0);
		String typed = numbers(added);
		edit.undo();
		edit.redo();
		assertEquals(typed, numbers(added));
	}

	/** Numbers typed after an arc was turned, or after its Undo, come back with Redo and with the next Undo. */
	@Test
	public void aTurnedArcKeepsTypedNumbers() throws Exception {
		ContinuousNode from = new ContinuousNode();
		from.setName("A");
		net.addNode(from);
		ContinuousNode to = new ContinuousNode();
		to.setName("B");
		net.addNode(to);
		Edge edge = new Edge(from, to);
		net.addEdge(edge);
		ArcTurnEdit edit = ArcTurnEdit.turn(net, edge, "turn", null);
		from.getCnNormalDistribution().setMean(100, 0);
		String turned = numbers(from);
		edit.undo();
		to.getCnNormalDistribution().setMean(200, 0);
		String back = numbers(to);
		edit.redo();
		assertEquals(turned, numbers(from));
		edit.undo();
		assertEquals(back, numbers(to));
	}

	/** The same for an arc that was drawn: what was typed while it was undone comes back with the next Undo. */
	@Test
	public void anArcDrawnAgainKeepsTypedNumbers() throws Exception {
		ContinuousNode other = new ContinuousNode();
		other.setName("Z");
		net.addNode(other);
		NodeGroupSnapshot.TableState childBefore = NodeGroupSnapshot.captureTables(Collections.singletonList(child));
		Edge edge = new Edge(other, child);
		net.addEdge(edge);
		NodeGroupEdit edit = new NodeGroupEdit(
				NodeGroupSnapshot.capture(net, Collections.<Node>emptyList(), Collections.singletonList(edge)), net, false, "arc",
				() -> { }, childBefore);
		edit.undo();
		child.getCnNormalDistribution().setMean(42, 0);
		String typed = numbers(child);
		edit.redo();
		edit.undo();
		assertEquals(typed, numbers(child));
	}

	/** Deleting a node that has nothing to do with them, or a child, or drawing an arc out of them, keeps their numbers. */
	@Test
	public void changesElsewhereKeepTheNumbers() throws Exception {
		ContinuousNode parent = new ContinuousNode();
		parent.setName("A");
		net.addNode(parent);
		parent.getCnNormalDistribution().setMean(7, 0);
		ContinuousNode kid = new ContinuousNode();
		kid.setName("B");
		net.addNode(kid);
		String typed = numbers(parent);
		String ofChild = numbers(child);
		Edge edge = new Edge(parent, kid);
		net.addEdge(edge);
		assertEquals(typed, numbers(parent));
		net.removeEdge(edge);
		net.addEdge(edge);
		net.removeNode(kid);
		assertEquals(typed, numbers(parent));
		assertEquals(ofChild, numbers(child));
	}

	/** A rename changes the order of the parents' names: each number stays with its states, and each constant with its parent. */
	@Test
	public void aRenamedParent() throws Exception {
		for (Node renamed : parents) {
			String name = renamed.getName();
			renamed.setName("Z" + name);
			number(child);
			List<String> before = byState();
			NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.<Node>singletonList(child),
					Collections.<Edge>emptyList());
			NodeGroupEdit edit = new NodeGroupEdit(snapshot, net, true, "delete", () -> { });
			snapshot.removeFrom(net);
			edit.undo();
			assertEquals("renamed " + name, before, byState());
		}
	}

	/** Each combination of parent states, told by the parents themselves, with its numbers. */
	private List<String> byState() {
		CNNormalDistribution distribution = child.getCnNormalDistribution();
		List<String> all = new ArrayList<String>();
		for (int i = 0; i < distribution.functionSize(); i++) {
			int rest = i;
			List<String> where = new ArrayList<String>();
			for (Node parent : distribution.getDiscreteParentList()) {
				where.add(System.identityHashCode(parent) + "=" + rest % parent.getStatesSize());
				rest /= parent.getStatesSize();
			}
			Collections.sort(where);
			List<String> constants = new ArrayList<String>();
			for (int j = 0; j < distribution.getConstantListSize(); j++) {
				constants.add(System.identityHashCode(distribution.getContinuousParentList().get(j)) + ":" + distribution.getConstantAt(j, i));
			}
			Collections.sort(constants);
			all.add(where + " " + distribution.getMean(i) + " " + distribution.getVariance(i) + " " + constants);
		}
		Collections.sort(all);
		return all;
	}

	@Test
	public void savedAndOpenedAgainAfterUndo() throws Exception {
		String before = numbers(child);
		NodeGroupSnapshot snapshot = NodeGroupSnapshot.capture(net, Collections.<Node>singletonList(child),
				Collections.<Edge>emptyList());
		NodeGroupEdit edit = new NodeGroupEdit(snapshot, net, true, "delete", () -> { });
		snapshot.removeFrom(net);
		edit.undo();
		File file = folder.newFile("net.xml");
		try (FileWriter out = new FileWriter(file)) {
			XMLBIFIO.saveXML(out, net);
		}
		ProbabilisticNetwork loaded = new ProbabilisticNetwork("loaded");
		XMLBIFIO.loadXML(file, loaded);
		assertEquals(before, numbers((ContinuousNode) loaded.getNode("Y")));
	}
}
