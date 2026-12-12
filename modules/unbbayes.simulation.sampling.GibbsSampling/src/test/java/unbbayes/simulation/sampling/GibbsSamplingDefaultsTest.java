package unbbayes.simulation.sampling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.ResourceController;

/**
 * Issue #550: Gibbs sampling with its <em>default settings</em>, as the Global Option dialog runs it, on
 * <i>Asia</i> with the finding X = yes. Before #550 the single chain stayed where its first state fell: in
 * about 94 % of runs P(L = yes | X = yes) was 0 % instead of 48.87 %, with no warning. With the defaults
 * (several block-Gibbs chains from consistent starts) every marginal is within {@link #TOLERANCE} of the
 * junction tree's, over several seeds, and the run says it is reliable.
 */
public class GibbsSamplingDefaultsTest {

	private static final int YES = 0;

	/**
	 * Largest allowed difference from the exact probability, in probability (2 percentage points). With the
	 * default 100000 trials, the largest difference over seeds 1 to 20 was well under 1 point.
	 */
	static final double TOLERANCE = 0.02;

	static ProbabilisticNetwork asia() throws Exception {
		File netFile = new File("../../examples/bn/net/asia.net");
		assertTrue("missing test network " + netFile.getAbsolutePath(), netFile.isFile());
		return (ProbabilisticNetwork) new NetIO().load(netFile);
	}

	static double yes(ProbabilisticNetwork network, String node) {
		return ((TreeVariable) network.getNode(node)).getMarginalAt(YES);
	}

	/** Compile, X = yes, Propagate evidence: what the editor does, with default settings and a seed. */
	static GibbsSampling compileAndEnterXRay(ProbabilisticNetwork network, long seed) {
		GibbsSampling gibbs = new GibbsSampling();
		gibbs.setRandom(new Random(seed));
		gibbs.setNetwork(network);
		gibbs.run();
		((TreeVariable) network.getNode("X")).addFinding(YES);
		gibbs.propagate();
		return gibbs;
	}

	@Test
	public void asiaWithXRayMatchesTheJunctionTreeWithDefaultSettings() throws Exception {
		ProbabilisticNetwork exact = asia();
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
		jt.setNetwork(exact);
		jt.run();
		((TreeVariable) exact.getNode("X")).addFinding(YES);
		exact.updateEvidences();
		assertEquals(0.4887, yes(exact, "L"), 1e-4);

		for (long seed = 1; seed <= 5; seed++) {
			ProbabilisticNetwork network = asia();
			GibbsSampling gibbs = compileAndEnterXRay(network, seed);
			for (String name : new String[] { "A", "S", "T", "L", "B", "E", "D" }) {
				assertEquals("P(" + name + " = yes | X = yes), seed " + seed, yes(exact, name), yes(network, name),
						TOLERANCE);
			}
			assertTrue("reliable, seed " + seed + ": " + gibbs.getReliabilityWarning(), gibbs.isReliable());
			assertEquals(null, gibbs.getReliabilityWarning());
			assertTrue("stopped early at the target standard error", gibbs.getSweepsPerChain()
					< GibbsSampling.DEFAULT_SAMPLE_SIZE / (7 * GibbsSampling.DEFAULT_CHAINS));
			assertTrue(gibbs.getLargestStandardError() <= GibbsSampling.DEFAULT_TARGET_STANDARD_ERROR);
			assertTrue(gibbs.getLargestRHat() <= GibbsSampling.CONVERGED_R_HAT);
		}
	}

	@Test
	public void defaults() {
		GibbsSampling gibbs = new GibbsSampling();
		assertEquals(GibbsSampling.DEFAULT_CHAINS, gibbs.getChains());
		assertEquals(GibbsSampling.DEFAULT_SAMPLE_SIZE, gibbs.getSampleSize());
		assertEquals(GibbsSampling.DEFAULT_TARGET_STANDARD_ERROR, gibbs.getTargetStandardError(), 0);
		assertTrue(gibbs.isWarningShown());
	}

	/**
	 * A run of one sweep is too short to tell whether the chains converged: it is not reliable, and the
	 * warning the editor shows says so, in English and in Portuguese.
	 */
	@Test
	public void tooShortARunIsNotReliableAndSaysSo() throws Exception {
		ResourceController controller = ResourceController.newInstance();
		Locale before = controller.getDefaultLocale();
		try {
			for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt", "BR") }) {
				controller.setDefaultLocale(locale);
				ProbabilisticNetwork network = asia();
				((TreeVariable) network.getNode("X")).addFinding(YES);
				GibbsSampling gibbs = new GibbsSampling();
				gibbs.setRandom(new Random(1));
				gibbs.setNetwork(network);
				gibbs.setSampleSize(7 * GibbsSampling.DEFAULT_CHAINS); // one sweep of every chain
				gibbs.run();
				assertEquals(1, gibbs.getSweepsPerChain());
				assertTrue(!gibbs.isReliable());
				String warning = gibbs.getReliabilityWarning();
				assertTrue(warning, warning.contains("R-hat"));
				assertTrue(locale + ": " + warning, warning.contains(locale.getLanguage().equals("pt")
						? "não convergiu" : "did not converge"));
			}
		} finally {
			controller.setDefaultLocale(before);
		}
	}

	/** One chain is the sampler of version 1.1.0: no diagnostics, so no warning either. */
	@Test
	public void oneChainHasNoWarning() throws Exception {
		ProbabilisticNetwork network = asia();
		GibbsSampling gibbs = new GibbsSampling();
		gibbs.setChains(1);
		gibbs.setRandom(new Random(1));
		gibbs.setNetwork(network);
		gibbs.setSampleSize(10000);
		gibbs.run();
		assertTrue(!gibbs.isReliable());
		assertEquals(null, gibbs.getReliabilityWarning());
		assertTrue(Double.isNaN(gibbs.getLargestStandardError()));
	}

	/** The Sampling window's run keeps one row per trial and does not stop early. */
	@Test
	public void samplingWindowRunKeepsEveryTrial() throws Exception {
		ProbabilisticNetwork network = asia();
		GibbsSampling gibbs = new GibbsSampling();
		gibbs.setRandom(new Random(1));
		gibbs.start(network, 2800);
		assertEquals(2800, gibbs.getSampledStatesMatrix().length);
		// 8 nodes without evidence, 4 chains: 32 trials per sweep, the last of the 88 sweeps cut
		assertEquals(88, gibbs.getSweepsPerChain());
		for (byte[] row : gibbs.getSampledStatesMatrix()) {
			for (int i = 0; i < row.length; i++) {
				assertTrue(row[i] >= 0 && row[i] < gibbs.getSamplingNodeOrderQueue().get(i).getStatesSize());
			}
		}
	}
}
