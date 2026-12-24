package unbbayes.prs.bn.valueTree;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** A clone of a node with a value tree has the same finding, also when it is propagated again (#2923). */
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

	private static ProbabilisticNetwork compile(ProbabilisticNode node) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		PotentialTable table = node.getProbabilityFunction();
		if (table.getVariablesSize() == 0) {
			table.addVariable(node);
		}
		table.setValue(0, .5f);
		table.setValue(1, .3f);
		table.setValue(2, .2f);
		net.addNode(node);
		new JunctionTreeAlgorithm(net).run();
		return net;
	}

	private static void cloneAndPropagate(boolean negative, float first, float second) throws Exception {
		ValueTreeProbabilisticNode node = node();
		ProbabilisticNetwork net = compile(node);
		node.addFinding(0, negative);
		new JunctionTreeAlgorithm(net).propagate();
		assertEquals("original", second, node.getMarginalAt(1), 1e-5f);

		ProbabilisticNode clone = node.basicClone();
		assertEquals("evidence of the clone", 0, clone.getEvidence());
		ProbabilisticNetwork cloned = compile(clone);
		new JunctionTreeAlgorithm(cloned).propagate();
		assertEquals("clone, first state", first, clone.getMarginalAt(0), 1e-5f);
		assertEquals("clone, second state", second, clone.getMarginalAt(1), 1e-5f);
	}

	@Test
	public void cloneKeepsNotThisState() throws Exception {
		cloneAndPropagate(true, 0f, .6f);
	}

	@Test
	public void cloneKeepsThisState() throws Exception {
		cloneAndPropagate(false, 1f, 0f);
	}
}
