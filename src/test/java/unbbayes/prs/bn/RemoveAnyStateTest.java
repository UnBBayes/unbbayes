package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.undo.NodeEdit;

/** Removing a state that isn't the last one (#2986): the other states keep their numbers. */
public class RemoveAnyStateTest {

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void set(ProbabilisticNode node, float... values) {
		PotentialTable table = node.getProbabilityFunction();
		assertEquals(values.length, table.tableSize());
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	private static void assertValues(ProbabilisticNode node, float... values) {
		PotentialTable table = node.getProbabilityFunction();
		assertEquals(values.length, table.tableSize());
		for (int i = 0; i < values.length; i++) {
			assertEquals("cell " + i, values[i], table.getValue(i), 0f);
		}
	}

	@Test
	public void theOtherStatesKeepTheirNumbersHereAndInTheChildren() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode other = node(net, "Other", "a", "b");
		ProbabilisticNode parent = node(net, "Parent", "low", "middle", "high");
		ProbabilisticNode child = node(net, "Child", "yes", "no");
		net.addEdge(new Edge(other, child));
		net.addEdge(new Edge(parent, child));
		set(parent, 0.2f, 0.3f, 0.5f);
		// the child's own state runs fastest, then Other, then Parent
		set(child, 0.01f, 0.99f, 0.02f, 0.98f, 0.11f, 0.89f, 0.12f, 0.88f, 0.21f, 0.79f, 0.22f, 0.78f);

		parent.removeState(1);

		assertEquals("high", parent.getStateAt(1));
		assertValues(parent, 0.2f, 0.5f);
		assertValues(child, 0.01f, 0.99f, 0.02f, 0.98f, 0.21f, 0.79f, 0.22f, 0.78f);

		child.removeState(0);
		assertValues(child, 0.99f, 0.98f, 0.79f, 0.78f);
	}

	@Test
	public void theOnlyStateStays() {
		ProbabilisticNode node = node(new ProbabilisticNetwork("net"), "One", "only");
		node.removeState(0);
		assertEquals(1, node.getStatesSize());
	}

	@Test
	public void aFindingStaysWithItsStateAndGoesWithIt() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode node = node(net, "S", "yes", "no", "maybe");
		node.initMarginalList();

		node.addFinding(1);
		node.removeState(0);
		assertEquals("no", node.getStateAt(node.getEvidence()));
		assertEquals(1f, node.getMarginalAt(0), 0f);

		node.removeState(0); // the observed one
		assertEquals(-1, node.getEvidence());

		node.appendState("other");
		node.addFinding(1, true);
		node.removeLastState(); // the toolbar's −
		assertEquals(-1, node.getEvidence());
	}

	@Test
	public void undoOfARemovalKeepsTheFindingOnItsState() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode node = node(net, "S", "yes", "no", "maybe");
		node.initMarginalList();
		node.addFinding(2);
		NodeEdit.State before = NodeEdit.capture(net, node);
		node.removeState(0);
		NodeEdit edit = NodeEdit.between(before, "Remove state", null, () -> { });
		assertEquals("maybe", node.getStateAt(node.getEvidence()));
		edit.undo();
		assertEquals("maybe", node.getStateAt(node.getEvidence()));
		edit.redo();
		assertEquals("maybe", node.getStateAt(node.getEvidence()));
	}

	/** A compile leaves each table knowing where its cells are; a removal has to take that away. */
	@Test
	public void theParentCanChangeAfterACompileAndARemoval() throws Exception {
		for (boolean add : new boolean[] { false, true }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("net");
			ProbabilisticNode parent = node(net, "S", "a", "b", "c");
			ProbabilisticNode child = node(net, "B", "x", "y", "z");
			net.addEdge(new Edge(parent, child));
			set(parent, 0.2f, 0.3f, 0.5f);
			set(child, 0.5f, 0.3f, 0.2f, 0.1f, 0.6f, 0.3f, 0.4f, 0.4f, 0.2f);
			new JunctionTreeAlgorithm(net).run();

			child.removeState(0);
			if (add) {
				parent.appendState("d");
				assertEquals(8, child.getProbabilityFunction().tableSize());
			} else {
				parent.removeState(0);
				assertValues(child, 0.6f, 0.3f, 0.4f, 0.2f);
			}
		}
	}
}
