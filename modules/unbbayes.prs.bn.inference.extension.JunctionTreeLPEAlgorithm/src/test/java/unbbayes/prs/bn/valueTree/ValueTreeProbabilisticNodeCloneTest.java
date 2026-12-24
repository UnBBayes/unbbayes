package unbbayes.prs.bn.valueTree;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** A clone of a node with a value tree has the same finding, also for the next propagation (#2923). */
public class ValueTreeProbabilisticNodeCloneTest {

	private static ValueTreeProbabilisticNode node() {
		ValueTreeProbabilisticNode node = new ValueTreeProbabilisticNode();
		node.setName("V");
		for (String state : new String[] { "a", "b", "c" }) {
			node.getValueTree().setAsShadowNode(node.getValueTree().addNode(state, null, 1f / 3f));
		}
		assertEquals("states", 3, node.getStatesSize());
		return node;
	}

	/** Enters the finding, propagates it and clones the node, as the engine sees it at the next propagation. */
	private static ProbabilisticNode propagatedClone(boolean negative) throws Exception {
		ValueTreeProbabilisticNode node = node();
		PotentialTable table = node.getProbabilityFunction();
		if (table.getVariablesSize() == 0) {
			table.addVariable(node);
		}
		table.setValue(0, .5f);
		table.setValue(1, .3f);
		table.setValue(2, .2f);
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		net.addNode(node);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		node.addFinding(0, negative);
		algorithm.propagate();
		assertEquals("original", negative ? .6f : 0f, node.getMarginalAt(1), 1e-5f);

		ProbabilisticNode clone = node.basicClone();
		assertEquals("evidence", 0, clone.getEvidence());
		assertEquals("marginal", node.getMarginalAt(1), clone.getMarginalAt(1), 0f);
		return clone;
	}

	@Test
	public void cloneKeepsNotThisState() throws Exception {
		assertTrue(propagatedClone(true).isNegativeFinding());
	}

	@Test
	public void cloneKeepsThisState() throws Exception {
		assertFalse(propagatedClone(false).isNegativeFinding());
	}
}
