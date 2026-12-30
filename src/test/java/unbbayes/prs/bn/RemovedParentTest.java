package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * Removing a node with children changes the tables of the children, which the junction tree doesn't know (#4482). After
 * {@link ProbabilisticNetwork#removeNode(Node)} the tree refuses to propagate until the network is compiled again.
 * {@link JunctionTreeAlgorithm#setAsPermanentEvidence(Map, boolean)} only takes out a node when that is exact, and is
 * compared here with the whole network, which has the same evidence entered.
 */
public class RemovedParentTest {

	private static final int NETWORKS = 300;
	private static final double EXACT = 1e-4;

	private enum Evidence { CERTAIN, UNCERTAIN, NONE }

	@Test
	public void theTreeRefusesUntilItIsCompiledAgain() throws Exception {
		for (boolean sameAlgorithm : new boolean[] { true, false }) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(4482, 7, 2, 3, 3);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			Node parent = parent(net, null);
			ProbabilisticNode other = (ProbabilisticNode) net.getNodes().get(net.getNodes().get(0) == parent ? 1 : 0);
			float shown = other.getMarginalAt(0);
			net.removeNode(parent);
			assertEquals("the numbers shown stay", shown, other.getMarginalAt(0), 0);
			other.addFinding(0);
			try {
				algorithm.propagate();
				fail("propagated without " + parent.getName());
			} catch (IllegalStateException e) {
				assertTrue(e.getMessage(), e.getMessage().contains(parent.getName()));
			}
			if (!sameAlgorithm) {
				algorithm = new JunctionTreeAlgorithm(net);
			}
			algorithm.run();
			other.addFinding(0);
			algorithm.propagate();
			assertEquals(1, other.getMarginalAt(0), EXACT);
		}
	}

	@Test
	public void aCopyOfTheNetworkRefusesToo() throws Exception {
		ProbabilisticNetwork net = InferenceHuntSupport.randomNet(4482, 7, 2, 3, 3);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		Node parent = parent(net, null);
		net.removeNode(parent);
		ProbabilisticNetwork copy = algorithm.cloneProbabilisticNetwork(net);
		((ProbabilisticNode) copy.getNodes().get(0)).addFinding(0);
		try {
			new JunctionTreeAlgorithm(copy).propagate();
			fail("the copy propagated without " + parent.getName());
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(parent.getName()));
		}
	}

	@Test
	public void certainEvidenceTakesTheNodeOut() throws Exception {
		check(Evidence.CERTAIN, 1);
	}

	@Test
	public void uncertainEvidence() throws Exception {
		check(Evidence.UNCERTAIN, 1);
	}

	@Test
	public void noEvidence() throws Exception {
		check(Evidence.NONE, 1);
	}

	@Test
	public void twoNodesInOneCall() throws Exception {
		for (Evidence evidence : Evidence.values()) {
			check(evidence, 2);
		}
	}

	/** A clique left over by an absorbed child is not a second table: the parent then goes, and that is exact. */
	@Test
	public void aParentGoesAfterItsChildWasAbsorbed() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("D to E and F");
		Node parent = node(net, "D", 3);
		Node child = node(net, "E", 3);
		Node other = node(net, "F", 3);
		net.addEdge(new Edge(parent, child));
		net.addEdge(new Edge(parent, other));
		for (Node each : net.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) each).getProbabilityFunction();
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, (1 + (i % 3 + i / 3) % 3) / 6f);
			}
		}
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		algorithm.setAsPermanentEvidence(Collections.singletonMap((INode) child, probabilities(child, Evidence.UNCERTAIN)), true);
		algorithm.setAsPermanentEvidence(Collections.singletonMap((INode) parent, probabilities(parent, Evidence.UNCERTAIN)), true);
		assertNull(net.getNode("D"));
	}

	/** First a child, then its parent, each in its own call. */
	@Test
	public void aChildAndThenItsParent() throws Exception {
		for (Evidence evidence : Evidence.values()) {
			for (long seed = 4482; seed < 4482 + NETWORKS; seed++) {
				ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 7, 2, 3, 3);
				ProbabilisticNetwork whole = InferenceHuntSupport.randomNet(seed, 7, 2, 3, 3);
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
				JunctionTreeAlgorithm expected = new JunctionTreeAlgorithm(whole);
				algorithm.run();
				expected.run();
				Node child = null;
				for (Node node : net.getNodes()) {
					if (!node.getParents().isEmpty()) {
						child = node;
					}
				}
				List<Node> chosen = new ArrayList<Node>();
				chosen.add(child);
				chosen.add((Node) child.getParents().get(0));
				for (Node node : chosen) {
					algorithm.setAsPermanentEvidence(Collections.singletonMap((INode) node,
							evidence == Evidence.NONE ? null : probabilities(node, evidence)), true);
				}
				compareAfterTwoFindingsAndReset(seed, evidence, chosen, whole, expected, net, algorithm);
			}
		}
	}

	private static void check(Evidence evidence, int absorbed) throws Exception {
		int stayed = 0;
		for (long seed = 4482; seed < 4482 + NETWORKS; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 7, 2, 3, 3);
			ProbabilisticNetwork whole = InferenceHuntSupport.randomNet(seed, 7, 2, 3, 3);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			JunctionTreeAlgorithm expected = new JunctionTreeAlgorithm(whole);
			algorithm.run();
			expected.run();

			Map<INode, List<Float>> permanent = new LinkedHashMap<INode, List<Float>>();
			List<Node> chosen = new ArrayList<Node>();
			for (int i = 0; i < absorbed; i++) {
				Node node = parent(net, chosen);
				if (node != null) {
					chosen.add(node);
					permanent.put(node, evidence == Evidence.NONE ? null : probabilities(node, evidence));
				}
			}
			// the children and their tables before: a node that stays keeps them
			Map<Node, String> children = new LinkedHashMap<Node, String>();
			for (Node node : chosen) {
				children.put(node, childrenAndTables(net, node));
			}
			algorithm.setAsPermanentEvidence(permanent, true);
			for (Node node : chosen) {
				if (net.getNode(node.getName()) != null) {
					stayed++;
					assertNotNull("a node that stays keeps its table", ((ProbabilisticNode) node).getProbabilityFunction());
					if (absorbed == 1) {
						assertEquals(seed + ": children of " + node.getName(), children.get(node), childrenAndTables(net, node));
					}
				}
				if (evidence == Evidence.CERTAIN) {
					assertNull(seed + ": certain evidence takes the node out", net.getNode(node.getName()));
				}
			}

			compareAfterTwoFindingsAndReset(seed, evidence, chosen, whole, expected, net, algorithm);
		}
		if (evidence == Evidence.CERTAIN) {
			assertEquals(0, stayed);
		} else {
			assertTrue("some nodes had to stay: " + stayed, stayed > 0);
		}
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	/** The children of the model, so not the nodes added for uncertain evidence. */
	private static String childrenAndTables(ProbabilisticNetwork net, Node node) {
		StringBuilder ret = new StringBuilder();
		for (Node child : node.getChildren()) {
			if (net.isEvidenceNode(child)) {
				continue;
			}
			PotentialTable table = ((ProbabilisticNode) child).getProbabilityFunction();
			ret.append(child.getName()).append(':');
			for (int i = 0; i < table.tableSize(); i++) {
				ret.append(table.getValue(i)).append(' ');
			}
		}
		return ret.toString();
	}

	private static void compareAfterTwoFindingsAndReset(long seed, Evidence evidence, List<Node> chosen,
			ProbabilisticNetwork whole, JunctionTreeAlgorithm expected, ProbabilisticNetwork net,
			JunctionTreeAlgorithm algorithm) throws Exception {
		// two later findings, then reset(): the permanent evidence stays
		List<String> later = others(net, chosen);
		for (int i = 0; i < 2; i++) {
			enter(whole, chosen, evidence);
			((ProbabilisticNode) net.getNode(later.get(i))).addFinding(0);
			for (int j = 0; j <= i; j++) {
				((ProbabilisticNode) whole.getNode(later.get(j))).addFinding(0);
			}
			algorithm.propagate();
			expected.propagate();
			assertSame(seed + ", finding " + (i + 1), whole, net);
			expected.reset();
		}
		algorithm.reset();
		enter(whole, chosen, evidence);
		expected.propagate();
		assertSame(seed + ", after reset()", whole, net);
	}

	private static void enter(ProbabilisticNetwork whole, List<Node> chosen, Evidence evidence) {
		for (Node node : chosen) {
			ProbabilisticNode same = (ProbabilisticNode) whole.getNode(node.getName());
			if (evidence == Evidence.CERTAIN) {
				same.addFinding(1);
			} else if (evidence == Evidence.UNCERTAIN) {
				List<Float> values = probabilities(node, evidence);
				float[] likelihood = new float[values.size()];
				for (int i = 0; i < likelihood.length; i++) {
					likelihood[i] = values.get(i);
				}
				same.addLikeliHood(likelihood);
			}
		}
	}

	private static List<Float> probabilities(Node node, Evidence evidence) {
		List<Float> ret = new ArrayList<Float>();
		int states = node.getStatesSize();
		for (int i = 0; i < states; i++) {
			if (evidence == Evidence.CERTAIN) {
				ret.add(i == 1 ? 1f : 0f);
			} else {
				ret.add(2f * (i + 1) / (states * (states + 1)));
			}
		}
		return ret;
	}

	/** The first node with children that isn't chosen yet, or null. */
	private static Node parent(ProbabilisticNetwork net, List<Node> chosen) {
		for (Node node : net.getNodes()) {
			if (!node.getChildren().isEmpty() && (chosen == null || !chosen.contains(node))) {
				return node;
			}
		}
		return null;
	}

	private static List<String> others(ProbabilisticNetwork net, List<Node> chosen) {
		List<String> ret = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			if (!chosen.contains(node)) {
				ret.add(node.getName());
			}
		}
		return ret;
	}

	private static void assertSame(String message, ProbabilisticNetwork whole, ProbabilisticNetwork net) {
		for (Node node : net.getNodes()) {
			TreeVariable expected = (TreeVariable) whole.getNode(node.getName());
			for (int i = 0; i < node.getStatesSize(); i++) {
				assertEquals("network " + message + ", " + node.getName(), expected.getMarginalAt(i),
						((TreeVariable) node).getMarginalAt(i), EXACT);
			}
		}
	}
}
