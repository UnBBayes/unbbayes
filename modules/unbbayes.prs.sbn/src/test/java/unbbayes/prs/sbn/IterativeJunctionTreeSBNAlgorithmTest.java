package unbbayes.prs.sbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * 
 * Unit test of {@link IterativeJunctionTreeSBNAlgorithm}
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 *
 */
public class IterativeJunctionTreeSBNAlgorithmTest {

	private static final float PROB_ERROR = 0.00005f;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	@Test
	public final void test() throws Exception {

		// load a sample network from file
		// Load the "E<-D->F" network
		Graph graph = new CountCompatibleNetIO().load(new File(getClass().getResource("/DEF.net").toURI()));
		assertNotNull(graph);

		// make sure the loaded graph is a probabilistic network (e.g., Second-order BN)
		assertTrue(graph instanceof ProbabilisticNetwork);

		// cast graph to probabilistic network
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;

		IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
		algorithm.setNet(net);

		// compile network
		algorithm.run();
		// number of nodes should not change
		assertEquals(3, net.getNodeCount());

		// keep track of original marginals
		Map<String, float[]> originalMarginals = new HashMap<>();
		for (Node node : net.getNodes()) {
			// make sure the node has marginal probabilities
			assertTrue(node.toString(), node instanceof TreeVariable);
			// make sure the node is boolean (2 states ) + uncertainty
			assertEquals(node.toString(), 3, node.getStatesSize());
			assertTrue(node.toString(), node.hasState("uncertainty"));
			// make sure sum is 1
			float sum = 0;
			float[] marginals = new float[node.getStatesSize()];
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must be between [0,1]
				assertTrue(node.toString() + ": " + prob, prob >= -PROB_ERROR);
				assertTrue(node.toString() + ": " + prob, prob <= 1f + PROB_ERROR);
				sum += prob;
				marginals[state] = prob;
			}
			assertEquals(node.toString() + ": " + sum, 1f, sum, PROB_ERROR);
			originalMarginals.put(node.getName(), marginals);
		}
		assertEquals(3, originalMarginals.size());

		// insert evidence
		Node evidenceNode = net.getNode("E");
		assertTrue(evidenceNode instanceof TreeVariable);
		((TreeVariable) evidenceNode).addFinding(1);

		// propagate evidence
		algorithm.propagate();
		// number of nodes should not change
		assertEquals(3, net.getNodeCount());

		for (Node node : net.getNodes()) {
			// make sure the node has marginal probabilities
			assertTrue(node.toString(), node instanceof TreeVariable);
			// make sure the node is boolean (2 states ) + uncertainty
			assertEquals(node.toString(), 3, node.getStatesSize());
			assertTrue(node.toString(), node.hasState("uncertainty"));

			// uncertainty should be non-zero at this point, except for evidence
			if (node.equals(evidenceNode)) {
				// evidence node should have 0 uncertainty
				assertEquals(node.toString(), 0f,
						((TreeVariable) node).getMarginalAt(node.getStateIndex("uncertainty")), PROB_ERROR);
			} else {
				// non-evidence should have non-zero uncertainty
				assertTrue(node.toString(),
						((TreeVariable) node).getMarginalAt(node.getStateIndex("uncertainty")) > -PROB_ERROR);
			}

			// make sure sum is 1
			float sum = 0;
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must be between [0,1]
				assertTrue(node.toString() + ": " + prob, prob >= -PROB_ERROR);
				assertTrue(node.toString() + ": " + prob, prob <= 1f + PROB_ERROR);
				sum += prob;
			}
			assertEquals(node.toString() + ": " + sum, 1f, sum, PROB_ERROR);
		}

		// reset evidence
		algorithm.reset();
		// number of nodes should not change
		assertEquals(3, net.getNodeCount());

		// compare with original
		for (Node node : net.getNodes()) {
			float[] marginals = originalMarginals.get(node.getName());
			assertNotNull(node.toString(), marginals);
			assertEquals(node.toString(), 3, marginals.length);
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must match with marginals before propagation
				assertEquals(node.toString() + ", " + state, marginals[state], prob, PROB_ERROR);
			}
		}
	}

}
