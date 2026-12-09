package unbbayes.evaluation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static unbbayes.evaluation.SamplingEvaluationTest.list;
import static unbbayes.evaluation.SamplingEvaluationTest.quietly;

import java.io.File;
import java.util.List;

import org.junit.Test;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * #840: {@link ExactEvaluation#computeCM(List, List)} compiled the network three times per row
 * of its table (P(T|E), P(E) and P(T) each started with a compilation). It now compiles once,
 * propagates each evidence combination once from the compiled state, and takes P(E) from the
 * normalisation constant of that propagation.
 * <p>
 * These tests check that it compiles once per confusion matrix, that its matrices agree with the
 * old row-by-row computation (kept below as {@link PerRowExactEvaluation}), also when some
 * evidence combinations are impossible, and that it leaves the network without evidence.
 * P(E) now comes from a different float computation (the product of the clique normalisation
 * factors instead of a chain of marginals), so the matrices agree to float rounding, not bit for
 * bit: {@link #DELTA} is 1e-6, while the largest difference measured on these networks and on
 * AirID is 3.2e-6 on a 0.7 entry after summing 1,000s of products, i.e. a few float ulps.
 */
public class ExactEvaluationCompileOnceTest {

	/**
	 * Largest difference allowed between the new and the old computation of a confusion matrix
	 * entry. The entries are sums of products of floats; P(E) is computed differently (see the
	 * class comment), so they differ by float rounding only.
	 */
	private static final float DELTA = 1e-6f;

	private static final String WET_GRASS = "src/test/resources/testCases/evaluation/WetGrass.xml";

	/** One compilation per confusion matrix, instead of three per row. */
	@Test
	public void testCompilesOncePerConfusionMatrix() throws Exception {
		CountingNetwork net = newDeterministicNetwork();
		quietly(() -> new ExactEvaluation().evaluate(net, list("T"), list("A", "B", "C"), true));
		assertEquals("evidence set only", 1, net.compilations);

		net.compilations = 0;
		quietly(() -> new ExactEvaluation().evaluate(net, list("T"), list("A", "B", "C"), false));
		// the set's matrix, then for each of the 3 evidence nodes its individual and marginal ones
		assertEquals("evidence set, individual and marginal", 1 + 2 * 3, net.compilations);
	}

	/** Same matrices as the row-by-row computation, on WetGrass, for every subset evaluated. */
	@Test
	public void testSameMatricesAsPerRowOnWetGrass() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new XMLBIFIO().load(new File(WET_GRASS));
		assertSameMatrices(net, "Springler", list("Cloudy", "Rain", "Wet"));
	}

	/**
	 * Same matrices as the row-by-row computation when some evidence combinations are
	 * impossible (A and B both copy T, so A != B has probability 0): their rows are zeros in both,
	 * and no NaN comes out.
	 */
	@Test
	public void testSameMatricesAsPerRowWithImpossibleEvidence() throws Exception {
		ProbabilisticNetwork net = newDeterministicNetwork();
		assertSameMatrices(net, "T", list("A", "B", "C"));
	}

	/** The network is left compiled and without evidence, as the last compilation used to leave it. */
	@Test
	public void testLeavesNetworkWithoutEvidence() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new XMLBIFIO().load(new File(WET_GRASS));
		net.compile();
		TreeVariable target = (TreeVariable) net.getNode("Springler");
		float prior = target.getMarginalAt(0);

		quietly(() -> new ExactEvaluation().evaluate(net, list("Springler"), list("Cloudy", "Rain", "Wet"), true));

		for (Node node : net.getNodes()) {
			assertFalse(node.getName(), ((TreeVariable) node).hasEvidence());
		}
		assertEquals(prior, target.getMarginalAt(0), 0f);
	}

	private static void assertSameMatrices(ProbabilisticNetwork net, String target, List<String> evidence)
			throws Exception {
		ExactEvaluation exact = new ExactEvaluation();
		quietly(() -> exact.evaluate(net, list(target), evidence, false));
		PerRowExactEvaluation perRow = new PerRowExactEvaluation();
		quietly(() -> perRow.evaluate(net, list(target), evidence, false));

		assertSameMatrix("evidence set", perRow.getEvidenceSetCM(), exact.getEvidenceSetCM());
		assertEquals(perRow.getEvidenceSetPCC(), exact.getEvidenceSetPCC(), DELTA);
		for (int i = 0; i < evidence.size(); i++) {
			EvidenceEvaluation expected = perRow.getEvidenceEvaluationList().get(i);
			EvidenceEvaluation actual = exact.getEvidenceEvaluationList().get(i);
			assertSameMatrix("individual " + expected.getName(), expected.getIndividualLCM(), actual.getIndividualLCM());
			assertSameMatrix("marginal " + expected.getName(), expected.getMarginalCM(), actual.getMarginalCM());
		}
	}

	private static void assertSameMatrix(String name, float[][] expected, float[][] actual) {
		assertEquals(name, expected.length, actual.length);
		for (int i = 0; i < expected.length; i++) {
			for (int j = 0; j < expected[i].length; j++) {
				assertFalse(name + " [" + i + "][" + j + "] is NaN", Float.isNaN(actual[i][j]));
				assertEquals(name + " [" + i + "][" + j + "]", expected[i][j], actual[i][j], DELTA);
			}
		}
	}

	/**
	 * T (0.3, 0.7); A and B are exact copies of T; C reports T correctly with probability 0.8.
	 * Evidence with A != B is impossible.
	 */
	private static CountingNetwork newDeterministicNetwork() throws Exception {
		CountingNetwork net = new CountingNetwork();
		ProbabilisticNode t = newNode(net, "T");
		setValues(t, 0.3f, 0.7f);
		// child tables: the child's state varies fastest, then the parent's
		setValues(newChild(net, "A", t), 1f, 0f, 0f, 1f);
		setValues(newChild(net, "B", t), 1f, 0f, 0f, 1f);
		setValues(newChild(net, "C", t), 0.8f, 0.2f, 0.2f, 0.8f);
		return net;
	}

	private static ProbabilisticNode newNode(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState(name + "0");
		node.appendState(name + "1");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static ProbabilisticNode newChild(ProbabilisticNetwork net, String name, ProbabilisticNode parent)
			throws Exception {
		ProbabilisticNode child = newNode(net, name);
		net.addEdge(new Edge(parent, child));
		return child;
	}

	private static void setValues(ProbabilisticNode node, float... values) {
		PotentialTable table = node.getProbabilityFunction();
		assertEquals(node.getName(), values.length, table.tableSize());
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	/** Counts the calls to {@link #compile()}. */
	private static class CountingNetwork extends ProbabilisticNetwork {
		int compilations;

		CountingNetwork() {
			super("counting");
		}

		@Override
		public void compile() throws Exception {
			compilations++;
			super.compile();
		}
	}

	/**
	 * The computation before #840, kept as the reference: for each row it calls
	 * {@link #getProbTargetGivenEvidence(int[])}, {@link #getEvidencesJointProbability(int[])}
	 * and {@link #getTargetPriorProbability(int)}, each of which compiles the network.
	 */
	private static class PerRowExactEvaluation extends ExactEvaluation {
		@Override
		protected float[][] computeCM(List<String> targetNodeNameList, List<String> evidenceNodeNameList)
				throws EvaluationException {
			init(targetNodeNameList, evidenceNodeNameList);
			targetNode = targetNodeList[0];
			float[][] postTGivenE = new float[targetNode.getStatesSize()][evidenceStatesProduct];
			float[][] postEGivenT = new float[evidenceStatesProduct][targetNode.getStatesSize()];
			for (int row = 0; row < statesProduct; row++) {
				int[] states = getMultidimensionalCoord(row);
				int indexTarget = states[0];
				int indexEvidence = getEvidenceLinearCoord(states);
				float probTGivenE = getProbTargetGivenEvidence(states);
				postTGivenE[indexTarget][indexEvidence] = probTGivenE;
				int[] evidencesStates = new int[states.length - 1];
				for (int i = 0; i < evidencesStates.length; i++) {
					evidencesStates[i] = states[i + 1];
				}
				float probE = getEvidencesJointProbability(evidencesStates);
				float probT = getTargetPriorProbability(states[0]);
				postEGivenT[indexEvidence][indexTarget] = probTGivenE * probE / probT;
			}
			int n = targetNode.getStatesSize();
			float[][] cm = new float[n][n];
			for (int i = 0; i < n; i++) {
				for (int k = 0; k < evidenceStatesProduct; k++) {
					for (int j = 0; j < n; j++) {
						cm[i][j] += postTGivenE[i][k] * postEGivenT[k][j];
					}
				}
			}
			return cm;
		}
	}
}
