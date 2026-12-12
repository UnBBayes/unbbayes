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
import java.util.Set;
import java.util.TreeSet;

import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.Debug;

/**
 * Tutorial test for "A PR-OWL 2 ontology with the API" ({@code docs/tutorials/prowl2-api.md}) and "A PR-OWL 2
 * ontology in the MEBN editor" ({@code docs/tutorials/prowl2.md}, in Portuguese {@code docs/pt/prowl2.md}),
 * issues #421 and #443.
 * <p>
 * It does what the API page's program does, and what the editor does with the PR-OWL 2 knowledge base: it opens the PR-OWL 2 ontology {@code VehicleIdentification.owl}, uses
 * the individuals and facts of the same ontology as findings, and queries ObjectType(Obj1) with
 * {@link PROWL2TextModeRunner}. Then it reads the page's table, one row per node of the SSBN with its most
 * likely state and that state's probability, and checks that the SSBN has exactly those nodes, and that each
 * node's most likely state and its probability (two decimals of a percentage) match. The three pages have the same table; the Portuguese one has Portuguese headers and decimal commas.
 * <p>
 * The API page's program and its output are checked separately, by {@code tools/plugin-check/run-api-tutorials.sh}.
 * <b>If this test fails, the page and UnBBayes disagree.</b> Fix the code, or update the page if the new result
 * is right.
 */
@RunWith(Parameterized.class)
public class Prowl2PageTest {

	/** @return each page with the headers of its table: node, most likely state, probability */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
				{ "docs/tutorials/prowl2-api.md", "Node", "Most likely state", "Probability" },
				{ "docs/tutorials/prowl2.md", "Node", "Most likely state", "Probability" },
				{ "docs/pt/prowl2.md", "Nó", "Estado mais provável", "Probabilidade" } });
	}

	/** The ontology the page uses: the zip ships it as {@code resources/VehicleIdentification/}. */
	static final String ONTOLOGY =
			"modules/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/VehicleIdentification/VehicleIdentification.owl";

	/** The SSBN of ObjectType(Obj1), the same for every page. */
	private static ProbabilisticNetwork ssbn;

	private final String pagePath;
	private final TutorialPage page;
	private final String nodeHeader, stateHeader, probabilityHeader;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param nodeHeader the header of the column of node names
	 * @param stateHeader the header of the column of most likely states
	 * @param probabilityHeader the header of the column of probabilities
	 */
	public Prowl2PageTest(String pagePath, String nodeHeader, String stateHeader, String probabilityHeader)
			throws Exception {
		this.pagePath = pagePath;
		this.page = TutorialPage.read(pagePath);
		this.nodeHeader = nodeHeader;
		this.stateHeader = stateHeader;
		this.probabilityHeader = probabilityHeader;
	}

	/** Runs the query once for all pages and tests: it takes a few seconds. */
	@BeforeClass
	public static void query() throws Exception {
		Debug.setDebug(false);
		File owl = TutorialPage.projectFile(ONTOLOGY);
		assertTrue("Missing " + owl.getAbsolutePath(), owl.isFile());
		MultiEntityBayesianNetwork mtheory = OWLAPICompatiblePROWL2IO.newInstance().loadMebn(owl);
		PROWL2TextModeRunner runner = new PROWL2TextModeRunner();
		KnowledgeBase kb = new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
		kb = runner.createKnowledgeBase(kb, mtheory);
		kb.loadModule(owl, true);
		kb = runner.fillFindings(mtheory, kb);
		// the SSBN algorithm prints a long trace on standard output; keep the build log readable
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		try {
			ssbn = runner.executeQueryLaskeyAlgorithm(
					Collections.singletonList(runner.buildQuery(mtheory, "ObjectType", "Obj1")), kb, mtheory);
		} finally {
			System.setOut(out);
		}
		assertNotNull("SSBN of ObjectType(Obj1)", ssbn);
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + Prowl2PageTest.class.getName() + " -->",
				Prowl2PageTest.class.getName(), page.testClassName());
	}

	/** The SSBN has exactly the nodes of the table, no more and no less. */
	@Test
	public void ssbnHasTheTableNodes() {
		TutorialPage.Table table = page.tableWithColumn(stateHeader);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			onPage.add(row.get(table.column(nodeHeader)));
		}
		Set<String> computed = new TreeSet<String>();
		for (Node node : ssbn.getNodes()) {
			computed.add(node.getName());
		}
		assertEquals(table.where() + ": the nodes of the SSBN", computed, onPage);
	}

	/** Each node's most likely state and its probability, as in the table. */
	@Test
	public void mostLikelyStates() {
		TutorialPage.Table table = page.tableWithColumn(stateHeader);
		int nodeColumn = table.column(nodeHeader), stateColumn = table.column(stateHeader),
				probabilityColumn = table.column(probabilityHeader);
		for (List<String> row : table.rows()) {
			ProbabilisticNode node = (ProbabilisticNode) ssbn.getNode(row.get(nodeColumn));
			assertNotNull(table.where() + ": node " + row.get(nodeColumn) + " in the SSBN", node);
			int best = 0;
			for (int s = 1; s < node.getStatesSize(); s++) {
				if (node.getMarginalAt(s) > node.getMarginalAt(best)) {
					best = s;
				}
			}
			assertEquals(table.where() + ", " + node.getName() + ": most likely state", row.get(stateColumn),
					node.getStateAt(best));
			double computed = node.getMarginalAt(best);
			assertEquals(table.where() + ", " + node.getName() + " = " + node.getStateAt(best) + " (computed: "
					+ computed + ")", Math.round(table.number(row, probabilityColumn) * 100),
					Math.round(computed * 10000));
		}
	}
}
