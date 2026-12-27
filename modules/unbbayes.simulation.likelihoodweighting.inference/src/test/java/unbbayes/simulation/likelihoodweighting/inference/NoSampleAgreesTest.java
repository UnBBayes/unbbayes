package unbbayes.simulation.likelihoodweighting.inference;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.SampleWeights;
import unbbayes.simulation.likelihoodweighting.SecondOrderLikelihoodWeighting;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Evidence that no sample agrees with (#4153): both algorithms showed NaN, or 1 for two findings that can't be true together,
 * without a message.
 */
@RunWith(Parameterized.class)
public class NoSampleAgreesTest {

	private static final int SAMPLES = 200;

	private static final int ROUNDS = 3;

	@Parameters(name = "second order: {0}")
	public static List<Object[]> algorithms() {
		return Arrays.asList(new Object[] { false }, new Object[] { true });
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final boolean isSecondOrder;

	private Locale before;

	private ProbabilisticNetwork network;

	private ProbabilisticNode sick;

	private ProbabilisticNode test;

	private IInferenceAlgorithm algorithm;

	public NoSampleAgreesTest(boolean isSecondOrder) {
		this.isSecondOrder = isSecondOrder;
	}

	/** <i>Sick</i> (yes 0.1, no 0.9) and its child <i>Test</i>, which is never positive. */
	@Before
	public void compile() throws Exception {
		before = ResourceController.newInstance().getDefaultLocale();
		ResourceController.newInstance().setDefaultLocale(Locale.ENGLISH);
		network = new ProbabilisticNetwork("sick");
		sick = node("Sick", "yes", "no");
		test = node("Test", "positive", "negative");
		network.addEdge(new Edge(sick, test));
		fill(sick, 0.1f, 0.9f);
		fill(test, 0, 1, 0, 1);
		useSampler(new LikelihoodWeightingSampling());
		algorithm.run();
		assertEquals("an answer without evidence", 1, sick.getMarginalAt(0) + sick.getMarginalAt(1), 1e-5);
	}

	@After
	public void restoreLanguage() {
		ResourceController.newInstance().setDefaultLocale(before);
	}

	private ProbabilisticNode node(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	private static void fill(ProbabilisticNode node, float... numbers) {
		PotentialTable table = node.getProbabilityFunction();
		assertEquals(numbers.length, table.tableSize());
		for (int cell = 0; cell < numbers.length; cell++) {
			table.setValue(cell, numbers[cell]);
		}
	}

	private void useSampler(LikelihoodWeightingSampling sampler) {
		sampler.setRandom(new Random(4153));
		if (isSecondOrder) {
			SecondOrderLikelihoodWeighting secondOrder = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting.getAlgorithmInstance();
			secondOrder.setNTrials(SAMPLES);
			secondOrder.setNumTrialsHyperParam(ROUNDS);
			secondOrder.setLikelihoodWeightingSampler(sampler);
			algorithm = secondOrder;
		} else {
			LikelihoodWeightingInference firstOrder = new LikelihoodWeightingInference();
			firstOrder.setNTrials(SAMPLES);
			firstOrder.setLikelihoodWeightingSampler(sampler);
			algorithm = firstOrder;
		}
		algorithm.setNetwork(network);
	}

	private String refusal() {
		try {
			algorithm.propagate();
		} catch (IllegalStateException e) {
			return e.getMessage();
		}
		fail("no message for evidence that is impossible");
		return null;
	}

	private void write(File file) throws Exception {
		if (isSecondOrder) {
			((SecondOrderLikelihoodWeighting) algorithm).backupSamplesToFile(file);
		} else {
			((LikelihoodWeightingInference) algorithm).backupSamplesToFile(file);
		}
	}

	private static float[] numbers(ProbabilisticNode node) {
		return new float[] { node.getMarginalAt(0), node.getMarginalAt(1) };
	}

	private void assertNoNumbers() {
		for (Node node : network.getNodes()) {
			assertArrayEquals(node.getName(), new float[2], numbers((ProbabilisticNode) node), 0);
			assertTrue(node.getName(), ((ProbabilisticNode) node).isWithoutAnswer());
			assertNull(node.getName(), node.getMean());
			assertNull(node.getName(), node.getStandardDeviation());
		}
		assertNull(network.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME));
	}

	@Test
	public void impossibleEvidenceIsRefusedAndLeavesNoNumbers() {
		test.addFinding(0);
		assertEquals("The evidence is impossible, or too unlikely for this number of samples, so there is no answer. "
				+ "Use more samples, or the junction tree algorithm, which can tell the two apart.", refusal());
		assertNoNumbers();
		assertTrue("the finding stays entered", test.hasEvidence());
	}

	@Test
	public void theMessageIsInPortugueseToo() {
		ResourceController.newInstance().setDefaultLocale(new Locale("pt", "BR"));
		test.addFinding(0);
		assertEquals("As evid\u00eancias s\u00e3o imposs\u00edveis, ou improv\u00e1veis demais para este n\u00famero de amostras, e por isso "
				+ "n\u00e3o h\u00e1 resposta. Use mais amostras, ou o algoritmo da \u00e1rvore de jun\u00e7\u00e3o, que distingue os dois casos.",
				refusal());
	}

	/** Every node has a finding, so no node was calculated and there wasn't even a NaN: both showed 1. */
	@Test
	public void twoFindingsThatCannotBeTrueShowNoOnes() {
		sick.addFinding(0);
		test.addFinding(0);
		refusal();
		assertNoNumbers();
	}

	@Test
	public void runRefusesToo() {
		test.addFinding(0);
		try {
			algorithm.run();
			fail("no message");
		} catch (IllegalStateException e) {
			assertNoNumbers();
		}
	}

	@Test
	public void evidenceThatIsPossibleAfterwardsHasItsAnswer() {
		sick.addFinding(0);
		test.addFinding(0);
		refusal();
		test.addFinding(1);
		algorithm.propagate();
		assertArrayEquals("Sick kept its finding", new float[] { 1, 0 }, numbers(sick), 0);
		assertArrayEquals(new float[] { 0, 1 }, numbers(test), 0);

		test.addFinding(0);
		refusal();
		algorithm.reset();
		assertEquals(0.1, sick.getMarginalAt(0), 0.1);
		assertArrayEquals(new float[] { 0, 1 }, numbers(test), 0);
	}

	/** P(Sick = yes) = 0.1 &middot; 0.2 / (0.1 &middot; 0.2 + 0.9 &middot; 0.8). Within more than four standard errors, for so few samples. */
	private void assertUncertainAnswer() {
		assertArrayEquals(new float[] { 0.027f, 0.973f }, numbers(sick), 0.05f);
	}

	/** Evidence that is impossible takes the numbers away; the next answer brings them back. */
	@Test
	public void anUncertainFindingShowsNumbersAgain() {
		sick.addLikeliHood(new float[] { 0.2f, 0.8f });
		algorithm.propagate();
		assertUncertainAnswer();
		assertFalse(sick.isWithoutAnswer());
		for (int time = 0; time < 2; time++) { // a second refusal doesn't take the numbers of the first one away
			test.addFinding(0);
			refusal();
			assertNoNumbers();
			refusal();
			test.addFinding(1);
			algorithm.propagate();
			assertUncertainAnswer();
			assertArrayEquals(new float[] { 0, 1 }, numbers(test), 0);
		}
	}

	/** The finding can come after the refusal, when the node has no numbers any more. */
	@Test
	public void anUncertainFindingAfterTheRefusalShowsNumbersToo() {
		test.addFinding(0);
		refusal();
		sick.addLikeliHood(new float[] { 0.2f, 0.8f });
		test.addFinding(1);
		algorithm.propagate();
		assertUncertainAnswer();
	}

	@Test
	public void theTablesStayAsTheyWere() {
		test.addFinding(0);
		refusal();
		assertEquals(0.1f, sick.getProbabilityFunction().getValue(0), 0);
		assertEquals(0f, test.getProbabilityFunction().getValue(0), 0);
	}

	@Test
	public void noSamplesAreWrittenToAFile() throws Exception {
		test.addFinding(0);
		String message = refusal();
		File file = new File(folder.getRoot(), "samples.txt");
		try {
			write(file);
			fail("samples of weight 0 were written");
		} catch (IllegalStateException e) {
			assertEquals(message, e.getMessage());
		}
		assertFalse("an empty file", file.exists());
	}

	/** One sample is enough. In the second-order algorithm it is in the middle round; the two rounds without one don't count. */
	@Test
	public void oneSampleThatAgreesIsAnAnswer() throws Exception {
		OneWeight sampler = new OneWeight(isSecondOrder ? 2 : 1);
		useSampler(sampler);
		algorithm.propagate();
		assertEquals(isSecondOrder ? ROUNDS : 1, sampler.rounds);
		float[] ofTheSample = sampler.sickState == 0 ? new float[] { 1, 0 } : new float[] { 0, 1 };
		assertArrayEquals(ofTheSample, numbers(sick), 0);
		if (isSecondOrder) {
			assertEquals(ofTheSample[0], sick.getMean()[0], 0);
			assertEquals(ofTheSample[1], sick.getMean()[1], 0);
			assertNotNull(network.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME));
		} else {
			File file = new File(folder.getRoot(), "samples.txt");
			write(file);
			assertEquals("the names, and the one sample for all", 1 + SAMPLES,
					Files.readAllLines(file.toPath(), StandardCharsets.UTF_8).size());
		}
	}

	@Test
	public void normalizingZerosChangesNothing() {
		float[] zeros = new float[2];
		try {
			SampleWeights.normalize(zeros);
			fail("divided by 0");
		} catch (IllegalStateException e) {
			assertArrayEquals(new float[2], zeros, 0);
		}
		float[] numbers = { 1, 3 };
		SampleWeights.normalize(numbers);
		assertArrayEquals(new float[] { 0.25f, 0.75f }, numbers, 0);
	}

	/** Gives the last sample of one round a very small weight, and all others 0. */
	private static class OneWeight extends LikelihoodWeightingSampling {

		private final int roundWithAnswer;

		private int rounds;

		private int sickState;

		OneWeight(int roundWithAnswer) {
			this.roundWithAnswer = roundWithAnswer;
		}

		@Override
		public void start(ProbabilisticNetwork pn, int nTrials, long timeMillis) {
			super.start(pn, nTrials, timeMillis);
			float[] weights = new float[nTrials];
			if (++rounds == roundWithAnswer) {
				weights[nTrials - 1] = 1e-30f;
				sickState = getSampledStatesMatrix()[nTrials - 1][getSamplingNodeOrderQueue().indexOf(pn.getNode("Sick"))];
			}
			setFullStatesSetWeight(weights);
		}
	}
}
