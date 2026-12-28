package unbbayes.simulation.likelihoodweighting.inference;

import static org.junit.Assert.assertEquals;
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
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.SampleWeights;
import unbbayes.simulation.likelihoodweighting.SecondOrderLikelihoodWeighting;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** When the sampling ends early, the answer comes from the samples that were drawn, and the user reads how many (#4259). */
@RunWith(Parameterized.class)
public class EarlyStopTest {

	private static final int ASKED = 200000;

	private static final int DRAWN = 20000;

	private static final int ROUNDS = 2;

	/** So short that the sampler stops after one sample, on every computer. */
	private static final long NO_TIME = -1;

	@Parameters(name = "second order: {0}")
	public static List<Object[]> algorithms() {
		return Arrays.asList(new Object[] { false }, new Object[] { true });
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final boolean isSecondOrder;

	private Locale before;

	private final ProbabilisticNetwork network = new ProbabilisticNetwork("sick");

	private ProbabilisticNode sick;

	private ProbabilisticNode test;

	private LikelihoodWeightingSampling sampler;

	private IInferenceAlgorithm algorithm;

	public EarlyStopTest(boolean isSecondOrder) {
		this.isSecondOrder = isSecondOrder;
	}

	/** <i>Sick</i> (yes 0.1, no 0.9) and its child <i>Test</i>, positive with 0.8 if sick and 0.4 if not. */
	@Before
	public void prepare() throws Exception {
		before = ResourceController.newInstance().getDefaultLocale();
		ResourceController.newInstance().setDefaultLocale(Locale.ENGLISH);
		sick = node("Sick");
		test = node("Test");
		network.addEdge(new Edge(sick, test));
		sick.getProbabilityFunction().setValues(new float[] { 0.1f, 0.9f });
		test.getProbabilityFunction().setValues(new float[] { 0.8f, 0.2f, 0.4f, 0.6f });
		use(new LikelihoodWeightingSampling());
	}

	@After
	public void restoreLanguage() {
		ResourceController.newInstance().setDefaultLocale(before);
	}

	private ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		node.initMarginalList();
		return node;
	}

	private void use(LikelihoodWeightingSampling newSampler) {
		sampler = newSampler;
		sampler.setRandom(new Random(4259));
		if (isSecondOrder) {
			SecondOrderLikelihoodWeighting secondOrder = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting.getAlgorithmInstance();
			secondOrder.setNTrials(ASKED / ROUNDS);
			secondOrder.setNumTrialsHyperParam(ROUNDS);
			secondOrder.setLikelihoodWeightingSampler(sampler);
			algorithm = secondOrder;
		} else {
			LikelihoodWeightingInference firstOrder = new LikelihoodWeightingInference();
			firstOrder.setNTrials(ASKED);
			firstOrder.setLikelihoodWeightingSampler(sampler);
			algorithm = firstOrder;
		}
		algorithm.setNetwork(network);
	}

	private void setTimeMillis(long time) {
		if (isSecondOrder) {
			((SecondOrderLikelihoodWeighting) algorithm).setTimeMillis(time);
		} else {
			((LikelihoodWeightingInference) algorithm).setTimeMillis(time);
		}
	}

	/** A listener ends each round, so that it doesn't depend on the computer how many samples there are. */
	private void stopEarly() {
		int each = isSecondOrder ? DRAWN / ROUNDS : DRAWN;
		sampler.addSampleGenerationListener((from, number) -> number < each - 1);
	}

	@Test
	public void theAnswerComesFromTheSamplesThatWereDrawn() {
		stopEarly();
		algorithm.run();
		assertEquals("0.91 before", 0.1, sick.getMarginalAt(0), 0.02);
		test.addFinding(0);
		algorithm.propagate();
		assertEquals(0.08 / (0.08 + 0.36), sick.getMarginalAt(0), 0.02);
		assertEquals("Sampling stopped early, with 20,000 of 200,000 samples", algorithm.getStatusNotice().text());
		assertEquals("The numbers come from these samples, so they are less exact than you asked for.",
				algorithm.getStatusNotice().explanation());
	}

	@Test
	public void theTimeLimitIsSaid() {
		setTimeMillis(NO_TIME);
		algorithm.run();
		assertEquals("one sample", 1, sick.getMarginalAt(0) + sick.getMarginalAt(1), 0);
		assertTrue(sick.getMarginalAt(0) == 0 || sick.getMarginalAt(0) == 1);
		assertEquals("Sampling stopped after -0.001 seconds, with 1 of 200,000 samples", algorithm.getStatusNotice().text());

		setTimeMillis(600000);
		algorithm.run();
		assertNull("all samples", algorithm.getStatusNotice());
		assertEquals(0.1, sick.getMarginalAt(0), 0.01);
	}

	/** The table of Test says never, so no sample agrees: the samples that weren't drawn answered with 1. */
	@Test
	public void impossibleEvidenceIsRefusedAfterAnEarlyStopToo() {
		test.getProbabilityFunction().setValues(new float[] { 0, 1, 0, 1 });
		test.addFinding(0);
		stopEarly();
		try {
			algorithm.propagate();
			fail("an answer without a sample: " + sick.getMarginalAt(0));
		} catch (IllegalStateException e) {
			assertEquals(SampleWeights.refusal().getMessage(), e.getMessage());
		}
		assertNull(algorithm.getStatusNotice());
	}

	/** Our samplers complete the sample they are at; another one may not. */
	@Test
	public void noSampleInTimeIsRefused() {
		use(new LikelihoodWeightingSampling() {
			@Override
			public void start(ProbabilisticNetwork pn, int nTrials, long timeMillis) {
				super.start(pn, nTrials, timeMillis);
				keepDrawnSamples(0);
			}
		});
		setTimeMillis(NO_TIME);
		try {
			algorithm.run();
			fail("an answer without a sample");
		} catch (IllegalStateException e) {
			assertEquals("The time limit of -0.001 seconds was over before the first sample was complete, so there is no answer. "
					+ "Use another algorithm, such as the junction tree.", e.getMessage());
		}
		assertEquals(0, sick.getMarginalAt(0) + sick.getMarginalAt(1), 0);
	}

	/** The rows that weren't drawn were written as samples with every node in its first state. */
	@Test
	public void theFileHasTheSamplesThatWereDrawn() throws Exception {
		stopEarly();
		algorithm.run();
		File file = new File(folder.getRoot(), "samples.txt");
		if (isSecondOrder) {
			((SecondOrderLikelihoodWeighting) algorithm).backupSamplesToFile(file);
		} else {
			((LikelihoodWeightingInference) algorithm).backupSamplesToFile(file);
		}
		List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
		int inTheLastRound = isSecondOrder ? DRAWN / ROUNDS : DRAWN;
		assertEquals("the names, and one line for each sample", 1 + inTheLastRound, lines.size());
		long ill = lines.stream().skip(1).filter(line -> line.startsWith("yes")).count();
		assertEquals(0.1, ill / (double) inTheLastRound, 0.02);
	}

	@Test
	public void theTextsInBothLanguages() {
		assertEquals("Sampling stopped after 60 seconds, with 1,234,567 of 3,000,000 samples",
				SampleWeights.stoppedEarly(true, 60000, 1234567, 3000000).text());
		ResourceController.newInstance().setDefaultLocale(new Locale("pt", "BR"));
		assertEquals("A amostragem parou depois de 60 segundos. Amostras: 1.234.567 de 3.000.000",
				SampleWeights.stoppedEarly(true, 60000, 1234567, 3000000).text());
		assertEquals("A amostragem parou antes do fim. Amostras: 1.234.567 de 3.000.000",
				SampleWeights.stoppedEarly(false, 60000, 1234567, 3000000).text());
		assertEquals("Os n\u00fameros v\u00eam dessas amostras e por isso s\u00e3o menos exatos do que voc\u00ea pediu.",
				SampleWeights.stoppedEarly(false, 60000, 1, 2).explanation());
		assertEquals("O limite de 60 segundos acabou antes de a primeira amostra ficar completa, e por isso n\u00e3o h\u00e1 resposta. "
				+ "Use outro algoritmo, como o da \u00e1rvore de jun\u00e7\u00e3o.", SampleWeights.noSampleInTime(60000).getMessage());
	}
}
