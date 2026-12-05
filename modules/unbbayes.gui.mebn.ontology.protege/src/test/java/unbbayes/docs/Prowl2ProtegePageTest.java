package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.mebn.UbfIO2;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * Tutorial test for the Protégé section of "A PR-OWL 2 ontology in the MEBN editor"
 * ({@code docs/tutorials/prowl2.md}, in Portuguese {@code docs/pt/prowl2.md}), issues #421 and #443.
 * <p>
 * It follows the section's GUI path: it opens the {@code VehicleIdentification.ubf} that the Protégé plug-in's zip
 * ships with "UnBBayes File with PR-OWL 2.0" ({@link UbfIO2}), uses the "Protégé reasoners (for PR-OWL 2)"
 * knowledge base ({@link PROWL2KnowledgeBaseBuilder}) and runs ObjectType(Obj1) as Execute Query does, through
 * {@link MEBNQueryService} with every step of Laskey's algorithm on. Then it checks the section's table: the
 * number of nodes of the SSBN and P(ObjectType__Obj1 = Tracked), two decimals of a percentage.
 * <p>
 * The main table of the pages, with the text-mode plug-in's knowledge base, is checked by {@code Prowl2PageTest}
 * in the text-mode module. <b>If this test fails, the page and UnBBayes disagree.</b> Fix the code, or update the
 * page if the new result is right.
 */
@RunWith(Parameterized.class)
public class Prowl2ProtegePageTest {

	/** The knowledge base of the row this test checks, as MEBN Options names it. */
	static final String KNOWLEDGE_BASE = "Protégé reasoners (for PR-OWL 2)";

	/** The example the page opens: the Protégé zip ships it as {@code examples/VehicleIdentification/}. */
	static final String UBF = "modules/unbbayes.gui.mebn.ontology.protege/examples/VehicleIdentification/VehicleIdentification.ubf";

	/** @return each page with the headers of its table: knowledge base, SSBN nodes, P(Tracked) */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
				{ "docs/tutorials/prowl2.md", "Knowledge base", "SSBN nodes" },
				{ "docs/pt/prowl2.md", "Base de conhecimento", "Nós da SSBN" } });
	}

	/** The header of the probability column, the same in both languages. */
	static final String PROBABILITY = "P(ObjectType__Obj1 = Tracked)";

	/** The SSBN of ObjectType(Obj1), the same for every page. */
	private static ProbabilisticNetwork ssbn;

	private final String pagePath;
	private final TutorialPage page;
	private final String knowledgeBaseHeader, nodesHeader;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param knowledgeBaseHeader the header of the column of knowledge bases
	 * @param nodesHeader the header of the column of SSBN sizes
	 */
	public Prowl2ProtegePageTest(String pagePath, String knowledgeBaseHeader, String nodesHeader) throws Exception {
		this.pagePath = pagePath;
		this.page = TutorialPage.read(pagePath);
		this.knowledgeBaseHeader = knowledgeBaseHeader;
		this.nodesHeader = nodesHeader;
	}

	/** Runs the query once for all pages: loading the ontology and HermiT takes a few seconds. */
	@BeforeClass
	public static void query() throws Exception {
		// HermiT throws AssertionErrors under -ea; ProtegeGuiQueryPathTest turns them off the same way
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader().setClassAssertionStatus(
				org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		Debug.setDebug(false);
		File ubf = TutorialPage.projectFile(UBF);
		assertTrue("Missing " + ubf.getAbsolutePath(), ubf.isFile());
		MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO2.getInstance().load(ubf);
		KnowledgeBase kb = new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		SSBN result = service.executeQuery(mtheory, kb, new LaskeySSBNGenerator(parameters),
				Collections.singletonList(service.createQuery(mtheory, "ObjectType", "Obj1")));
		assertNotNull("SSBN of ObjectType(Obj1)", result);
		ssbn = result.getProbabilisticNetwork();
	}

	/** The row of the Protégé knowledge base: the SSBN's size and P(Tracked). */
	@Test
	public void protegeRow() {
		TutorialPage.Table table = page.tableWithColumn(nodesHeader);
		int knowledgeBaseColumn = table.column(knowledgeBaseHeader), nodesColumn = table.column(nodesHeader),
				probabilityColumn = table.column(PROBABILITY);
		List<String> row = null;
		for (List<String> r : table.rows()) {
			if (KNOWLEDGE_BASE.equals(r.get(knowledgeBaseColumn))) {
				row = r;
			}
		}
		assertNotNull(table.where() + ": a row for " + KNOWLEDGE_BASE, row);
		assertEquals(table.where() + ": nodes of the SSBN", Math.round(table.number(row, nodesColumn)),
				ssbn.getNodeCount());
		ProbabilisticNode query = (ProbabilisticNode) ssbn.getNode("ObjectType__Obj1");
		assertNotNull(pagePath + ": ObjectType__Obj1 in the SSBN", query);
		int tracked = -1;
		for (int s = 0; s < query.getStatesSize(); s++) {
			if ("Tracked".equals(query.getStateAt(s))) {
				tracked = s;
			}
		}
		assertTrue("ObjectType__Obj1 has a state Tracked", tracked >= 0);
		double computed = query.getMarginalAt(tracked);
		assertEquals(table.where() + ": P(Tracked) (computed: " + computed + ")",
				Math.round(table.number(row, probabilityColumn) * 100), Math.round(computed * 10000));
	}
}
