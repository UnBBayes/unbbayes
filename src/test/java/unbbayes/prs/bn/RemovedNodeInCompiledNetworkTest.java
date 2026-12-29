package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;

/**
 * A node without children is removed from a compiled network, and then a finding is entered, without compiling again
 * (#4464). It has to give what the whole network gives, in which the node just has no finding. Before, the saved copies of
 * the tables kept the node, and the answer was the one for its first state.
 */
public class RemovedNodeInCompiledNetworkTest {

	private static final int NETWORKS = 40;
	private static final double EXACT = 1e-4;

	/** What is entered before the node is removed. */
	private enum Before { NOTHING, FINDING_ON_ANOTHER, LIKELIHOOD_ON_ANOTHER, FINDING_ON_THE_REMOVED, LIKELIHOOD_ON_THE_REMOVED }

	@Test
	public void afterNothing() throws Exception {
		check(Before.NOTHING, 1);
	}

	@Test
	public void afterAFindingOnAnotherNode() throws Exception {
		check(Before.FINDING_ON_ANOTHER, 1);
	}

	@Test
	public void afterALikelihoodOnAnotherNode() throws Exception {
		check(Before.LIKELIHOOD_ON_ANOTHER, 1);
	}

	/** The finding leaves with its node: it must not stay in the tables for good. */
	@Test
	public void afterAFindingOnTheRemovedNode() throws Exception {
		check(Before.FINDING_ON_THE_REMOVED, 1);
	}

	/** The same for a likelihood. */
	@Test
	public void afterALikelihoodOnTheRemovedNode() throws Exception {
		check(Before.LIKELIHOOD_ON_THE_REMOVED, 1);
	}

	/** One after the other, also nodes that had children until then. */
	@Test
	public void threeNodesOneAfterTheOther() throws Exception {
		check(Before.NOTHING, 3);
	}

	/** Three nodes in a chain, with numbers worked out by hand: P(b=0) = 0.55, and P(b=0 | a=0) = 0.9; with c=0 it would be 0.98. */
	@Test
	public void theChainByHand() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("chain");
		ProbabilisticNode a = node(net, "a", null, 0.5f, 0.5f);
		ProbabilisticNode b = node(net, "b", a, 0.9f, 0.1f, 0.2f, 0.8f);
		ProbabilisticNode c = node(net, "c", b, 0.7f, 0.3f, 0.1f, 0.9f);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		net.removeNode(c);
		a.addFinding(0);
		algorithm.propagate();
		assertEquals(0.9, b.getMarginalAt(0), 1e-6);
		algorithm.reset();
		assertEquals(0.55, b.getMarginalAt(0), 1e-6);
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, Node parent, float... numbers) throws Exception {
		ProbabilisticNode ret = new ProbabilisticNode();
		ret.setName(name);
		ret.appendState("0");
		ret.appendState("1");
		ret.getProbabilityFunction().addVariable(ret);
		net.addNode(ret);
		if (parent != null) {
			net.addEdge(new unbbayes.prs.Edge(parent, ret));
		}
		ret.getProbabilityFunction().setValues(numbers);
		return ret;
	}

	private static void check(Before before, int removals) throws Exception {
		for (long seed = 4464; seed < 4464 + NETWORKS; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 7, 2, 3, 3);
			ProbabilisticNetwork whole = InferenceHuntSupport.randomNet(seed, 7, 2, 3, 3);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			JunctionTreeAlgorithm expected = new JunctionTreeAlgorithm(whole);
			algorithm.run();
			expected.run();
			String another = net.getNodes().get(0).getName();
			String queried = net.getNodes().get(1).getName();
			for (int i = 0; i < removals; i++) {
				Node removed = leaf(net, another, queried);
				switch (before) {
				case FINDING_ON_ANOTHER:
					finding(net, another);
					finding(whole, another);
					break;
				case LIKELIHOOD_ON_ANOTHER:
					likelihood(net, another);
					likelihood(whole, another);
					break;
				case FINDING_ON_THE_REMOVED:
					finding(net, removed.getName());
					break;
				case LIKELIHOOD_ON_THE_REMOVED:
					likelihood(net, removed.getName());
					break;
				default:
				}
				if (before != Before.NOTHING) {
					algorithm.propagate();
				}
				net.removeNode(removed);
			}
			finding(net, queried);
			finding(whole, queried);
			algorithm.propagate();
			expected.propagate();
			assertSame(seed + ", after the finding", whole, net);
			algorithm.reset();
			expected.reset();
			assertSame(seed + ", after reset()", whole, net);
		}
	}

	/** The last node without children that isn't one of these two. */
	private static Node leaf(ProbabilisticNetwork net, String another, String queried) {
		List<Node> nodes = new ArrayList<Node>(net.getNodes());
		for (int i = nodes.size() - 1; i >= 0; i--) {
			Node node = nodes.get(i);
			if (node.getChildren().isEmpty() && !node.getName().equals(another) && !node.getName().equals(queried)) {
				return node;
			}
		}
		throw new AssertionError("no node to remove");
	}

	private static void finding(ProbabilisticNetwork net, String name) {
		((ProbabilisticNode) net.getNode(name)).addFinding(1);
	}

	private static void likelihood(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(name);
		float[] likelihood = new float[node.getStatesSize()];
		for (int i = 0; i < likelihood.length; i++) {
			likelihood[i] = 0.9f / (i + 1);
		}
		node.addLikeliHood(likelihood);
	}

	private static void assertSame(String message, ProbabilisticNetwork whole, ProbabilisticNetwork net) {
		int compared = 0;
		for (Node node : net.getNodes()) {
			TreeVariable expected = (TreeVariable) whole.getNode(node.getName());
			if (expected == null) {
				continue; // the helper node of the likelihood on the removed node
			}
			for (int i = 0; i < node.getStatesSize(); i++) {
				assertEquals("network " + message + ", " + node.getName(), expected.getMarginalAt(i), ((TreeVariable) node).getMarginalAt(i), EXACT);
				compared++;
			}
		}
		assertTrue(message, compared >= 8);
	}
}
