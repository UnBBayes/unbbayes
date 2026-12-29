package unbbayes.prs.mebn.simulation.sampling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Collections;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.simulation.sampling.GibbsSampling;
import unbbayes.util.Debug;

/**
 * The MEBN Gibbs SSBN algorithm on the two examples of issue #556, against the exact answers of the default
 * algorithm. Every run uses a fixed seed and no time limit, so the results do not depend on the machine.
 * <ul>
 * <li>{@code or.ubf}, query OR(a): OR is a deterministic OR of three 50/50 parents, P(OR__a = Yes) = 87.5 %.
 * Before #556 one Gibbs chain gave 0 % or 100 %; with weighted restarts it is within {@link #TOLERANCE}.</li>
 * <li>The Starship situation, query DangerToSelf(ST0, T0), exact P(Un) = 74.43 % (74.58 % until #3149 corrected the model): before #556 it failed with
 * a negative table index; with the weighted restarts of #556 it gave 76-79 % and a warning, as its findings
 * are so unlikely a priori that a few starts carried all the weight (#675). Block-Gibbs chains from
 * consistent starts are within {@link #TOLERANCE}, without a warning.</li>
 * </ul>
 * A run stopped too early still gets a {@link GibbsSamplingWarning}.
 */
public class GibbsSamplingSSBNExamplesTest {

	static final String OR = "../unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf";
	static final String STARTREK = "../unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf";
	static final String SITUATION = "../unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm";

	/**
	 * Largest allowed difference from the exact probability (2 percentage points). The chains stop at a
	 * standard error of half a point; over seeds 1 to 20 the largest differences seen were well under 1 point
	 * (see the #675 pull request).
	 */
	static final double TOLERANCE = 0.02;

	/** Exact P(DangerToSelf__ST0_T0 = Un) in the Starship situation, from the default algorithm. */
	static final double STARSHIP_EXACT = 0.7443;

	static LaskeyAlgorithmParameters parameters() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		return parameters;
	}

	/** The Gibbs algorithm as MEBN Options builds it, with a seed and no time limit. */
	static GibbsSamplingSSBNGenerator gibbs(long seed) {
		GibbsSamplingSSBNGenerator generator = new GibbsSamplingSSBNGenerator(parameters());
		generator.getGibbsSampler().setRandom(new Random(seed));
		generator.getGibbsSampler().setElapsedTimeMillis(Long.MAX_VALUE);
		return generator;
	}

	/**
	 * Opens an MTheory, loads a situation (or none), and runs one query.
	 * @param mtheory the .ubf file, from this module's folder
	 * @param situation the .plm file, or null
	 */
	static SSBN query(String mtheory, String situation, LaskeySSBNGenerator generator, String variable,
			String... arguments) throws Exception {
		Debug.setDebug(false);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		File file = new File(mtheory);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		MEBNQueryService service = new MEBNQueryService();
		service.fillKnowledgeBase(mebn, kb);
		if (situation != null) {
			kb.loadModule(new File(situation), true);
			for (ResidentNode resident : mebn.getDomainResidentNodes()) {
				kb.fillFindings(resident);
			}
		}
		// the SSBN algorithm prints a long trace on standard output (#557); keep the build log readable
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		try {
			SSBN ssbn = service.executeQuery(mebn, kb, generator,
					Collections.singletonList(service.createQuery(mebn, variable, arguments)));
			assertNotNull("SSBN of " + variable, ssbn);
			return ssbn;
		} finally {
			System.setOut(out);
		}
	}

	static double probability(SSBN ssbn, String node, String state) {
		ProbabilisticNode n = (ProbabilisticNode) ssbn.getNetwork().getNode(node);
		assertNotNull(node + " in " + ssbn.getNetwork().getNodes(), n);
		return n.getMarginalAt(n.getStateIndex(state));
	}

	/**
	 * The seeded chain itself, not only its accuracy (#2745): with this seed and no time limit the marginals are these
	 * numbers to the last bit, as before the block move was factorised. A change to the sampler that changes the chain
	 * (another draw order, another rounding of the block's joint distribution) fails here, even if the answer stays
	 * within {@link #TOLERANCE}; if the new chain is right, put its numbers here and say why in the pull request.
	 */
	static void assertSameBits(SSBN ssbn, String node, double... expected) {
		ProbabilisticNode n = (ProbabilisticNode) ssbn.getNetwork().getNode(node);
		assertNotNull(node + " in " + ssbn.getNetwork().getNodes(), n);
		assertEquals(node + " states", expected.length, n.getStatesSize());
		for (int i = 0; i < expected.length; i++) {
			assertEquals(node + " state " + i, expected[i], (double) n.getMarginalAt(i), 0.0);
		}
	}

	static int gibbsWarnings(SSBN ssbn) {
		int count = 0;
		if (ssbn.getWarningList() != null) {
			for (SSBNWarning warning : ssbn.getWarningList()) {
				if (warning instanceof GibbsSamplingWarning) {
					count++;
				}
			}
		}
		return count;
	}

	/** or.ubf: P(OR__a = Yes) = 87.5 % and each Parent 50 %, over five seeds, with no warning. */
	@Test
	public void deterministicOrMatchesTheExactAnswer() throws Exception {
		SSBN exact = query(OR, null, new LaskeySSBNGenerator(parameters()), "OR", "a");
		assertEquals(0.875, probability(exact, "OR__a", "Yes"), 1e-6);
		for (long seed = 1; seed <= 5; seed++) {
			SSBN ssbn = query(OR, null, gibbs(seed), "OR", "a");
			assertEquals("P(OR__a = Yes), seed " + seed, 0.875, probability(ssbn, "OR__a", "Yes"), TOLERANCE);
			for (String parent : new String[] { "Parent__A", "Parent__B", "Parent__C" }) {
				assertEquals(parent + ", seed " + seed, 0.5, probability(ssbn, parent, "Yes"), TOLERANCE);
			}
			assertEquals("warnings, seed " + seed, 0, gibbsWarnings(ssbn));
			if (seed == 1) {
				assertSameBits(ssbn, "OR__a", 0.12808388471603394, 0.8719161152839661);
			} else if (seed == 2) {
				assertSameBits(ssbn, "OR__a", 0.12031249701976776, 0.879687488079071);
			}
		}
	}

	/**
	 * The Starship query: every marginal is a distribution, P(Un) is within the tolerance of the exact answer
	 * over three seeds (the PR measured 20), and there is no warning (#675).
	 */
	@Test
	public void starshipQueryMatchesTheExactAnswer() throws Exception {
		SSBN exact = query(STARTREK, SITUATION, new LaskeySSBNGenerator(parameters()), "DangerToSelf", "ST0", "T0");
		assertEquals(STARSHIP_EXACT, probability(exact, "DangerToSelf__ST0_T0", "Un"), 1e-4);
		for (long seed = 1; seed <= 3; seed++) {
			SSBN ssbn = query(STARTREK, SITUATION, gibbs(seed), "DangerToSelf", "ST0", "T0");
			for (Node node : ssbn.getNetwork().getNodes()) {
				TreeVariable variable = (TreeVariable) node;
				double sum = 0;
				for (int i = 0; i < variable.getStatesSize(); i++) {
					double p = variable.getMarginalAt(i);
					assertTrue(node.getName() + " state " + i + ": " + p, p >= 0 && p <= 1);
					sum += p;
				}
				assertEquals(node.getName(), 1, sum, 1e-3);
			}
			assertEquals("P(Un), seed " + seed, STARSHIP_EXACT, probability(ssbn, "DangerToSelf__ST0_T0", "Un"),
					TOLERANCE);
			assertEquals("warnings, seed " + seed, 0, gibbsWarnings(ssbn));
			// this SSBN has 38 nodes since the time steps keep their order (#3311); it had 41, so the chain is another one.
			// Nobody knows StarshipZone(ST0), and since #4183 it is a node of its own, with helper nodes for the zones it may be in: again another chain
			if (seed == 1) {
				assertSameBits(ssbn, "DangerToSelf__ST0_T0", 0.13682788610458374, 0.046288155019283295, 0.06979740411043167,
						0.7470865845680237);
				assertSameBits(ssbn, "HarmPotential__st3_T0", 0.5170546770095825, 0.4829453229904175, 0.0);
				assertSameBits(ssbn, "OperatorSpecies__st3", 1.1044624261558056E-4, 0.2958260178565979, 0.3191989064216614,
						0.2030642330646515, 0.06896433979272842, 0.1128360703587532);
				assertSameBits(ssbn, "ZoneEShips__z2", 0.32375794649124146, 0.2288419008255005, 0.212630495429039,
						0.14492318034172058, 0.08984647691249847);
			}
		}
	}

	/** A run stopped long before convergence (a few hundred trials) warns, with its numbers. */
	@Test
	public void tooShortARunWarns() throws Exception {
		GibbsSamplingSSBNGenerator generator = gibbs(556);
		generator.getGibbsSampler().setSampleSize(2000);
		SSBN ssbn = query(STARTREK, SITUATION, generator, "DangerToSelf", "ST0", "T0");
		assertEquals("one Gibbs warning", 1, gibbsWarnings(ssbn));
		GibbsSamplingWarning warning = null;
		for (SSBNWarning w : ssbn.getWarningList()) {
			if (w instanceof GibbsSamplingWarning) {
				warning = (GibbsSamplingWarning) w;
			}
		}
		assertEquals(GibbsSampling.DEFAULT_CHAINS, warning.getChainCount());
		assertTrue(warning.getDetalhedExplanation(), !(warning.getLargestRHat() <= GibbsSampling.MAX_RELIABLE_R_HAT)
				|| !(warning.getLargestStandardError() <= GibbsSampling.MAX_RELIABLE_STANDARD_ERROR));
		assertTrue(warning.getExplanation(), warning.getExplanation().length() > 0);
		assertTrue(warning.getDetalhedExplanation(), warning.getDetalhedExplanation().contains("R-hat"));
	}

	/** The defaults: several chains, a sample size and a time limit. */
	@Test
	public void defaults() {
		GibbsSamplingSSBNGenerator generator = new GibbsSamplingSSBNGenerator();
		assertEquals(GibbsSampling.DEFAULT_CHAINS, generator.getGibbsSampler().getChains());
		assertEquals(GibbsSamplingSSBNGenerator.DEFAULT_SAMPLE_SIZE, generator.getGibbsSampler().getSampleSize());
		assertEquals(GibbsSamplingSSBNGenerator.DEFAULT_TIME_LIMIT_MILLIS, generator.getGibbsSampler().getElapsedTimeMillis());
		assertTrue(GibbsSampling.DEFAULT_CHAINS > 1);
	}
}
