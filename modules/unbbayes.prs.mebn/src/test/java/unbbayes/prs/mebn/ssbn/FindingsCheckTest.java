package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.ssbn.FindingsCheck.Outcome;

/**
 * {@link FindingsCheck} on a network of two linked nodes and one apart (#3185): a is yes with 0.25, and b always equals a. The window's test is
 * {@code ImpossibleFindingsWindowTest}. When floats run out depends on the core, so here the numbers are lost by hand.
 */
public class FindingsCheckTest {

	private final ProbabilisticNetwork net = new ProbabilisticNetwork("check");
	private final JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
	private ProbabilisticNode a, b, apart;

	@Before
	public void setUp() throws Exception {
		a = node("a");
		b = node("b");
		apart = node("apart");
		net.addEdge(new Edge(a, b));
		table(a, 0.25f, 0.75f);
		table(b, 1, 0, 0, 1);
		table(apart, 0.5f, 0.5f);
		algorithm.setNetwork(net);
		algorithm.run();
	}

	private ProbabilisticNode node(String name) {
		ProbabilisticNode n = new ProbabilisticNode();
		n.setName(name);
		n.appendState("yes");
		n.appendState("no");
		n.getProbabilityFunction().addVariable(n);
		net.addNode(n);
		return n;
	}

	private static void table(ProbabilisticNode n, float... cells) {
		PotentialTable t = n.getProbabilityFunction();
		for (int i = 0; i < cells.length; i++) {
			t.setValue(i, cells[i]);
		}
	}

	private static void shows(ProbabilisticNode n, double yes, double no) {
		assertArrayEquals(n.getName(), new double[] { yes, no }, new double[] { n.getMarginalAt(0), n.getMarginalAt(1) }, 1e-6);
	}

	@Test
	public void findingsWithAnAnswerAreLeftAlone() {
		b.addFinding(0);
		algorithm.propagate();
		assertEquals(Outcome.ANSWERED, FindingsCheck.check(algorithm, net, null));
		shows(a, 1, 0);
	}

	@Test
	public void impossibleFindingsStayAndTheOtherNodesShowTheirPriors() {
		a.addFinding(0);
		b.addFinding(1);
		algorithm.propagate();
		assertEquals(Outcome.IMPOSSIBLE, FindingsCheck.check(algorithm, net, null));
		shows(a, 1, 0);
		shows(b, 0, 1);
		shows(apart, 0.5, 0.5);
		assertEquals(0, a.getEvidence());
		assertEquals(1, b.getEvidence());
	}

	/** Without the kind of the finding, "b is not no" with a = yes would read as impossible, and "b is not yes" as possible. */
	@Test
	public void aFindingCanRuleOutAState() {
		a.addFinding(0);
		b.addFinding(0, true);
		assertEquals(Collections.<Node>singleton(b), FindingsCheck.negativeFindings(net));
		algorithm.propagate();
		assertEquals(Outcome.IMPOSSIBLE, FindingsCheck.check(algorithm, net, Collections.<Node>singleton(b)));
		shows(b, 0, 1);
		assertEquals(Double.NEGATIVE_INFINITY, LogPosterior.of(net, a, Collections.<Node>singleton(b)).logWeight, 0);
		assertEquals(Math.log(0.25), LogPosterior.of(net, a).logWeight, 1e-9);
	}

	/** Possible findings whose numbers are lost are not called impossible. */
	@Test
	public void lostNumbersOfPossibleFindingsAreTooImprobable() {
		for (float lost : new float[] { 0, Float.NaN }) {
			b.addFinding(0);
			algorithm.propagate();
			a.setMarginalAt(0, lost);
			a.setMarginalAt(1, lost);
			assertEquals(Outcome.TOO_IMPROBABLE, FindingsCheck.check(algorithm, net, null));
			shows(a, 0.25, 0.75);
			shows(b, 1, 0);
		}
	}

	/** Zeros of an algorithm that has no junction tree, such as a sampler, say nothing about the findings. */
	@Test
	public void otherAlgorithmsAreNotJudged() {
		a.setMarginalAt(0, 0);
		a.setMarginalAt(1, 0);
		assertEquals(Outcome.ANSWERED, FindingsCheck.check(null, net, null));
		assertTrue(a.getMarginalAt(0) == 0 && a.getMarginalAt(1) == 0);
	}
}
