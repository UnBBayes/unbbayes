package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.medg.MEDGUBFIO2;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.medg.ssid.SSIDGenerator;
import unbbayes.prs.medg.ssid.SSIDGeneratorBuilder;
import unbbayes.util.Debug;

/**
 * Tutorial test for "Try multi-entity decision graphs" ({@code docs/tutorials/medg.md}) and its Portuguese
 * version ({@code docs/pt/medg.md}), issues #681 and #443.
 * <p>
 * It does what the page does in the MEBN editor, without the editor: it opens {@code fisher.ubf} with the
 * reader the page chooses (PR-OWL 2 Decision, {@link MEDGUBFIO2}), loads the observations {@code fisher.plm} as
 * Load Knowledge Base does, and queries the decision AllowableCatchVolume(NORTHSEA, YEAR2015) with the SSID
 * generator. Then it reads three tables <em>from the page</em> and checks them:
 * <ul>
 * <li>the surveys: the ObservedFishVolume finding of each year, as loaded;</li>
 * <li>the expected utility of each choice of the 2015 decision, rounded as the editor shows it;</li>
 * <li>the probabilities of ActualFishVolume in 2015, to the two decimals of a percentage the page shows.</li>
 * </ul>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the MEDG code changed a result (fix the
 * code, or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class MedgPageTest {

	/** The model the page opens, from the repository folder. */
	static final String MODEL = "modules/unbbayes.prs.medg/release-examples/fisher/fisher.ubf";

	/** The observations the page loads, from the repository folder. */
	static final String OBSERVATIONS = "modules/unbbayes.prs.medg/release-examples/fisher/fisher.plm";

	/** The decision node of the query in the influence diagram. */
	static final String DECISION = "AllowableCatchVolume__NORTHSEA_YEAR2015";

	/** The chance node whose probabilities the page shows. */
	static final String FISH = "ActualFishVolume__NORTHSEA_YEAR2015";

	/**
	 * @return each page with the headers of its three tables: the surveys (year, observed volume), the decision
	 *         (choice, expected utility) and the fish (state, probability)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/medg.md", "Year", "Observed fish volume", "Catch allowed in 2015", "Expected utility",
					"State", "ActualFishVolume in 2015" },
			{ "docs/pt/medg.md", "Ano", "Volume de peixe observado", "Pesca permitida em 2015", "Utilidade esperada",
					"Estado", "ActualFishVolume em 2015" },
		});
	}

	/** The model with the observations, loaded once for both pages. */
	private static MultiEntityBayesianNetwork model;

	/** The query of the page, AllowableCatchVolume(NORTHSEA, YEAR2015). */
	private static Query query;

	/** The influence diagram of the query, built and compiled once for both pages. */
	private static ProbabilisticNetwork diagram;

	private final String pagePath;
	private final String year, observed, choice, utility, state, fish;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param year header of the surveys table's year column
	 * @param observed header of its observed volume column
	 * @param choice header of the decision table's choice column
	 * @param utility header of its expected utility column
	 * @param state header of the fish table's state column
	 * @param fish header of its probability column
	 */
	public MedgPageTest(String pagePath, String year, String observed, String choice, String utility, String state,
			String fish) {
		this.pagePath = pagePath;
		this.year = year;
		this.observed = observed;
		this.choice = choice;
		this.utility = utility;
		this.state = state;
		this.fish = fish;
	}

	/**
	 * Opens the model, loads the observations as Load Knowledge Base does, and runs the query with the SSID
	 * generator, as the editor does after MEBN Options &gt; SSBN Algorithm &gt; SSID generator.
	 */
	@BeforeClass
	public static void query() throws Exception {
		Debug.setDebug(false);
		File file = TutorialPage.projectFile(MODEL);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		// the reader and the SSID algorithm print a long trace on standard output; keep the build log readable
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		try {
			model = (MultiEntityBayesianNetwork) new MEDGUBFIO2().load(file);
			KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
			MEBNQueryService service = new MEBNQueryService();
			// MEBNController.loadFindingsFile: a fresh knowledge base, the file, then the findings into the model
			service.fillKnowledgeBase(model, kb);
			kb.loadModule(TutorialPage.projectFile(OBSERVATIONS), true);
			for (ResidentNode resident : model.getDomainResidentNodes()) {
				kb.fillFindings(resident);
			}
			// the SSID generator adds the utility nodes to the list of queries: it must be able to grow
			List<Query> queries = new ArrayList<Query>();
			query = service.createQuery(model, "AllowableCatchVolume", "NORTHSEA", "YEAR2015");
			queries.add(query);
			SSBN ssid = service.executeQuery(model, kb, new SSIDGeneratorBuilder().buildSSBNGenerator(), queries);
			assertNotNull("SSID of AllowableCatchVolume(NORTHSEA, YEAR2015)", ssid);
			diagram = ssid.getProbabilisticNetwork();
		} finally {
			System.setOut(out);
		}
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() throws Exception {
		TutorialPage page = TutorialPage.read(pagePath);
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** The model: the surveys of the table, and only those, are the ObservedFishVolume findings loaded. */
	@Test
	public void surveys() throws Exception {
		Map<String, String> loaded = new TreeMap<String, String>();
		for (RandomVariableFinding finding : model.getDomainResidentNode("ObservedFishVolume")
				.getRandomVariableFindingList()) {
			// arguments: the sea, then the year
			loaded.put(finding.getArguments()[1].getInstanceName().toUpperCase(),
					finding.getState().getName());
		}
		TutorialPage.Table table = TutorialPage.read(pagePath).tableWithColumn(observed);
		Map<String, String> onPage = new TreeMap<String, String>();
		for (List<String> row : table.rows()) {
			onPage.put(row.get(table.column(year)).toUpperCase(), row.get(table.column(observed)));
		}
		assertEquals(table.where() + ": the surveys", loaded, onPage);
	}

	/** Step 4: the expected utility of each choice of the 2015 decision, as whole numbers. */
	@Test
	public void expectedUtilities() throws Exception {
		TutorialPage.Table table = TutorialPage.read(pagePath).tableWithColumn(utility);
		TreeVariable decision = node(DECISION);
		assertEquals(table + ": one row per choice", decision.getStatesSize(), table.rows().size());
		for (List<String> row : table.rows()) {
			String name = row.get(table.column(choice));
			double computed = decision.getMarginalAt(stateIndex(decision, name));
			assertEquals(table.where() + ", " + name + " (computed: " + computed + ")",
					Math.round(table.number(row, table.column(utility))), Math.round(computed));
		}
	}

	/** Step 4: P(ActualFishVolume in 2015 = row's state), in percent with two decimals. */
	@Test
	public void fishIn2015() throws Exception {
		TutorialPage.Table table = TutorialPage.read(pagePath).tableWithColumn(fish);
		TreeVariable node = node(FISH);
		assertEquals(table + ": one row per state", node.getStatesSize(), table.rows().size());
		for (List<String> row : table.rows()) {
			String name = row.get(table.column(state));
			double computed = node.getMarginalAt(stateIndex(node, name));
			assertEquals(table.where() + ", " + name + " (computed: " + computed + ")",
					Math.round(table.number(row, table.column(fish)) * 100), Math.round(computed * 10000));
		}
	}

	/**
	 * The SSID window (#687): its title, the diagram's name, is the question asked, and the nodes are laid out
	 * in rows from the top-left corner, so the window doesn't open on an empty part of the drawing. The window
	 * scrolls to the node asked about, which the generator finds by the query.
	 */
	@Test
	public void windowShowsTheQuestionAndTheNodes() {
		assertEquals("SSID: AllowableCatchVolume(NORTHSEA, YEAR2015)", diagram.getName());
		double minX = Double.MAX_VALUE;
		double minY = Double.MAX_VALUE;
		for (Node node : diagram.getNodes()) {
			minX = Math.min(minX, node.getPosition().getX());
			minY = Math.min(minY, node.getPosition().getY());
		}
		assertTrue("leftmost node at " + minX, minX < 100);
		assertTrue("topmost node at " + minY, minY < 100);
		assertEquals("the node asked about", diagram.getNode(DECISION), SSIDGenerator.nodeOf(diagram, query));
	}

	/** @return the node of the influence diagram with this name */
	private static TreeVariable node(String name) {
		Node node = diagram.getNode(name);
		assertNotNull("Node " + name + " in the SSID; it has " + diagram.getNodes(), node);
		return (TreeVariable) node;
	}

	/** @return the index of the state with this name */
	private static int stateIndex(Node node, String name) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(name)) {
				return i;
			}
		}
		throw new AssertionError("No state " + name + " in " + node.getName());
	}
}
