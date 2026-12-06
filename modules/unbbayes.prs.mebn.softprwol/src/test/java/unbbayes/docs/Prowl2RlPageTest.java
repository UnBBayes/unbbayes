package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.mebn.UbfIO2RL;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.extension.triplestore.TriplestoreKnowledgeBase;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.triplestore.MemoryTriplestore;
import unbbayes.util.Debug;

/**
 * Tutorial test for the PR-OWL 2 RL section of "A PR-OWL 2 ontology in the MEBN editor"
 * ({@code docs/tutorials/prowl2.md}, in Portuguese {@code docs/pt/prowl2.md}), issues #421 and #606.
 * <p>
 * It opens the {@code FraudInPublicProcurement.ubf} that the plug-in's zip ships with "UnBBayes File with PR-OWL 2
 * RL" ({@link UbfIO2RL}), uses the Triplestore Reasoner ({@link TriplestoreKnowledgeBase}) and runs
 * isSuspiciousProcurement(procurement1) as Execute Query does, through {@link MEBNQueryService} with every step of
 * Laskey's algorithm on. Then it checks the section's two tables: the size of the SSBN and P(true) of the query,
 * and P(true) of the other nodes the page lists, two decimals of a percentage.
 * <p>
 * The page loads the files into a GraphDB repository. A build has no GraphDB server, so the knowledge base here
 * queries a {@link MemoryTriplestore} loaded with the same three files. It gives the same SSBN as GraphDB 10.8 with
 * the OWL 2 RL rule set: the data states every fact the queries ask for, and the store adds the one inference they
 * need (every individual is the same as itself). The page's numbers were read from the GUI connected to GraphDB.
 * <p>
 * The reader opens files through Protégé, which needs a display, so the test is skipped when headless; CI runs the
 * page tests under xvfb. <b>If this test fails, the page and UnBBayes disagree.</b> Fix the code, or update the
 * page if the new result is right.
 */
@RunWith(Parameterized.class)
public class Prowl2RlPageTest {

	/** The plug-in's module, from the repository folder. */
	static final String MODULE = "modules/unbbayes.prs.mebn.softprwol/";

	/** The query's node in the SSBN. */
	static final String QUERY = "isSuspiciousProcurement__procurement1";

	/** The header of the query's probability column, the same in both languages. */
	static final String PROBABILITY = "P(" + QUERY + " = true)";

	/** The header of the probability column of the table of other nodes, the same in both languages. */
	static final String TRUE = "P(true)";

	/** @return each page with the headers of its tables: SSBN nodes, node */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
				{ "docs/tutorials/prowl2.md", "SSBN nodes", "Node" },
				{ "docs/pt/prowl2.md", "Nós da SSBN", "Nó" } });
	}

	/** The SSBN of isSuspiciousProcurement(procurement1), the same for every page. */
	private static ProbabilisticNetwork ssbn;

	private final String pagePath;
	private final TutorialPage page;
	private final String nodesHeader, nodeHeader;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param nodesHeader the header of the column of SSBN sizes
	 * @param nodeHeader the header of the column of node names in the table of other nodes
	 */
	public Prowl2RlPageTest(String pagePath, String nodesHeader, String nodeHeader) throws Exception {
		this.pagePath = pagePath;
		this.page = TutorialPage.read(pagePath);
		this.nodesHeader = nodesHeader;
		this.nodeHeader = nodeHeader;
	}

	/** Runs the query once for all pages: opening the ontology through Protégé takes a few seconds. */
	@BeforeClass
	public static void query() throws Exception {
		Assume.assumeFalse("needs a display: the PR-OWL 2 RL reader opens files through Protégé",
				GraphicsEnvironment.isHeadless());
		Debug.setDebug(false);
		File ubf = TutorialPage.projectFile(MODULE + "examples/FraudInPublicProcurement.ubf");
		assertTrue("Missing " + ubf.getAbsolutePath(), ubf.isFile());
		MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO2RL.getInstance().load(ubf);
		TriplestoreKnowledgeBase kb = (TriplestoreKnowledgeBase) TriplestoreKnowledgeBase.getInstance(mtheory);
		// the three files the page loads into GraphDB
		kb.getTriplestoreController().setTriplestore(new MemoryTriplestore(
				TutorialPage.projectFile(MODULE + "pr-owl/pr-owl2rl.owl"),
				TutorialPage.projectFile(MODULE + "examples/FraudInPublicProcurement.owl"),
				TutorialPage.projectFile(MODULE + "examples/FraudInPublicProcurement-data.ttl")));
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		SSBN result = service.executeQuery(mtheory, kb, new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(mtheory, "isSuspiciousProcurement", "procurement1")));
		assertNotNull("SSBN of isSuspiciousProcurement(procurement1)", result);
		ssbn = result.getProbabilisticNetwork();
	}

	/**
	 * @param node a node of the SSBN
	 * @return P(node = true)
	 */
	private double probabilityOfTrue(String node) {
		ProbabilisticNode n = (ProbabilisticNode) ssbn.getNode(node);
		assertNotNull(pagePath + ": " + node + " in the SSBN", n);
		for (int s = 0; s < n.getStatesSize(); s++) {
			if ("true".equals(n.getStateAt(s))) {
				return n.getMarginalAt(s);
			}
		}
		throw new AssertionError(node + " has no state true");
	}

	/** The table of the query: the SSBN's size and P(true). */
	@Test
	public void queryRow() {
		TutorialPage.Table table = page.tableWithColumn(PROBABILITY);
		assertEquals(table.where() + ": one row", 1, table.rows().size());
		List<String> row = table.rows().get(0);
		assertEquals(table.where() + ": nodes of the SSBN", Math.round(table.number(row, table.column(nodesHeader))),
				ssbn.getNodeCount());
		double computed = probabilityOfTrue(QUERY);
		assertEquals(table.where() + ": " + PROBABILITY + " (computed: " + computed + ")",
				Math.round(table.number(row, table.column(PROBABILITY)) * 100), Math.round(computed * 10000));
	}

	/** The table of the other nodes: P(true) of each. */
	@Test
	public void otherNodes() {
		TutorialPage.Table table = page.tableWithColumn(TRUE);
		int nodeColumn = table.column(nodeHeader), trueColumn = table.column(TRUE);
		assertFalse(table.where() + ": no rows", table.rows().isEmpty());
		for (List<String> row : table.rows()) {
			String node = row.get(nodeColumn).replace("`", "").trim();
			double computed = probabilityOfTrue(node);
			assertEquals(table.where() + ": P(" + node + " = true) (computed: " + computed + ")",
					Math.round(table.number(row, trueColumn) * 100), Math.round(computed * 10000));
		}
	}
}
