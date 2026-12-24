package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.util.extension.bn.inference.AbstractInferenceAlgorithm;

/**
 * Findings that can't all be true get a message, and never zeros; the findings stay, and removing the last one gives the
 * answer from before it (#2923). In the asia network, E ("tuberculosis or cancer") is yes whenever L (lung cancer) is.
 */
public class ImpossibleEvidenceTest {

	private static final float TOLERANCE = 1e-4f;

	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	@Before
	public void compileAsia() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"));
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	private TreeVariable node(String name) {
		return (TreeVariable) net.getNode(name);
	}

	private void assertFirstStates(double l, double e, double x, double b) {
		assertEquals("L", l, node("L").getMarginalAt(0), TOLERANCE);
		assertEquals("E", e, node("E").getMarginalAt(0), TOLERANCE);
		assertEquals("X", x, node("X").getMarginalAt(0), 1e-3);
		assertEquals("B", b, node("B").getMarginalAt(0), 1e-3);
	}

	private void assertImpossible() {
		try {
			algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			fail("impossible evidence was accepted");
		} catch (ImpossibleEvidenceException e) {
			assertFalse(e.isTooImprobable());
			assertTrue(e.getMessage(), e.getMessage().length() > 20);
		}
		for (Node n : net.getNodes()) {
			float sum = 0;
			for (int i = 0; i < n.getStatesSize(); i++) {
				sum += ((TreeVariable) n).getMarginalAt(i);
			}
			assertEquals(n.getName() + " must not show zeros", 1, sum, TOLERANCE);
		}
	}

	/** The table of #2923: the last row must be the first one again. */
	@Test
	public void removingTheLastFindingGivesTheAnswerBefore() {
		node("L").addFinding(0);
		algorithm.propagate();
		assertFirstStates(1, 1, .98, .573);

		node("E").addFinding(1);
		assertImpossible();
		assertEquals("the finding of L stays", 0, node("L").getEvidence());
		assertEquals("the finding of E stays", 1, node("E").getEvidence());
		assertImpossible(); // and trying again says the same

		node("E").resetEvidence();
		algorithm.propagate();
		assertFirstStates(1, 1, .98, .573);
	}

	@Test
	public void notThisState() {
		node("L").addFinding(0);
		algorithm.propagate();
		node("E").addFinding(0, true);
		assertImpossible();
		assertTrue(node("E").isNegativeFinding());
		node("E").resetEvidence();
		algorithm.propagate();
		assertFirstStates(1, 1, .98, .573);
	}

	/** A likelihood that leaves only the impossible state. */
	@Test
	public void likelihood() {
		node("L").addFinding(0);
		algorithm.propagate();
		node("E").addLikeliHood(new float[] { 0, 1 });
		assertImpossible();
		assertEquals(0, node("L").getEvidence());
	}

	@Test
	public void possibleFindingsStillWorkAfterAReset() {
		node("L").addFinding(0);
		node("E").addFinding(1);
		assertImpossible();
		algorithm.reset();
		algorithm.propagate();
		assertFirstStates(.055, .0648, .1103, .45);
	}

	/** The joint probability of states that can't occur together is 0, not an error; the network is as before. */
	@Test
	public void impossibleStatesHaveJointProbabilityZero() {
		algorithm.setToCalculateJointProbabilityLocally(false);
		for (boolean estimated : new boolean[] { false, true }) {
			algorithm.setToUseEstimatedTotalProbability(estimated);
			Map<ProbabilisticNode, Integer> states = new HashMap<ProbabilisticNode, Integer>();
			states.put((ProbabilisticNode) net.getNode("L"), 0);
			states.put((ProbabilisticNode) net.getNode("E"), 1);
			assertEquals(0, algorithm.getJointProbability(states), 0);
			states.put((ProbabilisticNode) net.getNode("E"), 0);
			assertEquals(.055, algorithm.getJointProbability(states), TOLERANCE);
		}
		assertSame(net, algorithm.getNet());
	}

	/** Programs that don't ask for the check, such as MEBN's headless queries, get the numbers as before. */
	@Test
	public void propagateAloneDoesNotThrow() {
		node("L").addFinding(0);
		node("E").addFinding(1);
		algorithm.propagate();
		assertEquals(Double.NEGATIVE_INFINITY, net.getJunctionTree().getLogN(), 0);
		assertEquals(0, node("B").getMarginalAt(0) + node("B").getMarginalAt(1), 0);
	}

	/** The check for "can't all be true" agrees with the sum over all combinations of states, also with 0 in many tables. */
	@Test
	public void impossibleMeansNoCombinationOfStates() throws Exception {
		int impossible = 0;
		for (int seed = 1; seed <= 400; seed++) {
			Random random = new Random(seed);
			ProbabilisticNetwork random8 = InferenceHuntSupport.randomNet(seed, 8, 3, 2, 3);
			for (Node n : random8.getNodes()) {
				PotentialTable table = ((ProbabilisticNode) n).getProbabilityFunction();
				for (int row = 0; row < table.tableSize(); row += n.getStatesSize()) {
					if (random.nextInt(3) > 0) { // move the probability of one state to another
						int from = random.nextInt(n.getStatesSize());
						int to = (from + 1) % n.getStatesSize();
						table.setValue(row + to, table.getValue(row + to) + table.getValue(row + from));
						table.setValue(row + from, 0f);
					}
				}
			}
			double[] joint = InferenceHuntSupport.joint(random8);
			new JunctionTreeAlgorithm(random8).run();
			double[][] weights = new double[8][];
			for (int i = 0; i < 8; i++) {
				if (random.nextBoolean()) {
					continue;
				}
				TreeVariable node = (TreeVariable) random8.getNodes().get(i);
				int state = random.nextInt(node.getStatesSize());
				boolean not = random.nextInt(4) == 0;
				node.addFinding(state, not);
				weights[i] = new double[node.getStatesSize()];
				for (int s = 0; s < weights[i].length; s++) {
					weights[i][s] = (s == state) != not ? 1 : 0;
				}
			}
			boolean possible = InferenceHuntSupport.evidenceProb(random8, joint, weights) > 0;
			assertEquals("seed " + seed, possible, EvidenceSupport.isPossible(random8, (JunctionTree) random8.getJunctionTree()));
			impossible += possible ? 0 : 1;
		}
		assertTrue("both cases are tested: " + impossible, impossible > 50 && impossible < 350);
	}

	/** Eight possible findings whose products become 0 in a float: too improbable, never "can't all be true". */
	@Test
	public void possibleFindingsAreNotCalledImpossible() throws Exception {
		ProbabilisticNetwork star = new ProbabilisticNetwork("star");
		ProbabilisticNode root = addNode(star, "T", null, .5f, .5f);
		for (int i = 0; i < 8; i++) {
			float first = i < 4 ? .98f : 1e-12f;
			float second = i < 4 ? 1e-12f : .98f;
			addNode(star, "R" + i, root, first, 1 - first, second, 1 - second);
		}
		JunctionTreeAlgorithm starAlgorithm = new JunctionTreeAlgorithm(star);
		starAlgorithm.run();
		for (int i = 0; i < 8; i++) {
			((TreeVariable) star.getNode("R" + i)).addFinding(0);
		}
		starAlgorithm.propagate();
		try {
			JunctionTreeAlgorithm.checkEvidence(starAlgorithm);
			assertEquals("an answer has to be the right one", .5, root.getMarginalAt(0), TOLERANCE);
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.isTooImprobable());
		}
	}

	private static ProbabilisticNode addNode(ProbabilisticNetwork network, String name, ProbabilisticNode parent,
			float... cells) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("y");
		node.appendState("n");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		if (parent != null) {
			network.addEdge(new Edge(parent, node));
		}
		for (int i = 0; i < cells.length; i++) {
			node.getProbabilityFunction().setValue(i, cells[i]);
		}
		return node;
	}

	/** Another algorithm on the same network must not get the message for the last total of the junction tree. */
	@Test
	public void anAlgorithmWithoutTheTreeIsNotChecked() {
		node("L").addFinding(0);
		node("E").addFinding(1);
		assertImpossible();
		JunctionTreeAlgorithm.checkEvidence(new SamplingStandIn(net));
	}

	/** Stands for the sampling plug-ins: uses the network, but not its junction tree. */
	private static class SamplingStandIn extends AbstractInferenceAlgorithm {
		SamplingStandIn(ProbabilisticNetwork network) {
			setNetwork(network);
		}

		public void run() {
		}

		public void reset() {
		}

		public void propagate() {
		}

		public String getName() {
			return "sampling";
		}

		public String getDescription() {
			return "sampling";
		}
	}
}
