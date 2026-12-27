package unbbayes.simulation.likelihoodweighting;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Evidence that leaves more than one state open (#4260): "<b>not</b> this state", and uncertain evidence with a number for each
 * state. Likelihood weighting took the excluded state, or the first one, for the observed one. The answers are compared with
 * those of the junction tree.
 */
public class OpenEvidenceTest {

	/** More than four standard errors for the samples below. */
	private static final double TOLERANCE = 0.02;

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

	private static LikelihoodWeightingInference first(ProbabilisticNetwork network, int samples) {
		LikelihoodWeightingInference algorithm = new LikelihoodWeightingInference(network, samples);
		((LikelihoodWeightingSampling) algorithm.getLikelihoodWeightingSampler()).setRandom(new Random(4260));
		return algorithm;
	}

	@Test
	public void likelihoodWeighting() throws Exception {
		assertAll(network -> first(network, 50000));
	}

	/** Without counts its tables stay as they are, so the junction tree has the right answer. */
	@Test
	public void secondOrderLikelihoodWeighting() throws Exception {
		assertAll(network -> secondOrder());
	}

	private static SecondOrderLikelihoodWeighting secondOrder() {
		SecondOrderLikelihoodWeighting algorithm = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting.getAlgorithmInstance();
		algorithm.setNumTrialsHyperParam(1); // the nodes show the last round
		algorithm.setNTrials(50000);
		((LikelihoodWeightingSampling) algorithm.getLikelihoodWeightingSampler()).setRandom(new Random(4260));
		return algorithm;
	}

	private static final float[] BY_TWO_STATES = { .9f, .1f, .2f, .3f, .4f, .8f };
	private static final float[] BY_THREE_STATES = { .9f, .1f, .2f, .3f, .4f, .5f, .1f, .8f, .3f };

	/** The numbers on B are others for each state of a node that is sampled before it (A), or after it (C). */
	@Test
	public void uncertainEvidenceThatDependsOnAnotherNode() throws Exception {
		List<Findings> cases = Arrays.asList(
				(a, b, c) -> b.addLikeliHood(BY_THREE_STATES.clone(), Arrays.asList((INode) a)),
				(a, b, c) -> b.addLikeliHood(BY_TWO_STATES.clone(), Arrays.asList((INode) c)));
		for (Findings findings : cases) {
			ProbabilisticNetwork network = network();
			assertAsJunctionTree(first(network, 50000), network, findings);
			network = network();
			assertAsJunctionTree(secondOrder(), network, findings);
		}
	}

	/** On two other nodes at once. The junction tree can't take this one, so the answer is worked out from the tables. */
	@Test
	public void uncertainEvidenceThatDependsOnTwoNodes() throws Exception {
		float[] numbers = { .9f, .1f, .2f, .3f, .4f, .5f, .1f, .8f, .1f, .7f, .2f, .6f, .3f, .3f, .9f, .05f, .6f, .35f };
		ProbabilisticNetwork network = network();
		answer(first(network, 50000), network, (a, b, c) -> b.addLikeliHood(numbers, Arrays.asList((INode) c, (INode) a)));
		double[][] expected = { new double[3], new double[3], new double[2] };
		double total = 0;
		for (int a = 0; a < 3; a++) {
			for (int b = 0; b < 3; b++) {
				for (int c = 0; c < 2; c++) {
					double share = table(network, "A", a) * table(network, "B", b + 3 * a) * table(network, "C", c + 2 * b)
							* numbers[b + 3 * (c + 2 * a)];
					expected[0][a] += share;
					expected[1][b] += share;
					expected[2][c] += share;
					total += share;
				}
			}
		}
		for (int i = 0; i < 3; i++) {
			ProbabilisticNode node = (ProbabilisticNode) network.getNode("" + "ABC".charAt(i));
			for (int state = 0; state < node.getStatesSize(); state++) {
				assertEquals(node + " " + state, expected[i][state] / total, node.getMarginalAt(state), TOLERANCE);
			}
		}
	}

	private static double table(ProbabilisticNetwork network, String node, int cell) {
		return ((ProbabilisticNode) network.getNode(node)).getProbabilityFunction().getValue(cell);
	}

	/** No state is left, so every sample has the weight 0, and the program says so as for other impossible evidence. */
	@Test
	public void impossibleFindingsAreRefused() throws Exception {
		List<Findings> cases = Arrays.asList(
				(a, b, c) -> c.addLikeliHood(new float[] { 1, 0 }),
				(a, b, c) -> c.addFinding(1, true));
		ProbabilisticNetwork network = null;
		for (Findings findings : cases) {
			network = network();
			try {
				answer(first(network, 1000), network, (a, b, c) -> {
					b.addFinding(2);
					findings.enter(a, b, c);
				});
				fail("P(C = s0 | B = s2) = 0");
			} catch (IllegalStateException e) {
				assertEquals(SampleWeights.refusal().getMessage(), e.getMessage());
			}
		}
		assertTrue(((ProbabilisticNode) network.getNode("C")).isNegativeFinding());
	}
}
