package unbbayes.evaluation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.OutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/**
 * Checks that the sampling evaluations ({@link FastMCApproximateEvaluation},
 * {@link FastLWApproximateEvaluation} and {@link MemoryEfficientApproximateEvaluation})
 * estimate the confusion matrices of {@link ExactEvaluation} without bias (#56, #61), and that
 * their {@link AEvaluation#getError()} is the standard error of the PCC.
 * <p>
 * Each entry CM[i][j] of an estimate is a mean, over the trials whose sampled target state is
 * j, of the exact posterior P(T=i | evidence of that trial). The values averaged lie in [0, 1],
 * so the standard error of an entry is at most 0.5 / sqrt(N_j), where N_j is about
 * sampleSize * P(T=j). The comparisons below allow {@link #STANDARD_ERRORS} of that bound for
 * the rarest target state, so the tolerance follows from the sample size instead of being
 * picked to make a run pass. (With no findings in the network the likelihood weighting
 * sample is a forward sample with unit weights.)
 */
@RunWith(Parameterized.class)
public class SamplingEvaluationTest {

	/** Seed for every sample in this class: the issue number, chosen before any run. */
	private static final long SEED = 56L;

	/** Number of worst-case standard errors allowed between an estimate and the exact value. */
	static final double STANDARD_ERRORS = 4;

	/** Creates the evaluation under test. */
	interface Factory {
		AEvaluation create(int sampleSize, long seed);
	}

	@Parameters(name = "{0}")
	public static Collection<Object[]> evaluations() {
		return Arrays.asList(new Object[][] {
			{ "FastMC", (Factory) FastMCApproximateEvaluation::new },
			{ "FastLW", (Factory) FastLWApproximateEvaluation::new },
			{ "MemoryEfficient", (Factory) MemoryEfficientApproximateEvaluation::new },
		});
	}

	@Parameter(0)
	public String name;

	@Parameter(1)
	public Factory factory;

	/**
	 * Minimal reproduction of #56 and #61. The evidence E has 100 equally likely states and does
	 * not depend on the target T, so every posterior P(T | e) is the prior (1/2, 1/2) and the
	 * exact confusion matrix has 0.5 in every entry (PCC 0.5). With 50 trials nearly every
	 * sampled evidence state is seen once, and the old estimators, which took P(T | e) from the
	 * same trials they then classified, put most of them in their own class: with this seed
	 * they gave cm[0][0] = 0.87 instead of 0.5. Since the posterior is now exact, every trial
	 * adds exactly 0.5 and the estimate equals the exact value whatever the sample. For the
	 * same reason its standard error is 0.
	 */
	@Test
	public void testUninformativeEvidenceIsNotOptimistic() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("independent");
		ProbabilisticNode target = newNode(net, "T", 2);
		ProbabilisticNode evidence = newNode(net, "E", 100);
		net.addEdge(new Edge(target, evidence));
		fillUniform(target.getProbabilityFunction());
		fillUniform(evidence.getProbabilityFunction());

		ExactEvaluation exact = new ExactEvaluation();
		quietly(() -> exact.evaluate(net, list("T"), list("E"), true));
		assertEquals(0.5, exact.getEvidenceSetPCC(), 1e-6);

		AEvaluation approximate = factory.create(50, SEED);
		quietly(() -> approximate.evaluate(net, list("T"), list("E"), true));
		float[][] cm = approximate.getEvidenceSetCM();
		for (int i = 0; i < 2; i++) {
			for (int j = 0; j < 2; j++) {
				assertEquals("cm[" + i + "][" + j + "]", 0.5, cm[i][j], 1e-6);
			}
		}
		assertEquals(0.5, approximate.getEvidenceSetPCC(), 1e-6);
		assertEquals(0, approximate.getError(), 1e-6);
	}

	/**
	 * Checks getError() against a standard error known in closed form. T has 2 equally likely
	 * states and the evidence E reports T correctly with probability 0.8, so P(T=j | e) is 0.8
	 * when e = j and 0.2 otherwise. Given T = j it is 0.8 with probability 0.8 and 0.2 with
	 * probability 0.2: mean 0.68 (the exact PCC) and variance 0.6^2 * 0.8 * 0.2 = 0.0576. The
	 * PCC is the mean of the two diagonal entries, each a mean over about n/2 trials, so its
	 * standard error is sqrt(2 * 0.0576 / (n/2)) / 2 = 0.24 / sqrt(n). With n = 10,000 the
	 * estimated standard deviation of each column, and the split of trials between the columns,
	 * are each off by about 1%, so 5% is about 4 of their standard errors. The old getError()
	 * returned 1/sqrt(n), 4.2 times too large here.
	 */
	@Test
	public void testErrorIsTheStandardErrorOfThePCC() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("sensor");
		ProbabilisticNode target = newNode(net, "T", 2);
		ProbabilisticNode evidence = newNode(net, "E", 2);
		net.addEdge(new Edge(target, evidence));
		fillUniform(target.getProbabilityFunction());
		// P(E | T): E = T with probability 0.8 (symmetric, so the order of the cells is moot).
		PotentialTable table = evidence.getProbabilityFunction();
		table.setValue(0, 0.8f);
		table.setValue(1, 0.2f);
		table.setValue(2, 0.2f);
		table.setValue(3, 0.8f);

		int n = 10000;
		AEvaluation approximate = factory.create(n, SEED);
		quietly(() -> approximate.evaluate(net, list("T"), list("E"), true));
		assertEquals("PCC", 0.68, approximate.getEvidenceSetPCC(), STANDARD_ERRORS * 0.24 / Math.sqrt(n));
		double expected = 0.24 / Math.sqrt(n);
		assertEquals("standard error", expected, approximate.getError(), 0.05 * expected);
		assertTrue(approximate.getUnsampledTargetStates().isEmpty());
	}

	/**
	 * #69: a network with more configurations than fit in an int. A chain D0 -> ... -> D39 of
	 * binary nodes, each independent of its parent and uniform, then T, uniform and independent
	 * of D39, and E = T. T and E are sampled last, at positions 40 and 41, where the int index of
	 * the configuration used by {@link MemoryEfficientApproximateEvaluation} had overflowed to a
	 * factor of 0 (decoding it divided by 0). The posterior of T given E is certain, so the
	 * exact matrix is the identity and its PCC is 1, whatever the sample.
	 */
	@Test
	public void testConfigurationSpaceLargerThanInt() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("large");
		ProbabilisticNode previous = null;
		for (int i = 0; i < 40; i++) {
			ProbabilisticNode node = newNode(net, "D" + i, 2);
			if (previous != null) {
				net.addEdge(new Edge(previous, node));
			}
			fillUniform(node.getProbabilityFunction());
			previous = node;
		}
		ProbabilisticNode target = newNode(net, "T", 2);
		net.addEdge(new Edge(previous, target));
		fillUniform(target.getProbabilityFunction());
		ProbabilisticNode evidence = newNode(net, "E", 2);
		net.addEdge(new Edge(target, evidence));
		PotentialTable table = evidence.getProbabilityFunction();
		int[] coord = new int[2];
		for (int t = 0; t < 2; t++) {
			for (int e = 0; e < 2; e++) {
				coord[table.indexOfVariable(evidence)] = e;
				coord[table.indexOfVariable(target)] = t;
				table.setValue(coord, e == t ? 1f : 0f);
			}
		}

		AEvaluation approximate = factory.create(1000, SEED);
		quietly(() -> approximate.evaluate(net, list("T"), list("E"), true));
		assertCMEquals("evidence set", new float[][] { { 1, 0 }, { 0, 1 } },
				approximate.getEvidenceSetCM(), 1e-6);
		assertEquals(1, approximate.getEvidenceSetPCC(), 1e-6);
		assertTrue(approximate.getUnsampledTargetStates().isEmpty());
	}

	/**
	 * #73: an evidence node with more than 127 states. E has 200 states and reports T exactly,
	 * as state 150 when T = 0 and as state 199 when T = 1. The samplers stored states in a byte
	 * and drew them with a byte counter, so drawing state 150 read cdf[-128] and failed. The
	 * exact matrix is the identity.
	 */
	@Test
	public void testEvidenceWithMoreThan127States() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("many states");
		ProbabilisticNode target = newNode(net, "T", 2);
		ProbabilisticNode evidence = newNode(net, "E", 200);
		net.addEdge(new Edge(target, evidence));
		fillUniform(target.getProbabilityFunction());
		PotentialTable table = evidence.getProbabilityFunction();
		int[] coord = new int[2];
		for (int t = 0; t < 2; t++) {
			for (int e = 0; e < 200; e++) {
				coord[table.indexOfVariable(evidence)] = e;
				coord[table.indexOfVariable(target)] = t;
				table.setValue(coord, e == (t == 0 ? 150 : 199) ? 1f : 0f);
			}
		}

		ExactEvaluation exact = new ExactEvaluation();
		quietly(() -> exact.evaluate(net, list("T"), list("E"), true));
		float[][] identity = { { 1, 0 }, { 0, 1 } };
		assertCMEquals("exact", identity, exact.getEvidenceSetCM(), 1e-6);

		AEvaluation approximate = factory.create(500, SEED);
		quietly(() -> approximate.evaluate(net, list("T"), list("E"), true));
		assertCMEquals("evidence set", identity, approximate.getEvidenceSetCM(), 1e-6);
		assertEquals(1, approximate.getEvidenceSetPCC(), 1e-6);
		assertTrue(approximate.getUnsampledTargetStates().isEmpty());
	}

	/**
	 * #73: a node with more states than a sampled byte holds (256) cannot be sampled; the
	 * evaluation fails at once with an EvaluationException that names it, which the dialog shows.
	 */
	@Test
	public void testNodeWithMoreThan256StatesIsRejected() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("too many states");
		ProbabilisticNode target = newNode(net, "T", 2);
		ProbabilisticNode evidence = newNode(net, "Wide", 300);
		net.addEdge(new Edge(target, evidence));
		fillUniform(target.getProbabilityFunction());
		fillUniform(evidence.getProbabilityFunction());

		AEvaluation approximate = factory.create(100, SEED);
		try {
			quietly(() -> approximate.evaluate(net, list("T"), list("Wide"), true));
			fail("expected an EvaluationException");
		} catch (EvaluationException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("\"Wide\" has 300 states"));
		}
	}

	/**
	 * #69: a target state that is never sampled is reported. T is in its second state with
	 * probability 1e-6, so 50 trials miss it with probability 0.99995 (and with this seed). Its
	 * column of the matrix is then zeros and the standard error cannot be estimated (NaN), so
	 * the evaluation must say which state was missed, for the user to raise the sample size.
	 */
	@Test
	public void testNeverSampledTargetStateIsReported() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("rare");
		ProbabilisticNode target = newNode(net, "T", 2);
		ProbabilisticNode evidence = newNode(net, "E", 2);
		net.addEdge(new Edge(target, evidence));
		target.getProbabilityFunction().setValue(0, 1 - 1e-6f);
		target.getProbabilityFunction().setValue(1, 1e-6f);
		fillUniform(evidence.getProbabilityFunction());

		AEvaluation approximate = factory.create(50, SEED);
		quietly(() -> approximate.evaluate(net, list("T"), list("E"), false));
		assertEquals(list("T1"), approximate.getUnsampledTargetStates());
		float[][] cm = approximate.getEvidenceSetCM();
		assertEquals(0, cm[0][1], 0);
		assertEquals(0, cm[1][1], 0);
		assertTrue(Float.isNaN(approximate.getError()));
	}

	/**
	 * WetGrass, every metric (evidence set, individual and marginal confusion matrices),
	 * 100,000 trials against {@link ExactEvaluation}.
	 */
	@Test
	public void testMatchesExactEvaluationOnWetGrass() throws Exception {
		assertMatchesExact("src/test/resources/testCases/evaluation/WetGrass.xml", "Springler",
				list("Cloudy", "Rain", "Wet"), 100000);
	}

	/**
	 * Asia (chest clinic), target "Has bronchitis" from four of the other nodes, every metric,
	 * 100,000 trials against {@link ExactEvaluation}.
	 */
	@Test
	public void testMatchesExactEvaluationOnAsia() throws Exception {
		assertMatchesExact("src/test/resources/testCases/asia.net", "B",
				list("A", "S", "X", "D"), 100000);
	}

	private void assertMatchesExact(String netFile, String targetName, List<String> evidenceNames,
			int sampleSize) throws Exception {
		List<String> targetNames = list(targetName);

		ExactEvaluation exact = new ExactEvaluation();
		quietly(() -> exact.evaluate(load(netFile), targetNames, evidenceNames, false));

		ProbabilisticNetwork net = load(netFile);
		AEvaluation approximate = factory.create(sampleSize, SEED);
		quietly(() -> approximate.evaluate(net, targetNames, evidenceNames, false));

		double delta = STANDARD_ERRORS * 0.5 / Math.sqrt(sampleSize * minPrior(net, targetName));

		assertCMEquals("evidence set", exact.getEvidenceSetCM(), approximate.getEvidenceSetCM(), delta);
		assertEquals("PCC", exact.getEvidenceSetPCC(), approximate.getEvidenceSetPCC(), delta);
		for (int k = 0; k < evidenceNames.size(); k++) {
			EvidenceEvaluation e = exact.getEvidenceEvaluationList().get(k);
			EvidenceEvaluation a = approximate.getEvidenceEvaluationList().get(k);
			assertEquals(e.getName(), a.getName());
			assertCMEquals(e.getName() + " individual", e.getIndividualLCM(), a.getIndividualLCM(), delta);
			assertCMEquals(e.getName() + " marginal", e.getMarginalCM(), a.getMarginalCM(), delta);
			assertEquals(e.getName() + " individual PCC", e.getIndividualPCC(), a.getIndividualPCC(), delta);
			assertEquals(e.getName() + " marginal PCC", e.getMarginalPCC(), a.getMarginalPCC(), delta);
		}
	}

	/** @return the smallest prior marginal of the node, in the compiled network without findings. */
	static double minPrior(ProbabilisticNetwork net, String nodeName) throws Exception {
		net.compile();
		TreeVariable node = (TreeVariable) net.getNode(nodeName);
		double min = 1;
		for (int i = 0; i < node.getStatesSize(); i++) {
			min = Math.min(min, node.getMarginalAt(i));
		}
		return min;
	}

	static void assertCMEquals(String what, float[][] expected, float[][] actual, double delta) {
		assertEquals(what + " size", expected.length, actual.length);
		for (int i = 0; i < expected.length; i++) {
			for (int j = 0; j < expected.length; j++) {
				assertEquals(what + " cm[" + i + "][" + j + "]", expected[i][j], actual[i][j], delta);
			}
		}
	}

	/** A very small sample gives results; its progress was counted in steps of 0, and the run ended in "/ by zero" (#3939). */
	@Test
	public void testVerySmallSample() throws Exception {
		for (int sampleSize : new int[] { 1, 2, 3, 10, 20 }) {
			ProbabilisticNetwork net = new ProbabilisticNetwork("small");
			ProbabilisticNode target = newNode(net, "T", 2);
			ProbabilisticNode evidence = newNode(net, "E", 2);
			net.addEdge(new Edge(target, evidence));
			fillUniform(target.getProbabilityFunction());
			fillUniform(evidence.getProbabilityFunction());

			AEvaluation approximate = factory.create(sampleSize, SEED);
			quietly(() -> approximate.evaluate(net, list("T"), list("E"), false));

			if (sampleSize == 1) { // one of the two states can't have been sampled: the usual warning and no error estimate
				assertEquals(1, approximate.getUnsampledTargetStates().size());
				assertTrue(Float.isNaN(approximate.getError()));
			} else if (approximate.getUnsampledTargetStates().isEmpty()) { // every posterior is 1/2, so the sample doesn't matter
				assertEquals(0.5, approximate.getEvidenceSetPCC(), 1e-6);
			}
		}
	}

	private static ProbabilisticNode newNode(ProbabilisticNetwork net, String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState(name + i);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void fillUniform(PotentialTable table) {
		int states = table.getVariableAt(0).getStatesSize();
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, 1f / states);
		}
	}

	static ProbabilisticNetwork load(String file) throws Exception {
		if (file.endsWith(".net")) {
			return (ProbabilisticNetwork) new NetIO().load(new java.io.File(file));
		}
		return (ProbabilisticNetwork) new unbbayes.io.XMLBIFIO().load(new java.io.File(file));
	}

	static List<String> list(String... names) {
		return new ArrayList<String>(Arrays.asList(names));
	}

	interface Action {
		void run() throws Exception;
	}

	/** Runs the action without the evaluations' timing output on System.out. */
	static void quietly(Action action) throws Exception {
		PrintStream out = System.out;
		System.setOut(new PrintStream(OutputStream.nullOutputStream()));
		try {
			action.run();
		} finally {
			System.setOut(out);
		}
	}
}
