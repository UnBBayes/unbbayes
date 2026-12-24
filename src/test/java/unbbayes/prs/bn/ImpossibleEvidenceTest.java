package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;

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
			JunctionTreeAlgorithm.checkEvidence(net);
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
}
