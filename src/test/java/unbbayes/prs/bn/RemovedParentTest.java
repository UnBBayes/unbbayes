package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.INode;
import unbbayes.prs.Node;

/**
 * Removing a node with children changes the tables of the children, which the junction tree doesn't know (#4482). After
 * {@link ProbabilisticNetwork#removeNode(Node)} the tree refuses to propagate until the network is compiled again.
 * {@link JunctionTreeAlgorithm#setAsPermanentEvidence(java.util.Map, boolean)} takes nodes out without that refusal.
 */
public class RemovedParentTest {

	private static final double EXACT = 1e-4;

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
	public void permanentEvidenceDoesNotMakeTheTreeRefuse() throws Exception {
		for (List<Float> evidence : new ArrayList<List<Float>>(java.util.Arrays.asList(java.util.Arrays.asList(0f, 1f, 0f),
				java.util.Arrays.asList(.2f, .3f, .5f), null))) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(4482, 7, 2, 3, 3);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
			algorithm.run();
			Node parent = parent(net, null);
			algorithm.setAsPermanentEvidence(Collections.singletonMap((INode) parent, evidence), true);
			assertNull("the node goes: " + evidence, net.getNode(parent.getName()));
			((ProbabilisticNode) net.getNodes().get(0)).addFinding(0);
			algorithm.propagate();
			assertEquals(1, ((TreeVariable) net.getNodes().get(0)).getMarginalAt(0), EXACT);
		}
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
}
