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
import unbbayes.prs.bn.ProbabilisticNode;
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

	/**
	 * What Compile shows for a root node is its opinion, calculated here by hand from the counts (#562): the
	 * example has 7 nights without an intruder and 3 with one, so with K = 2 states and 10 nights the beliefs
	 * are 7/12 and 3/12 and the uncertainty 2/12. The algorithm samples, so the average of 30 seeded runs is compared.
	 */
	@Test
	final void compileShowsTheOpinionOfTheCounts() throws Exception {
		double[] expected = { 7.0 / 12, 3.0 / 12, 2.0 / 12 };
		double[] sum = new double[expected.length];
		int runs = 30;
		for (int run = 0; run < runs; run++) {
			ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO()
					.load(new File("examples/intruder.net"));
			IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
			algorithm.setSeed(run);
			algorithm.setNet(net);
			algorithm.run();
			for (int state = 0; state < sum.length; state++) {
				sum[state] += ((TreeVariable) net.getNode("Intruder")).getMarginalAt(state);
			}
		}
		for (int state = 0; state < sum.length; state++) {
			assertEquals(expected[state], sum[state] / runs, 0.02, "state " + state);
		}
	}

	/**
	 * Evidence that is there before run() is part of what Compile shows, but reset() takes it away: it then shows what a
	 * compile without evidence shows with the same seed (#562).
	 */
	@Test
	final void resetAfterACompileWithEvidenceShowsNoneOfIt() throws Exception {
		ProbabilisticNetwork plain = intruder();
		compile(plain);
		for (boolean likelihood : new boolean[] { false, true }) {
			ProbabilisticNetwork net = intruder();
			TreeVariable alarm = (TreeVariable) net.getNode("Alarm");
			if (likelihood) {
				alarm.addLikeliHood(new float[] { 0.2f, 0.8f });
			} else {
				alarm.addFinding(1);
			}
			IterativeJunctionTreeSBNAlgorithm algorithm = compile(net);
			for (int times = 0; times < 2; times++) {
				algorithm.reset();
				for (Node node : plain.getNodes()) {
					for (int state = 0; state < node.getStatesSize(); state++) {
						assertEquals(((TreeVariable) node).getMarginalAt(state),
								((TreeVariable) net.getNode(node.getName())).getMarginalAt(state), 1e-4f,
								node.getName() + " state " + state + (likelihood ? " after a likelihood" : ""));
					}
				}
			}
		}
	}

	private static ProbabilisticNetwork intruder() throws Exception {
		return (ProbabilisticNetwork) new CountCompatibleNetIO().load(new File("examples/intruder.net"));
	}

	private static IterativeJunctionTreeSBNAlgorithm compile(ProbabilisticNetwork net) {
		IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
		algorithm.setSeed(1);
		algorithm.setNet(net);
		algorithm.run();
		return algorithm;
	}

	/**
	 * With many cases the answers after a propagation with nothing entered are the shares of the counts (#4662). The
	 * small variance was taken for a finding (100 % for 10 %), and for three states the noise of each variance moved
	 * the shares.
	 */
	@Test
	final void propagateWithManyCasesShowsTheSharesOfTheCounts() throws Exception {
		int[][] counts = { { 1000, 9000 }, { 10000, 90000 }, { 100, 99900 }, { 99900, 100 },
				{ 100000, 200000, 700000 } };
		for (int[] table : counts) {
			assertShares(table, propagate(table, -1), 0.005f, 0.01f);
		}
		// fewer cases, where the opinion is estimated: the noise of each state's variance used to move the shares
		assertShares(new int[] { 100, 200, 700 }, propagate(new int[] { 100, 200, 700 }, -1), 0.006f, 0.01f);
		// with few cases there is uncertainty, and each belief stays below the share
		float[] few = propagate(new int[] { 10, 90 }, -1);
		assertEquals(0.1f, few[0], 0.02f);
		assertEquals(0.02f, few[2], 0.01f);
	}

	/**
	 * The child of an uncertain parent doesn't follow a Dirichlet distribution exactly. Its belief plus its part of the
	 * uncertainty is still the mean of the samples (#4662).
	 */
	@Test
	final void propagateShowsTheMeansForTheChildOfAnUncertainParent() throws Exception {
		File file = File.createTempFile("child", ".net");
		file.deleteOnExit();
		java.nio.file.Files.writeString(file.toPath(), "net { node_size = (0 0); name = \"N\"; tree = \"(P,C)\"; "
				+ "UnBBayes_Count_Tables = \"P,C\"; }\n"
				+ "node P { label = \"P\"; position = (10 10); states = (\"a\" \"b\"); }\n"
				+ "node C { label = \"C\"; position = (10 90); states = (\"x\" \"y\" \"z\"); }\n"
				+ "potential (P) { data = (20.0 30.0 ); }\n"
				+ "potential (C | P) { data = ((30.0 10.0 10.0 ) (10.0 10.0 30.0 )); }\n");
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
		IterativeJunctionTreeSBNAlgorithm algorithm = compile(net);
		algorithm.propagate();
		TreeVariable child = (TreeVariable) net.getNode("C");
		double[] expected = { 0.4 * 0.6 + 0.6 * 0.2, 0.2, 0.4 * 0.2 + 0.6 * 0.6 };
		float uncertainty = child.getMarginalAt(3);
		for (int state = 0; state < 3; state++) {
			assertEquals(expected[state], child.getMarginalAt(state) + uncertainty / 3, 0.025, "state " + state);
		}
	}

	/** A finding still gives 100 % without uncertainty, for two states and for three. */
	@Test
	final void propagateWithAFindingShowsItAsCertain() throws Exception {
		for (int[] table : new int[][] { { 1000, 9000 }, { 100000, 200000, 700000 } }) {
			for (int finding = 0; finding < table.length; finding++) {
				float[] shown = propagate(table, finding);
				for (int state = 0; state < shown.length; state++) {
					assertEquals(state == finding ? 1f : 0f, shown[state], 1e-5f, table.length + " states");
				}
			}
		}
	}

	private static void assertShares(int[] counts, float[] shown, float margin, float uncertainty) {
		double total = 0;
		for (int count : counts) {
			total += count;
		}
		for (int state = 0; state < counts.length; state++) {
			assertEquals(counts[state] / total, shown[state], margin, java.util.Arrays.toString(counts) + " " + state);
		}
		assertEquals(0f, shown[counts.length], uncertainty, java.util.Arrays.toString(counts) + " uncertainty");
	}

	/**
	 * @param counts  cases of each state of the only node
	 * @param finding state to enter, or -1 for none
	 * @return the belief of each state and the uncertainty, after a compile and a propagation
	 */
	private static float[] propagate(int[] counts, int finding) throws Exception {
		StringBuilder states = new StringBuilder();
		StringBuilder data = new StringBuilder();
		for (int state = 0; state < counts.length; state++) {
			states.append(" \"s").append(state).append('"');
			data.append(' ').append(counts[state]).append(".0");
		}
		File file = File.createTempFile("counts", ".net");
		file.deleteOnExit();
		java.nio.file.Files.writeString(file.toPath(), "net { node_size = (0 0); name = \"N\"; tree = \"(N)\"; "
				+ "UnBBayes_Count_Tables = \"N\"; }\n" + "node N { label = \"N\"; position = (10 10); states = (" + states
				+ "); }\n" + "potential (N) { data = (" + data + " ); }\n");
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
		IterativeJunctionTreeSBNAlgorithm algorithm = compile(net);
		TreeVariable node = (TreeVariable) net.getNode("N");
		if (finding >= 0) {
			node.addFinding(finding);
		}
		algorithm.propagate();
		float[] shown = new float[counts.length + 1];
		for (int state = 0; state <= counts.length; state++) {
			shown[state] = node.getMarginalAt(state);
		}
		return shown;
	}

	/**
	 * Nodes without counts have nothing to be uncertain about: Compile shows their tables, also for a node with one
	 * state, which used to stop it (#562).
	 */
	@Test
	final void compileShowsTheTablesOfNodesWithoutCounts() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("no counts");
		float[][] tables = { { 0.2f, 0.3f, 0.5f }, { 0.1f, 0.9f }, { 1f } };
		for (int i = 0; i < tables.length; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("N" + i);
			for (int state = 0; state < tables[i].length; state++) {
				node.appendState("s" + state);
			}
			node.getProbabilityFunction().addVariable(node);
			for (int state = 0; state < tables[i].length; state++) {
				node.getProbabilityFunction().setValue(state, tables[i][state]);
			}
			net.addNode(node);
		}
		IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
		algorithm.setNet(net);
		algorithm.run();
		for (int i = 0; i < tables.length; i++) {
			TreeVariable node = (TreeVariable) net.getNode("N" + i);
			for (int state = 0; state < tables[i].length; state++) {
				assertEquals(tables[i][state], node.getMarginalAt(state), 1e-5f, node + " " + state);
			}
			assertEquals(0f, node.getMarginalAt(tables[i].length), node + " uncertainty");
		}
	}

	/** Compile and reset show the opinions, without a propagation by hand (#562). */
	@Test
	final void compileAndResetShowTheOpinions() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new CountCompatibleNetIO()
				.load(new File(getClass().getResource("/DEF.net").toURI()));
		IterativeJunctionTreeSBNAlgorithm algorithm = new IterativeJunctionTreeSBNAlgorithm();
		algorithm.setNet(net);
		algorithm.run();
		assertSomeUncertainty(net);
		((TreeVariable) net.getNode("E")).addFinding(1);
		algorithm.propagate();
		algorithm.reset();
		assertSomeUncertainty(net);
	}

	private static void assertSomeUncertainty(ProbabilisticNetwork net) {
		for (Node node : net.getNodes()) {
			assertTrue(((TreeVariable) node).getMarginalAt(node.getStateIndex("uncertainty")) > 0, node.toString());
		}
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
