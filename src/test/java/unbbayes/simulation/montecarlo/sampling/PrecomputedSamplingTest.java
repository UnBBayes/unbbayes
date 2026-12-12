package unbbayes.simulation.montecarlo.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;

/**
 * Tests the Monte Carlo samplers after #839, where each node's parents and table strides are
 * computed once per run instead of being looked up by name for every node of every sample.
 * <p>
 * The change must not alter what is drawn: for a fixed seed, each sampler must give exactly the
 * same sample (and, for likelihood weighting, the same weights) as the per-sample code it
 * replaced. That code is kept below, frozen, as the reference ({@link Legacy}). A second test
 * checks that likelihood-weighted marginals agree with the junction tree within sampling error.
 */
public class PrecomputedSamplingTest {

	private static final File ASIA = new File("examples/bn/net/asia.net");
	private static final File ALARM = new File("examples/bn/net/alarm.net");

	/* ---------------------------------------------------------------------------------------
	 * The code before #839, copied verbatim (apart from names) from AMonteCarloSampling,
	 * MatrixMonteCarloSampling, MapMonteCarloSampling and LikelihoodWeightingSampling.
	 * --------------------------------------------------------------------------------------- */

	/** The per-sample helpers of AMonteCarloSampling before #839. */
	static final class Legacy {
		private Legacy() { }

		static Integer getIndexInQueue(List<Node> queue, Node node) {
			for (int i = 0; i < queue.size(); i++) {
				if (node.getName().equals(queue.get(i).getName())) {
					return i;
				}
			}
			return null;
		}

		static List<Integer> getParentsIndexesInQueue(List<Node> queue, ProbabilisticNode node) {
			List<Integer> indexes = new ArrayList<Integer>();
			ArrayList<Node> parents = node.getParents();
			for (int i = 0; i < parents.size(); i++) {
				indexes.add(getIndexInQueue(queue, parents.get(i)));
			}
			return indexes;
		}

		static double[] getProbabilityMassFunction(List<Node> queue, int[] sampledStates,
				List<Integer> parentsIndexes, ProbabilisticNode node) {
			PotentialTable pt = node.getProbabilityFunction();
			int statesSize = node.getStatesSize();
			int nodeIndex;
			double[] pmf = new double[statesSize];
			int[] coordinates = new int[parentsIndexes.size() + 1];
			for (int i = 0; i < node.getStatesSize(); i++) {
				coordinates[0] = i;
				if (i == 0) {
					for (int j = 0; j < parentsIndexes.size(); j++) {
						nodeIndex = parentsIndexes.get(j);
						coordinates[pt.indexOfVariable(queue.get(nodeIndex))] = sampledStates[nodeIndex];
					}
				}
				pmf[i] = pt.getValue(coordinates);
			}
			return pmf;
		}

		static double[][] getCumulativeDistributionFunction(double[] pmf) {
			double[][] cdf = new double[pmf.length][2];
			double atual = 0.0d;
			for (int i = 0; i < pmf.length; i++) {
				cdf[i][0] = atual;
				cdf[i][1] = pmf[i] + atual;
				atual = cdf[i][1];
			}
			return cdf;
		}

		static int getState(Random random, double[] pmf) {
			double[][] cdf;
			double numero = random.nextDouble();
			cdf = getCumulativeDistributionFunction(pmf);
			for (int i = 0; i < cdf.length; i++) {
				if (i == 0) {
					if (numero <= cdf[i][1]) {
						return i;
					}
					continue;
				} else if (i == cdf.length - 1) {
					if (numero > cdf[i][0]) {
						return i;
					}
				} else {
					if (numero <= cdf[i][1] && numero > cdf[i][0]) {
						return i;
					}
				}
			}
			return -1;
		}
	}

	/** MatrixMonteCarloSampling with its simulate method as it was before #839. */
	static class LegacyMatrixSampling extends MatrixMonteCarloSampling {
		@Override
		protected void simulate(int nTrial) {
			List<Integer> parentsIndexes;
			double[] pmf;
			int[] sampledStates = new int[samplingNodeOrderQueue.size()];
			for (int i = 0; i < samplingNodeOrderQueue.size(); i++) {
				ProbabilisticNode node = (ProbabilisticNode) samplingNodeOrderQueue.get(i);
				parentsIndexes = Legacy.getParentsIndexesInQueue(samplingNodeOrderQueue, node);
				pmf = Legacy.getProbabilityMassFunction(samplingNodeOrderQueue, sampledStates, parentsIndexes, node);
				sampledStates[i] = Legacy.getState(getRandom(), pmf);
				sampledStatesMatrix[nTrial][i] = (byte) sampledStates[i];
			}
		}
	}

	/** MapMonteCarloSampling with its simulate method as it was before #839. */
	static class LegacyMapSampling extends MapMonteCarloSampling {
		@Override
		protected int[] simulate() {
			List<Integer> parentsIndexes;
			double[] pmf;
			int[] sampledStates = new int[samplingNodeOrderQueue.size()];
			for (int i = 0; i < samplingNodeOrderQueue.size(); i++) {
				ProbabilisticNode node = (ProbabilisticNode) samplingNodeOrderQueue.get(i);
				parentsIndexes = Legacy.getParentsIndexesInQueue(samplingNodeOrderQueue, node);
				pmf = Legacy.getProbabilityMassFunction(samplingNodeOrderQueue, sampledStates, parentsIndexes, node);
				sampledStates[i] = Legacy.getState(getRandom(), pmf);
			}
			return sampledStates;
		}
	}

	/** LikelihoodWeightingSampling with its simulate method as it was before #839. */
	static class LegacyLikelihoodWeightingSampling extends LikelihoodWeightingSampling {
		@Override
		protected void simulate(int nTrial) {
			List<Integer> parentsIndexes;
			double[] pmf;
			int[] sampledStates = new int[samplingNodeOrderQueue.size()];
			for (int i = 0; i < samplingNodeOrderQueue.size(); i++) {
				ProbabilisticNode node = (ProbabilisticNode) samplingNodeOrderQueue.get(i);
				parentsIndexes = Legacy.getParentsIndexesInQueue(samplingNodeOrderQueue, node);
				pmf = Legacy.getProbabilityMassFunction(samplingNodeOrderQueue, sampledStates, parentsIndexes, node);
				if (((TreeVariable) node).hasEvidence()) {
					sampledStates[i] = ((TreeVariable) node).getEvidence();
					getFullStatesSetWeight()[nTrial] *= pmf[sampledStates[i]];
				} else {
					sampledStates[i] = Legacy.getState(getRandom(), pmf);
				}
				sampledStatesMatrix[nTrial][i] = (byte) sampledStates[i];
			}
		}
	}

	/* ---------------------------------------------------------------------------------------
	 * Helpers
	 * --------------------------------------------------------------------------------------- */

	/**
	 * Loads a network, compiles it and enters hard evidence.
	 * @param file the .net file.
	 * @param evidence node name followed by state index, repeated; empty for none.
	 * @return the compiled network, with the findings entered (not propagated).
	 */
	private static ProbabilisticNetwork load(File file, Object... evidence) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		new JunctionTreeAlgorithm(net).run();
		for (int i = 0; i < evidence.length; i += 2) {
			((TreeVariable) net.getNode((String) evidence[i])).addFinding((Integer) evidence[i + 1]);
		}
		return net;
	}

	private static void assertSameMatrix(byte[][] expected, byte[][] actual) {
		assertEquals(expected.length, actual.length);
		for (int trial = 0; trial < expected.length; trial++) {
			assertArrayEquals("trial " + trial, expected[trial], actual[trial]);
		}
	}

	/** Runs the current and the legacy Matrix sampler with one seed and compares the samples. */
	private static void checkMatrixSamplerUnchanged(File file, int trials, long seed) throws Exception {
		MatrixMonteCarloSampling legacy = new LegacyMatrixSampling();
		legacy.setRandom(new Random(seed));
		legacy.start(load(file), trials);
		MatrixMonteCarloSampling current = new MatrixMonteCarloSampling();
		current.setRandom(new Random(seed));
		current.start(load(file), trials);
		assertSameMatrix(legacy.getSampledStatesMatrix(), current.getSampledStatesMatrix());
		// the generator must also be left in the same place: same number of draws
		assertEquals(legacy.getRandom().nextLong(), current.getRandom().nextLong());
	}

	/** Runs the current and the legacy LW sampler with one seed and compares samples and weights. */
	private static void checkLikelihoodWeightingUnchanged(File file, int trials, long seed, Object... evidence)
			throws Exception {
		LikelihoodWeightingSampling legacy = new LegacyLikelihoodWeightingSampling();
		legacy.setRandom(new Random(seed));
		legacy.start(load(file, evidence), trials);
		LikelihoodWeightingSampling current = new LikelihoodWeightingSampling();
		current.setRandom(new Random(seed));
		current.start(load(file, evidence), trials);
		assertSameMatrix(legacy.getSampledStatesMatrix(), current.getSampledStatesMatrix());
		// weights bit for bit: the same float products of the same table cells
		assertArrayEquals(legacy.getFullStatesSetWeight(), current.getFullStatesSetWeight(), 0f);
		assertEquals(legacy.getRandom().nextLong(), current.getRandom().nextLong());
	}

	/* ---------------------------------------------------------------------------------------
	 * Same samples for a fixed seed
	 * --------------------------------------------------------------------------------------- */

	@Test
	public void testMatrixSamplerDrawsSameSamplesOnAsia() throws Exception {
		checkMatrixSamplerUnchanged(ASIA, 5000, 839L);
	}

	@Test
	public void testMatrixSamplerDrawsSameSamplesOnAlarm() throws Exception {
		checkMatrixSamplerUnchanged(ALARM, 5000, 839L);
	}

	@Test
	public void testMapSamplerDrawsSameSamplesOnAlarm() throws Exception {
		MapMonteCarloSampling legacy = new LegacyMapSampling();
		legacy.setRandom(new Random(7L));
		legacy.start(load(ALARM), 5000);
		MapMonteCarloSampling current = new MapMonteCarloSampling();
		current.setRandom(new Random(7L));
		current.start(load(ALARM), 5000);
		assertSameMatrix(legacy.getSampledStatesCompactMatrix(), current.getSampledStatesCompactMatrix());
		assertArrayEquals(legacy.getStatesSetTimesSampled(), current.getStatesSetTimesSampled());
	}

	@Test
	public void testLikelihoodWeightingDrawsSameSamplesOnAsia() throws Exception {
		checkLikelihoodWeightingUnchanged(ASIA, 5000, 839L);
		// dyspnoea and a positive X-ray observed
		checkLikelihoodWeightingUnchanged(ASIA, 5000, 839L, "D", 0, "X", 0);
	}

	@Test
	public void testLikelihoodWeightingDrawsSameSamplesOnAlarm() throws Exception {
		checkLikelihoodWeightingUnchanged(ALARM, 5000, 839L);
		// evidence on a root, on inner nodes and on leaves, with 2 to 4 states
		checkLikelihoodWeightingUnchanged(ALARM, 5000, 47L, "HRBP", 2, "BP", 0, "Intubation", 0, "MinVol", 3);
	}

	/**
	 * One sampler reused for runs on different networks must give what a fresh sampler gives:
	 * the per-run constants are rebuilt for each new queue.
	 */
	@Test
	public void testReusedSamplerRebuildsItsConstants() throws Exception {
		LikelihoodWeightingSampling reused = new LikelihoodWeightingSampling();
		reused.setRandom(new Random(1L));
		reused.start(load(ASIA, "D", 0), 1000);
		reused.setRandom(new Random(2L));
		reused.start(load(ALARM, "BP", 0), 2000);

		LikelihoodWeightingSampling fresh = new LegacyLikelihoodWeightingSampling();
		fresh.setRandom(new Random(2L));
		fresh.start(load(ALARM, "BP", 0), 2000);
		assertSameMatrix(fresh.getSampledStatesMatrix(), reused.getSampledStatesMatrix());
		assertArrayEquals(fresh.getFullStatesSetWeight(), reused.getFullStatesSetWeight(), 0f);
	}

	/** The name index used by getIndexInQueue gives the same positions as the linear search. */
	@Test
	public void testIndexInQueueMatchesLinearSearch() throws Exception {
		MatrixMonteCarloSampling sampling = new MatrixMonteCarloSampling();
		sampling.start(load(ALARM), 1);
		List<Node> queue = sampling.getSamplingNodeOrderQueue();
		for (Node node : queue) {
			assertEquals(Legacy.getIndexInQueue(queue, node), sampling.getIndexInQueue(node));
			assertEquals(Legacy.getParentsIndexesInQueue(queue, (ProbabilisticNode) node),
					sampling.getParentsIndexesInQueue((ProbabilisticNode) node));
		}
		Map<String, Integer> byName = sampling.getQueueIndexByName();
		assertEquals(queue.size(), byName.size());
	}

	/** getState picks, for every number, the state the old cdf-table walk picked. */
	@Test
	public void testGetStateMatchesCdfWalk() {
		double[][] pmfs = {
				{ 1.0 }, { 0.5 }, { 0.3, 0.7 }, { 0.0, 1.0 }, { 1.0, 0.0 },
				{ 0.1, 0.2, 0.3, 0.4 }, { 0.0, 0.0, 0.5, 0.0, 0.5 }, { 0.25f, 0.25f, 0.25f, 0.25f },
				{ 0.2, 0.2, 0.2 }, // does not sum to 1: the last state takes the rest
		};
		MatrixMonteCarloSampling sampling = new MatrixMonteCarloSampling();
		for (double[] pmf : pmfs) {
			sampling.setRandom(new Random(11L));
			Random reference = new Random(11L);
			for (int draw = 0; draw < 10000; draw++) {
				assertEquals(Legacy.getState(reference, pmf), sampling.getState(pmf));
			}
		}
	}

	/* ---------------------------------------------------------------------------------------
	 * Agreement with exact inference
	 * --------------------------------------------------------------------------------------- */

	/**
	 * Likelihood-weighted marginals of every node agree with the junction tree's within sampling
	 * error. The bound is 5 standard errors of a weighted mean (using Kish's effective sample size),
	 * plus 0.002 for the junction tree's float arithmetic; with a fixed seed the test is
	 * deterministic, and the bound is wide enough not to depend on the seed.
	 */
	@Test
	public void testLikelihoodWeightingAgreesWithJunctionTree() throws Exception {
		checkAgainstJunctionTree(ASIA, 200000, "D", 0, "X", 0);
		checkAgainstJunctionTree(ALARM, 200000, "HRBP", 2, "BP", 0);
	}

	private static void checkAgainstJunctionTree(File file, int trials, Object... evidence) throws Exception {
		// exact marginals
		ProbabilisticNetwork exactNet = (ProbabilisticNetwork) new NetIO().load(file);
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(exactNet);
		jt.run();
		for (int i = 0; i < evidence.length; i += 2) {
			((TreeVariable) exactNet.getNode((String) evidence[i])).addFinding((Integer) evidence[i + 1]);
		}
		jt.propagate();

		LikelihoodWeightingSampling lw = new LikelihoodWeightingSampling();
		lw.setRandom(new Random(839L));
		lw.start(load(file, evidence), trials);
		byte[][] samples = lw.getSampledStatesMatrix();
		float[] weights = lw.getFullStatesSetWeight();
		double sum = 0, sumSquares = 0;
		for (float w : weights) {
			sum += w;
			sumSquares += (double) w * w;
		}
		assertTrue("all samples have zero weight", sum > 0);
		double effectiveSize = sum * sum / sumSquares;

		List<Node> queue = lw.getSamplingNodeOrderQueue();
		for (int column = 0; column < queue.size(); column++) {
			Node node = queue.get(column);
			double[] estimate = new double[node.getStatesSize()];
			for (int trial = 0; trial < samples.length; trial++) {
				estimate[IMonteCarloSampling.stateIndex(samples[trial][column])] += weights[trial];
			}
			TreeVariable exact = (TreeVariable) exactNet.getNode(node.getName());
			for (int state = 0; state < estimate.length; state++) {
				double p = estimate[state] / sum;
				double q = exact.getMarginalAt(state);
				double bound = 5 * Math.sqrt(Math.max(q * (1 - q), 1e-4) / effectiveSize) + 0.002;
				assertEquals(file.getName() + " " + node.getName() + " state " + state, q, p, bound);
			}
		}
	}
}
