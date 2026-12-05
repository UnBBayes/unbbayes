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
import unbbayes.util.Debug;

/**
 * The MEBN Gibbs SSBN algorithm on the two examples of issue #556, against the exact answers of the default
 * algorithm. Every run uses a fixed seed and no time limit, so the results do not depend on the machine.
 * <ul>
 * <li>{@code or.ubf}, query OR(a): OR is a deterministic OR of three 50/50 parents, P(OR__a = Yes) = 87.5 %.
 * Before #556 one Gibbs chain gave 0 % or 100 %; with weighted restarts it is within {@link #TOLERANCE}.</li>
 * <li>The Starship situation, query DangerToSelf(ST0, T0): before #556 it failed with a negative table
 * index. Its evidence is so unlikely a priori that the weighted starts are dominated by a few, and the
 * estimate cannot be trusted; the algorithm now says so with a {@link GibbsSamplingWarning}.</li>
 * </ul>
 */
public class GibbsSamplingSSBNExamplesTest {

	static final String OR = "../unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf";
	static final String STARTREK = "../unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf";
	static final String SITUATION = "../unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm";

	/**
	 * Largest allowed difference from the exact probability on {@code or.ubf}. With the default 100000 trials
	 * (5000 chains), the standard error of P(OR__a = Yes) is about 0.005; over seeds 1 to 20 the largest
	 * difference seen was 0.011 (0.008 for the parents).
	 */
	static final double TOLERANCE = 0.02;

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
		}
	}

	/**
	 * The Starship query no longer fails; every marginal is a distribution, and the algorithm warns that the
	 * estimate is not reliable.
	 */
	@Test
	public void starshipQueryRunsAndWarns() throws Exception {
		GibbsSamplingSSBNGenerator generator = gibbs(556);
		generator.getGibbsSampler().setSampleSize(20000);
		SSBN ssbn = query(STARTREK, SITUATION, generator, "DangerToSelf", "ST0", "T0");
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
		assertEquals("one Gibbs warning", 1, gibbsWarnings(ssbn));
		GibbsSamplingWarning warning = null;
		for (SSBNWarning w : ssbn.getWarningList()) {
			if (w instanceof GibbsSamplingWarning) {
				warning = (GibbsSamplingWarning) w;
			}
		}
		assertTrue(warning.getDetalhedExplanation(), warning.getEffectiveChainCount() < 30
				|| warning.getLargestStandardError() > 0.02);
		assertTrue(warning.getExplanation(), warning.getExplanation().length() > 0);
	}

	/** The defaults: restarts of 5 sweeps, 100000 trials, a time limit. */
	@Test
	public void defaults() {
		GibbsSamplingSSBNGenerator generator = new GibbsSamplingSSBNGenerator();
		assertEquals(GibbsSamplingSSBNGenerator.DEFAULT_SWEEPS_PER_CHAIN, generator.getGibbsSampler().getSweepsPerChain());
		assertEquals(GibbsSamplingSSBNGenerator.DEFAULT_SAMPLE_SIZE, generator.getGibbsSampler().getSampleSize());
		assertEquals(GibbsSamplingSSBNGenerator.DEFAULT_TIME_LIMIT_MILLIS, generator.getGibbsSampler().getElapsedTimeMillis());
		assertTrue(GibbsSamplingSSBNGenerator.DEFAULT_SWEEPS_PER_CHAIN > 0);
	}
}
