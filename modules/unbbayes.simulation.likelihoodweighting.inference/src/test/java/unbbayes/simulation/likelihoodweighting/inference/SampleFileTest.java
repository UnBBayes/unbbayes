package unbbayes.simulation.likelihoodweighting.inference;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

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
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** The file of samples has the probabilities that likelihood weighting calculates, also with a finding (#4350). */
@RunWith(Parameterized.class)
public class SampleFileTest {

	private static final int SAMPLES = 10000;

	@Parameters(name = "second order: {0}")
	public static List<Object[]> algorithms() {
		return Arrays.asList(new Object[] { false }, new Object[] { true });
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final boolean isSecondOrder;

	public SampleFileTest(boolean isSecondOrder) {
		this.isSecondOrder = isSecondOrder;
	}

	@Test
	public void theFileHasTheProbabilitiesWithAFinding() throws Exception {
		// P(A = yes | B = yes) = 0.27 / 0.41 and P(A = yes | B = no) = 0.03 / 0.59
		assertEquals(0.27 / 0.41, yesInTheFile(written(0, 4350)), 0.02);
		assertEquals(0.03 / 0.59, yesInTheFile(written(1, 4350)), 0.02);
	}

	@Test
	public void withoutAFindingEachSampleIsWrittenOnce() throws Exception {
		int[] once = new int[SAMPLES];
		Arrays.fill(once, 1);
		float[] equal = new float[SAMPLES];
		Arrays.fill(equal, 1f);
		for (double start : new double[] { 0, 0.5, Math.nextDown(1.0) }) {
			assertArrayEquals(once, SampleWeights.rowsPerSample(equal, start));
		}
		assertEquals(1 + SAMPLES, written(-1, 4350).size());
	}

	@Test
	public void theSameSeedWritesTheSameFile() throws Exception {
		assertEquals(written(0, 7), written(0, 7));
	}

	/**
	 * @param finding the state of B, or -1 for no finding
	 * @return the lines of the file, after a run with this seed
	 */
	private List<String> written(int finding, long seed) throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("two");
		ProbabilisticNode a = node("A"), b = node("B");
		network.addNode(a);
		network.addNode(b);
		network.addEdge(new Edge(a, b));
		a.getProbabilityFunction().setValues(new float[] { 0.3f, 0.7f });
		b.getProbabilityFunction().setValues(new float[] { 0.9f, 0.1f, 0.2f, 0.8f });
		LikelihoodWeightingSampling sampler = new LikelihoodWeightingSampling();
		sampler.setRandom(new Random(seed));
		IInferenceAlgorithm algorithm;
		if (isSecondOrder) {
			SecondOrderLikelihoodWeighting secondOrder = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting
					.getAlgorithmInstance();
			secondOrder.setNTrials(SAMPLES);
			secondOrder.setNumTrialsHyperParam(2);
			secondOrder.setLikelihoodWeightingSampler(sampler);
			algorithm = secondOrder;
		} else {
			LikelihoodWeightingInference firstOrder = new LikelihoodWeightingInference();
			firstOrder.setNTrials(SAMPLES);
			firstOrder.setLikelihoodWeightingSampler(sampler);
			algorithm = firstOrder;
		}
		algorithm.setNetwork(network);
		algorithm.run();
		if (finding >= 0) {
			b.addFinding(finding);
		}
		algorithm.propagate();

		File file = folder.newFile();
		if (isSecondOrder) {
			((SecondOrderLikelihoodWeighting) algorithm).backupSamplesToFile(file);
		} else {
			((LikelihoodWeightingInference) algorithm).backupSamplesToFile(file);
		}
		return Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
	}

	/** The share of rows with A = yes, the first column; each sample that was drawn gives one row. */
	private static double yesInTheFile(List<String> lines) {
		assertEquals(1 + SAMPLES, lines.size());
		return lines.stream().skip(1).filter(line -> line.startsWith("yes")).count() / (double) SAMPLES;
	}

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		return node;
	}
}
