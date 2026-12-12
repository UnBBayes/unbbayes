package unbbayes.simulation.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Arrays;
import java.util.LinkedHashMap;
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

/**
 * Compares {@link GibbsSampling} marginals with exact junction-tree marginals on the Asia (Chest
 * Clinic) network, and checks the burn-in option (issue #336). Every run uses a fixed seed.
 * <p>
 * Asia's "Tuberculosis or cancer" node (E) is a deterministic OR. With it, single-site Gibbs
 * sampling cannot leave the state it starts in (changing T or L alone would contradict E), so the
 * chain is not ergodic and its marginals are wrong whatever the sample size. That is a known limit
 * of single-site Gibbs sampling, so the test softens E to a noisy OR (0.98/0.02) and compares both
 * algorithms on that network. The marginals are checked with the default chains (#550) and with the one
 * chain of version 1.1.0; the burn-in belongs to the one chain (the chains discard their first half).
 */
public class GibbsSamplingMarginalsTest {

	private static final long SEED = 336L;
	/** Trials (each resamples one of the 8 nodes), i.e. 25000 sweeps; about 0.4 s per run. */
	private static final int SAMPLE_SIZE = 200000;
	/**
	 * Largest allowed absolute difference between a Gibbs and an exact marginal. Over seeds 1 to 50,
	 * with and without evidence, the largest difference seen was 0.026.
	 */
	private static final double TOLERANCE = 0.03;

	private static ProbabilisticNetwork loadAsia() throws Exception {
		File netFile = new File("../../examples/bn/net/asia.net");
		assertTrue("missing test network " + netFile.getAbsolutePath(), netFile.isFile());
		ProbabilisticNetwork network = (ProbabilisticNetwork) new NetIO().load(netFile);
		softenDeterministicNode((ProbabilisticNode) network.getNode("E"));
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
		jt.setNetwork(network);
		jt.run();
		return network;
	}

	/** Replaces the 0 and 1 entries of a deterministic CPT by 0.02 and 0.98 (binary nodes only). */
	private static void softenDeterministicNode(ProbabilisticNode node) {
		assertEquals(2, node.getStatesSize());
		PotentialTable cpt = node.getProbabilityFunction();
		for (int i = 0; i < cpt.tableSize(); i++) {
			cpt.setValue(i, cpt.getValue(i) > 0.5f ? 0.98f : 0.02f);
		}
	}

	/** Exact marginals of every node, with an optional finding (node name, state index). */
	private static Map<String, float[]> exactMarginals(String evidenceNode, int evidenceState) throws Exception {
		ProbabilisticNetwork network = loadAsia();
		if (evidenceNode != null) {
			((TreeVariable) network.getNode(evidenceNode)).addFinding(evidenceState);
			network.updateEvidences();
		}
		return marginals(network);
	}

	private static Map<String, float[]> marginals(ProbabilisticNetwork network) {
		Map<String, float[]> result = new LinkedHashMap<String, float[]>();
		for (Node node : network.getNodes()) {
			TreeVariable variable = (TreeVariable) node;
			float[] marginal = new float[variable.getStatesSize()];
			for (int i = 0; i < marginal.length; i++) {
				marginal[i] = variable.getMarginalAt(i);
			}
			result.put(node.getName(), marginal);
		}
		return result;
	}

	/** Runs a seeded Gibbs sampler and returns its marginals. */
	/** Default chains, or one chain when there is a burn-in. */
	private static Map<String, float[]> gibbsMarginals(String evidenceNode, int evidenceState,
			int sampleSize, int burnIn) throws Exception {
		return gibbsMarginals(evidenceNode, evidenceState, sampleSize, burnIn,
				burnIn > 0 ? 1 : GibbsSampling.DEFAULT_CHAINS);
	}

	private static Map<String, float[]> gibbsMarginals(String evidenceNode, int evidenceState,
			int sampleSize, int burnIn, int chains) throws Exception {
		ProbabilisticNetwork network = loadAsia();
		if (evidenceNode != null) {
			((TreeVariable) network.getNode(evidenceNode)).addFinding(evidenceState);
		}
		GibbsSampling gibbs = new GibbsSampling();
		gibbs.setRandom(new Random(SEED));
		gibbs.setNetwork(network);
		gibbs.setSampleSize(sampleSize);
		gibbs.setBurnIn(burnIn);
		gibbs.setChains(chains);
		gibbs.run();
		return marginals(network);
	}

	private static void assertClose(Map<String, float[]> expected, Map<String, float[]> actual,
			String skipNode) {
		assertEquals(expected.keySet(), actual.keySet());
		for (String name : expected.keySet()) {
			if (name.equals(skipNode)) {
				continue; // the evidence node keeps its finding
			}
			float[] exact = expected.get(name);
			float[] sampled = actual.get(name);
			for (int i = 0; i < exact.length; i++) {
				if (Math.abs(exact[i] - sampled[i]) > TOLERANCE) {
					fail("marginal of " + name + " differs: exact " + Arrays.toString(exact)
							+ ", Gibbs " + Arrays.toString(sampled));
				}
			}
		}
	}

	@Test
	public void marginalsWithoutEvidenceMatchJunctionTree() throws Exception {
		assertClose(exactMarginals(null, 0), gibbsMarginals(null, 0, SAMPLE_SIZE, 0), null);
	}

	@Test
	public void marginalsWithEvidenceMatchJunctionTree() throws Exception {
		// Dyspnoea = yes
		assertClose(exactMarginals("D", 0), gibbsMarginals("D", 0, SAMPLE_SIZE, 0), "D");
	}

	@Test
	public void marginalsWithBurnInMatchJunctionTree() throws Exception {
		assertClose(exactMarginals("D", 0), gibbsMarginals("D", 0, SAMPLE_SIZE, 2000), "D");
	}

	@Test
	public void sameSeedGivesSameMarginals() throws Exception {
		for (int chains : new int[] { 1, GibbsSampling.DEFAULT_CHAINS }) {
			Map<String, float[]> first = gibbsMarginals(null, 0, 2000, 0, chains);
			Map<String, float[]> second = gibbsMarginals(null, 0, 2000, 0, chains);
			for (String name : first.keySet()) {
				assertArrayEquals(name + ", chains " + chains, first.get(name), second.get(name), 0f);
			}
		}
	}

	/** The one chain of version 1.1.0 still matches the junction tree on the softened network. */
	@Test
	public void oneChainMarginalsMatchJunctionTree() throws Exception {
		assertClose(exactMarginals("D", 0), gibbsMarginals("D", 0, SAMPLE_SIZE, 0, 1), "D");
	}

	@Test
	public void burnInDefaultsToZero() {
		assertEquals(0, new GibbsSampling().getBurnIn());
	}

	@Test
	public void burnInDiscardsTheFirstTrials() throws Exception {
		// Same seed, so the chain is identical; only which trials count differs.
		Map<String, float[]> all = gibbsMarginals(null, 0, 2000, 0, 1);
		Map<String, float[]> burnt = gibbsMarginals(null, 0, 2000, 500, 1);
		boolean anyDifferent = false;
		for (String name : all.keySet()) {
			anyDifferent |= !Arrays.equals(all.get(name), burnt.get(name));
		}
		assertTrue("a burn-in should change which trials count", anyDifferent);
	}

	@Test
	public void burnInCoveringEverySampleGivesUniformMarginals() throws Exception {
		Map<String, float[]> result = gibbsMarginals(null, 0, 100, 100);
		for (Map.Entry<String, float[]> entry : result.entrySet()) {
			for (float value : entry.getValue()) {
				assertEquals(entry.getKey(), 1f / entry.getValue().length, value, 1e-6f);
			}
		}
	}

	@Test
	public void negativeBurnInIsRejected() {
		try {
			new GibbsSampling().setBurnIn(-1);
			fail("a negative burn-in should be rejected");
		} catch (IllegalArgumentException expected) {
			assertFalse(expected.getMessage().isEmpty());
		}
	}
}
