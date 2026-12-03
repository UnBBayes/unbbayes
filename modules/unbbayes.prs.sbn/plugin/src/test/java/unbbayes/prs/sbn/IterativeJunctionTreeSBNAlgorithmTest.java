package unbbayes.prs.sbn;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
	@BeforeAll
	public static void setUpBeforeClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterAll
	public static void tearDownAfterClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeEach
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterEach
	public void tearDown() throws Exception {
	}

	@Test
	final void test() throws Exception {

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
			assertTrue(node instanceof TreeVariable, node.toString());
			// make sure the node is boolean (2 states ) + uncertainty
			assertEquals(3, node.getStatesSize(), node.toString());
			assertTrue(node.hasState("uncertainty"), node.toString());
			// make sure sum is 1
			float sum = 0;
			float[] marginals = new float[node.getStatesSize()];
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must be between [0,1]
				assertTrue(prob >= -PROB_ERROR, node.toString() + ": " + prob);
				assertTrue(prob <= 1f + PROB_ERROR, node.toString() + ": " + prob);
				sum += prob;
				marginals[state] = prob;
			}
			assertEquals(1f, sum, PROB_ERROR, node.toString() + ": " + sum);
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
			assertTrue(node instanceof TreeVariable, node.toString());
			// make sure the node is boolean (2 states ) + uncertainty
			assertEquals(3, node.getStatesSize(), node.toString());
			assertTrue(node.hasState("uncertainty"), node.toString());

			// uncertainty should be non-zero at this point, except for evidence
			if (node.equals(evidenceNode)) {
				// evidence node should have 0 uncertainty
				assertEquals(0f, ((TreeVariable) node).getMarginalAt(node.getStateIndex("uncertainty")), PROB_ERROR,
						node.toString());
			} else {
				// non-evidence should have non-zero uncertainty
				assertTrue(((TreeVariable) node).getMarginalAt(node.getStateIndex("uncertainty")) > -PROB_ERROR,
						node.toString());
			}

			// make sure sum is 1
			float sum = 0;
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must be between [0,1]
				assertTrue(prob >= -PROB_ERROR, node.toString() + ": " + prob);
				assertTrue(prob <= 1f + PROB_ERROR, node.toString() + ": " + prob);
				sum += prob;
			}
			assertEquals(1f, sum, PROB_ERROR, node.toString() + ": " + sum);
		}

		// reset evidence
		algorithm.reset();
		// number of nodes should not change
		assertEquals(3, net.getNodeCount());

		// compare with original
		for (Node node : net.getNodes()) {
			float[] marginals = originalMarginals.get(node.getName());
			assertNotNull(marginals, node.toString());
			assertEquals(3, marginals.length, node.toString());
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must match with marginals before propagation
				assertEquals(marginals[state], prob, PROB_ERROR, node.toString() + ", " + state);
			}
		}
	}
	

	@Test
	final void testMultinomial() throws Exception {

		// load a sample network from file
		// Load the "E<-D->F" network
		Graph graph = new CountCompatibleNetIO().load(new File(getClass().getResource("/DEF_multinomial.net").toURI()));
		assertNotNull(graph);

		// make sure the loaded graph is a probabilistic network (e.g., Second-order BN)
		assertTrue(graph instanceof ProbabilisticNetwork);

		// cast graph to probabilistic network
		ProbabilisticNetwork net = (ProbabilisticNetwork) graph;
		
		// check network structure
		assertEquals(3, net.getNodeCount());
		assertEquals(3, net.getNode("D").getStatesSize());
		assertEquals(5, net.getNode("E").getStatesSize());
		assertEquals(7, net.getNode("F").getStatesSize());
		

		IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
		algorithm.setNet(net);

		// compile network
		algorithm.run();
		// number of nodes should not change
		assertEquals(3, net.getNodeCount());
		
		// states must have 1 additional state.
		assertEquals(3 + 1, net.getNode("D").getStatesSize());
		assertEquals(5 + 1, net.getNode("E").getStatesSize());
		assertEquals(7 + 1, net.getNode("F").getStatesSize());
		

		// keep track of original marginals
		Map<String, float[]> originalMarginals = new HashMap<>();
		for (Node node : net.getNodes()) {
			// make sure the node has marginal probabilities
			assertTrue(node instanceof TreeVariable, node.toString());
			// make sure the node is non-boolean and the uncertainty state is present
			assertTrue(node.getStatesSize() > 3, node.toString());
			assertTrue(node.hasState("uncertainty"), node.toString());
			// make sure sum is 1
			float sum = 0;
			float[] marginals = new float[node.getStatesSize()];
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must be between [0,1]
				assertTrue(prob >= -PROB_ERROR, node.toString() + ": " + prob);
				assertTrue(prob <= 1f + PROB_ERROR, node.toString() + ": " + prob);
				sum += prob;
				marginals[state] = prob;
			}
			assertEquals(1f, sum, PROB_ERROR, node.toString() + ": " + sum);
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
		// states must have 1 additional state.
		assertEquals(3 + 1, net.getNode("D").getStatesSize());
		assertEquals(5 + 1, net.getNode("E").getStatesSize());
		assertEquals(7 + 1, net.getNode("F").getStatesSize());

		for (Node node : net.getNodes()) {
			// make sure the node has marginal probabilities
			assertTrue(node instanceof TreeVariable, node.toString());
			// make sure the node is non-boolean and the uncertainty state is present
			assertTrue(node.getStatesSize() > 3, node.toString());
			assertTrue(node.hasState("uncertainty"), node.toString());

			// uncertainty should be non-zero at this point, except for evidence
			if (node.equals(evidenceNode)) {
				// evidence node should have 0 uncertainty
				assertEquals(0f, ((TreeVariable) node).getMarginalAt(node.getStateIndex("uncertainty")), PROB_ERROR,
						node.toString());
			} else {
				// non-evidence should have non-zero uncertainty
				assertTrue(((TreeVariable) node).getMarginalAt(node.getStateIndex("uncertainty")) > -PROB_ERROR,
						node.toString());
			}

			// make sure sum is 1
			float sum = 0;
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must be between [0,1]
				assertTrue(prob >= -PROB_ERROR, node.toString() + ": " + prob);
				assertTrue(prob <= 1f + PROB_ERROR, node.toString() + ": " + prob);
				sum += prob;
			}
			assertEquals(1f, sum, PROB_ERROR, node.toString() + ": " + sum);
		}

		// reset evidence
		algorithm.reset();
		// number of nodes should not change
		assertEquals(3, net.getNodeCount());

		// compare with original
		for (Node node : net.getNodes()) {
			float[] marginals = originalMarginals.get(node.getName());
			assertNotNull(marginals, node.toString());
			assertEquals(marginals.length, node.getStatesSize(), node.toString());
			for (int state = 0; state < node.getStatesSize(); state++) {
				float prob = ((TreeVariable) node).getMarginalAt(state);
				// values must match with marginals before propagation
				assertEquals(marginals[state], prob, PROB_ERROR, node.toString() + ", " + state);
			}
		}
	}

}
