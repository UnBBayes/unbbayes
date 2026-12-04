package unbbayes.metaphor.afin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * {@link AFINMetaphorTree#propagate()} (copy of the MetaphorTree test) enters the checks of collapsed nodes and NO checks, and reports
 * propagation errors (#370).
 */
public class AFINMetaphorTreePropagateTest {

	private ProbabilisticNetwork net;
	private ProbabilisticNode a;
	private ProbabilisticNode b;
	private ProbabilisticNode c;

	private ProbabilisticNode node(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		// the metaphor tree shows the nodes found in the network's hierarchic tree
		DefaultTreeModel model = (DefaultTreeModel) net.getHierarchicTree().getModel();
		((DefaultMutableTreeNode) model.getRoot()).add(new DefaultMutableTreeNode(name));
		return node;
	}

	private static void fill(PotentialTable table, float... values) {
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	/** A (3 states) and B (2 states) are parents of C (2 states). */
	private AFINMetaphorTree tree() throws Exception {
		return tree(0.2f);
	}

	/** @param a2 prior probability of A = a2; a0 keeps 0.5 and a1 gets the rest */
	private AFINMetaphorTree tree(float a2) throws Exception {
		net = new ProbabilisticNetwork("test");
		a = node("A", "a0", "a1", "a2");
		b = node("B", "b0", "b1");
		c = node("C", "c0", "c1");
		net.addEdge(new Edge(a, c));
		net.addEdge(new Edge(b, c));
		fill(a.getProbabilityFunction(), 0.5f, 0.3f + (0.2f - a2), a2);
		fill(b.getProbabilityFunction(), 0.6f, 0.4f);
		PotentialTable tc = c.getProbabilityFunction();
		for (int i = 0; i < tc.tableSize(); i += 2) {
			float p = 0.1f + 0.1f * (i / 2);
			tc.setValue(i, p);
			tc.setValue(i + 1, 1 - p);
		}
		net.compile();
		AFINMetaphorTree tree = new AFINMetaphorTree(net);
		// all branches stay collapsed: no state row is visible
		assertEquals(3, tree.getRowCount());
		return tree;
	}

	@Test
	public void collapsedNodesAndNoChecksBecomeEvidence() throws Exception {
		AFINMetaphorTree tree = tree();
		assertTrue(tree.setCheck(a, 0, AFINMetaphorTree.CHECK_NO));
		assertTrue(tree.setCheck(b, 1, AFINMetaphorTree.CHECK_YES));
		tree.propagate();

		// YES on a collapsed node is a finding
		assertEquals(0f, b.getMarginalAt(0), 1e-6);
		assertEquals(1f, b.getMarginalAt(1), 1e-6);
		// NO on a0 (no YES on A): a0 is impossible, a1 and a2 keep their prior ratio 3:2
		assertEquals(0f, a.getMarginalAt(0), 1e-6);
		assertEquals(0.6f, a.getMarginalAt(1), 1e-4);
		assertEquals(0.4f, a.getMarginalAt(2), 1e-4);
	}

	@Test
	public void emptyChecksLeaveThePriors() throws Exception {
		AFINMetaphorTree tree = tree();
		tree.propagate();
		assertEquals(0.5f, a.getMarginalAt(0), 1e-4);
		assertEquals(0.4f, b.getMarginalAt(1), 1e-4);
	}

	@Test
	public void propagationErrorsAreReported() throws Exception {
		// a finding on a state with probability zero cannot be propagated
		AFINMetaphorTree tree = tree(0f);
		tree.setCheck(a, 2, AFINMetaphorTree.CHECK_YES);
		try {
			tree.propagate();
			fail("evidence with probability zero was accepted");
		} catch (Exception expected) {
			// reported to the caller instead of being swallowed
		}
	}

	@Test
	public void everyStateExcludedIsReported() throws Exception {
		AFINMetaphorTree tree = tree();
		tree.setCheck(a, 0, AFINMetaphorTree.CHECK_NO);
		tree.setCheck(a, 1, AFINMetaphorTree.CHECK_NO);
		tree.setCheck(a, 2, AFINMetaphorTree.CHECK_NO);
		try {
			tree.propagate();
			fail("NO on every state was accepted");
		} catch (Exception expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("A"));
		}
	}
}
