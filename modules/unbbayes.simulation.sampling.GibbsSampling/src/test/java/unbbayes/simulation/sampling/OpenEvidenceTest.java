package unbbayes.simulation.sampling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.text.MessageFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Evidence that leaves more than one state open (#4260): "<b>not</b> this state", and uncertain evidence with a number for each
 * state. Gibbs sampling took the excluded state, or the first one, for the observed one. The answers are compared with those of
 * the junction tree.
 */
public class OpenEvidenceTest {

	private static final double TOLERANCE = 0.03;

	/** Enters findings into the nodes A &rarr; B &rarr; C. */
	private interface Findings {
		void enter(ProbabilisticNode a, ProbabilisticNode b, ProbabilisticNode c);
	}

	private static ProbabilisticNode node(ProbabilisticNetwork network, String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("three");
		ProbabilisticNode a = node(network, "A", 3), b = node(network, "B", 3), c = node(network, "C", 2);
		network.addEdge(new Edge(a, b));
		network.addEdge(new Edge(b, c));
		a.getProbabilityFunction().setValues(new float[] { .5f, .3f, .2f });
		b.getProbabilityFunction().setValues(new float[] { .7f, .2f, .1f, .1f, .6f, .3f, .2f, .2f, .6f });
		c.getProbabilityFunction().setValues(new float[] { .9f, .1f, .5f, .5f, 0, 1 });
		return network;
	}

	private static ProbabilisticNetwork answer(IInferenceAlgorithm algorithm, ProbabilisticNetwork network, Findings findings) {
		algorithm.setNetwork(network);
		algorithm.run();
		findings.enter((ProbabilisticNode) network.getNode("A"), (ProbabilisticNode) network.getNode("B"), (ProbabilisticNode) network.getNode("C"));
		algorithm.propagate();
		return network;
	}

	private static void assertAsJunctionTree(IInferenceAlgorithm algorithm, ProbabilisticNetwork network, Findings findings) throws Exception {
		ProbabilisticNetwork exact = answer(new JunctionTreeAlgorithm(), network(), findings);
		answer(algorithm, network, findings);
		for (String name : new String[] { "A", "B", "C" }) {
			ProbabilisticNode expected = (ProbabilisticNode) exact.getNode(name), shown = (ProbabilisticNode) network.getNode(name);
			for (int state = 0; state < expected.getStatesSize(); state++) {
				assertEquals(name + " " + state, expected.getMarginalAt(state), shown.getMarginalAt(state), TOLERANCE);
			}
		}
	}

	private static void assertAll(Algorithm algorithm) throws Exception {
		List<Findings> cases = Arrays.asList(
				(a, b, c) -> a.addFinding(0, true),
				(a, b, c) -> b.addFinding(0, true),
				(a, b, c) -> c.addFinding(1, true), // leaves one state, which one of the parent's states can't give
				(a, b, c) -> { // two at once
					a.addFinding(0, true);
					b.addFinding(2, true);
				},
				(a, b, c) -> { // and with an observed state
					a.addFinding(0, true);
					c.addFinding(1);
				},
				(a, b, c) -> a.addLikeliHood(new float[] { .2f, .3f, .5f }),
				(a, b, c) -> b.addLikeliHood(new float[] { .2f, .3f, .5f }),
				(a, b, c) -> { // uncertain on two nodes, once with a state that is ruled out
					a.addLikeliHood(new float[] { .2f, .3f, .5f });
					b.addLikeliHood(new float[] { 0, .9f, .4f });
				},
				(a, b, c) -> { // all three kinds
					a.addFinding(0, true);
					b.addLikeliHood(new float[] { .2f, .3f, .5f });
					c.addFinding(1);
				});
		for (Findings findings : cases) {
			ProbabilisticNetwork network = network();
			assertAsJunctionTree(algorithm.create(network), network, findings);
		}
	}

	private interface Algorithm {
		IInferenceAlgorithm create(ProbabilisticNetwork network);
	}

	private static GibbsSampling gibbs(ProbabilisticNetwork network, int chains) {
		GibbsSampling algorithm = new GibbsSampling(network, 60000);
		algorithm.setChains(chains);
		algorithm.setRandom(new Random(4260));
		return algorithm;
	}

	@Test
	public void severalChains() throws Exception {
		assertAll(network -> gibbs(network, 4));
	}

	@Test
	public void oneChain() throws Exception {
		assertAll(network -> gibbs(network, 1));
	}

	/** The chains have no place for such numbers, so they say so instead of a wrong answer. */
	@Test
	public void uncertainEvidenceThatDependsOnAnotherNodeIsRefused() throws Exception {
		for (int chains : new int[] { 1, 4 }) {
			ProbabilisticNetwork network = network();
			try {
				answer(gibbs(network, chains), network, (a, b, c) -> b.addLikeliHood(new float[9], Arrays.asList((INode) a)));
				fail("the numbers depend on A");
			} catch (IllegalStateException e) {
				assertEquals(MessageFormat.format(GibbsSampling.resources().getString("gibbsDependentEvidence"), "B"), e.getMessage());
			}
		}
	}

	/** The excluded state can't be left out of the errors by mistake: the node is one that the chains still draw. */
	@Test
	public void theNodeHasAStandardError() throws Exception {
		ProbabilisticNetwork network = network();
		GibbsSampling algorithm = gibbs(network, 4);
		answer(algorithm, network, (a, b, c) -> b.addFinding(0, true));
		assertEquals(0, algorithm.getStandardError(network.getNode("B"), 0), 0);
		assertEquals(0.01, algorithm.getStandardError(network.getNode("B"), 1), 0.0099);
	}
}
