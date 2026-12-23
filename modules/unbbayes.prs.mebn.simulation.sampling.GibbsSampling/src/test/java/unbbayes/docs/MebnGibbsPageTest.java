package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.simulation.sampling.GibbsSamplingSSBNGenerator;
import unbbayes.prs.mebn.simulation.sampling.GibbsSamplingWarning;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * Tutorial test for the Gibbs sampling section of "A first MEBN model and query" ({@code docs/tutorials/mebn.md})
 * and of its Portuguese version ({@code docs/pt/mebn.md}), issues #556 and #675 (since #675 no row warns: Gibbs
 * answers the Starship query within the tolerance). The pages' marker names
 * {@code MebnPageTest} (in the MEBN module); this test lives here because it needs the MEBN Gibbs plug-in.
 * <p>
 * The section's table has one row per probability: the query (OR(a) on {@code or.ubf}, or DangerToSelf(ST0, T0)
 * on the Starship situation), the node and state, the Gibbs estimate, the exact value of the default algorithm,
 * and whether Gibbs warns that its estimate is not reliable. The GUI has no seed (#551); like the screenshot
 * scenario ({@code tools/docs-screenshots/MebnGibbsTutorial.java}) this test gives the sampler the seed
 * {@link #SEED} and no time limit, so the Gibbs column is checked to two decimals. For rows without a warning,
 * it also checks what the page says about any run: the estimate is within {@link #TOLERANCE_POINTS} of the
 * exact value (see {@code GibbsSamplingSSBNExamplesTest} for the seeds behind it).
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Fix the code, or update the page and its
 * screenshots if the new result is right.
 */
@RunWith(Parameterized.class)
public class MebnGibbsPageTest {

	/** The seed of the sampler, the same as in the screenshot scenario. */
	static final long SEED = 556L;

	/** The tolerance the page states for a run without a warning, in percentage points. */
	static final double TOLERANCE_POINTS = 2.0;

	static final String OR = "modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf";
	static final String STARTREK = "modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf";
	static final String SITUATION = "modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm";

	/** @return each page with the headers of its table and its words for yes and no */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/mebn.md", "Query", "Node = state", "Gibbs", "Exact", "Gibbs warns", "yes", "no" },
			{ "docs/pt/mebn.md", "Consulta", "Nó = estado", "Gibbs", "Exato", "Gibbs avisa", "sim", "não" },
		});
	}

	/**
	 * The four answers the pages show, computed once for both pages (#2772): each page lists the same three rows
	 * of the same seeded queries, so the English and Portuguese runs checked the same numbers but ran every query
	 * twice. The Gibbs runs are seeded and have no time limit, so a second run gave the same SSBN. Each page still
	 * checks every row against them.
	 */
	private static SSBN orGibbs, orExact, starshipGibbs, starshipExact;

	private final String pagePath, query, nodeState, gibbs, exact, warns, yes, no;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param query header of the query column
	 * @param nodeState header of the node = state column
	 * @param gibbs header of the Gibbs column
	 * @param exact header of the exact column
	 * @param warns header of the warning column
	 * @param yes the page's word for a warning
	 * @param no the page's word for no warning
	 */
	public MebnGibbsPageTest(String pagePath, String query, String nodeState, String gibbs, String exact,
			String warns, String yes, String no) {
		this.pagePath = pagePath;
		this.query = query;
		this.nodeState = nodeState;
		this.gibbs = gibbs;
		this.exact = exact;
		this.warns = warns;
		this.yes = yes;
		this.no = no;
	}

	/** Every row: the seeded Gibbs value, the exact value, the warning, and the tolerance without a warning. */
	@Test
	public void gibbsTableMatchesUnBBayes() throws Exception {
		Debug.setDebug(false);
		TutorialPage page = TutorialPage.read(pagePath);
		TutorialPage.Table table = page.tableWithColumn(warns);
		assertEquals(table + ": three rows", 3, table.rows().size());
		for (List<String> row : table.rows()) {
			String q = row.get(table.column(query));
			SSBN sampled, computed;
			if (q.startsWith("OR")) {
				orGibbs = orGibbs != null ? orGibbs : orQuery(gibbs());
				orExact = orExact != null ? orExact : orQuery(laskey());
				sampled = orGibbs;
				computed = orExact;
			} else if (q.startsWith("DangerToSelf")) {
				starshipGibbs = starshipGibbs != null ? starshipGibbs : starshipQuery(gibbs());
				starshipExact = starshipExact != null ? starshipExact : starshipQuery(laskey());
				sampled = starshipGibbs;
				computed = starshipExact;
			} else {
				throw new AssertionError(table.where() + ": unknown query " + q);
			}
			String[] cell = row.get(table.column(nodeState)).split("=");
			String node = cell[0].trim(), state = cell[1].trim();
			double g = percent(sampled, node, state), e = percent(computed, node, state);
			String where = table.where() + ", " + q + ", " + node + " = " + state;
			assertEquals(where + ", Gibbs (computed: " + g + ")", Math.round(table.number(row, table.column(gibbs)) * 100),
					Math.round(g * 100));
			assertEquals(where + ", exact (computed: " + e + ")", Math.round(table.number(row, table.column(exact)) * 100),
					Math.round(e * 100));
			boolean warned = warned(sampled);
			assertEquals(where + ", warning", warned ? yes : no, row.get(table.column(warns)));
			if (!warned) {
				assertTrue(where + ": " + g + " vs " + e, Math.abs(g - e) <= TOLERANCE_POINTS);
			}
		}
	}

	private static double percent(SSBN ssbn, String node, String state) {
		ProbabilisticNode n = (ProbabilisticNode) ssbn.getNetwork().getNode(node);
		assertNotNull(node + " in " + ssbn.getNetwork().getNodes(), n);
		return 100 * n.getMarginalAt(n.getStateIndex(state));
	}

	private static boolean warned(SSBN ssbn) {
		if (ssbn.getWarningList() != null) {
			for (SSBNWarning warning : ssbn.getWarningList()) {
				if (warning instanceof GibbsSamplingWarning) {
					return true;
				}
			}
		}
		return false;
	}

	private static LaskeyAlgorithmParameters parameters() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		return parameters;
	}

	/** The default algorithm (exact). */
	private static LaskeySSBNGenerator laskey() {
		return new LaskeySSBNGenerator(parameters());
	}

	/** Grounded Gibbs Sampling with its defaults, seeded and without a time limit, as the scenario sets it. */
	private static LaskeySSBNGenerator gibbs() {
		GibbsSamplingSSBNGenerator generator = new GibbsSamplingSSBNGenerator(parameters());
		generator.getGibbsSampler().setRandom(new Random(SEED));
		generator.getGibbsSampler().setElapsedTimeMillis(Long.MAX_VALUE);
		return generator;
	}

	private static SSBN orQuery(LaskeySSBNGenerator generator) throws Exception {
		return query(OR, null, generator, "OR", "a");
	}

	private static SSBN starshipQuery(LaskeySSBNGenerator generator) throws Exception {
		return query(STARTREK, SITUATION, generator, "DangerToSelf", "ST0", "T0");
	}

	/** Opens an MTheory afresh, loads a situation (or none) as Load Knowledge Base does, and runs one query. */
	private static SSBN query(String mtheory, String situation, LaskeySSBNGenerator generator, String variable,
			String... arguments) throws Exception {
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		File file = TutorialPage.projectFile(mtheory);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		MEBNQueryService service = new MEBNQueryService();
		service.fillKnowledgeBase(mebn, kb);
		if (situation != null) {
			kb.loadModule(TutorialPage.projectFile(situation), true);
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
}
