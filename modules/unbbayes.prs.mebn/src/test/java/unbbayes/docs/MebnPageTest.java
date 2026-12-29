package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.LpdChecker;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/**
 * Tutorial test for "A first MEBN model and query" ({@code docs/tutorials/mebn.md}) and its Portuguese version
 * ({@code docs/pt/mebn.md}), issues #420 and #443.
 * <p>
 * It does what the page does in the MEBN editor, without the editor: it opens {@code StarTrek.ubf}, loads the
 * situation {@code KnowledgeBase_Situation1.plm} as Load Knowledge Base does (the knowledge base, then the
 * findings copied into the MTheory), queries DangerToSelf(ST0, T0), adds the finding StarshipClass(ST3) =
 * Freighter as the findings pane does, and queries again. Then it reads two tables <em>from the page</em>: the
 * number of findings per random variable, and the probabilities of the query's SSBN before and after the new
 * finding, to the two decimals of a percentage the page shows.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the MEBN code changed a result (fix the
 * code, or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class MebnPageTest {

	/** The MTheory the page uses, from the repository folder. */
	static final String MTHEORY = "modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf";

	/** The situation (findings) the page loads, from the repository folder. */
	static final String SITUATION = "modules/unbbayes.prs.mebn/examples/mebn/StarTrek/KnowledgeBase_Situation1.plm";

	/**
	 * @return each page with the headers of its two tables: the findings (random variable, number of findings)
	 *         and the probabilities (node, state, situation 1, with the new finding)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/mebn.md", "Random variable", "Findings", "Node", "State", "Situation 1",
					"With ST3 = Freighter", "With x", "With LPD 2" },
			{ "docs/pt/mebn.md", "Variável aleatória", "Evidências", "Nó", "Estado", "Situação 1",
					"Com ST3 = Freighter", "Com x", "Com LPD 2" },
		});
	}

	private final String pagePath;
	private final String variable, findings, node, state, situation, withFreighter, withX, withLpd2;
	private TutorialPage page;
	private MultiEntityBayesianNetwork mtheory;
	private KnowledgeBase kb;
	private final MEBNQueryService service = new MEBNQueryService();

	/**
	 * @param pagePath the page, from the repository folder
	 * @param variable header of the findings table's first column
	 * @param findings header of its second column
	 * @param node header of the probabilities table's node column
	 * @param state header of its state column
	 * @param situation header of the column for situation 1
	 * @param withFreighter header of the column with the new finding
	 * @param withX header of the column with the renamed variable
	 * @param withLpd2 header of the column with the table of step 9
	 */
	public MebnPageTest(String pagePath, String variable, String findings, String node, String state,
			String situation, String withFreighter, String withX, String withLpd2) {
		this.pagePath = pagePath;
		this.variable = variable;
		this.findings = findings;
		this.node = node;
		this.state = state;
		this.situation = situation;
		this.withFreighter = withFreighter;
		this.withX = withX;
		this.withLpd2 = withLpd2;
	}

	/** Opens the MTheory and loads the situation as Load Knowledge Base does. */
	@Before
	public void load() throws Exception {
		Debug.setDebug(false);
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(MTHEORY);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		mtheory = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
		kb = PowerLoomKB.getNewInstanceKB();
		// MEBNController.loadFindingsFile: a fresh knowledge base, the file, then the findings into the MTheory
		service.fillKnowledgeBase(mtheory, kb);
		kb.loadModule(TutorialPage.projectFile(SITUATION), true);
		for (ResidentNode resident : mtheory.getDomainResidentNodes()) {
			kb.fillFindings(resident);
		}
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Step 2: the findings pane's counts, for every random variable that has findings, and only those. */
	@Test
	public void findingsPerRandomVariable() {
		Map<String, Integer> loaded = new TreeMap<String, Integer>();
		for (ResidentNode resident : mtheory.getDomainResidentNodes()) {
			int n = resident.getRandomVariableFindingList().size();
			if (n > 0) {
				loaded.put(resident.getName(), n);
			}
		}
		TutorialPage.Table table = page.tableWithColumn(findings);
		Map<String, Integer> onPage = new TreeMap<String, Integer>();
		int variableColumn = table.column(variable), findingsColumn = table.column(findings);
		for (List<String> row : table.rows()) {
			onPage.put(row.get(variableColumn), (int) table.number(row, findingsColumn));
		}
		assertEquals(table.where() + ": findings per random variable", loaded, onPage);
	}

	/** Steps 3 and 4: the query's probabilities, before and after StarshipClass(ST3) = Freighter. */
	@Test
	public void probabilitiesBeforeAndWithTheNewFinding() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(withFreighter);
		assertColumn(table, table.column(situation), query());

		ResidentNode starshipClass = mtheory.getDomainResidentNode("StarshipClass");
		ObjectEntityInstance st3 = mtheory.getObjectEntityContainer().getEntityInstanceByName("ST3");
		assertNotNull("ST3 in the situation", st3);
		// what the findings pane's Add finding button does (MEBNController.createRandomVariableFinding)
		starshipClass.addRandomVariableFinding(new RandomVariableFinding(starshipClass,
				new ObjectEntityInstance[] { st3 }, state(starshipClass, "Freighter"), mtheory));
		assertColumn(table, table.column(withFreighter), query());
	}

	/** Step 7: the places of the three mistakes in the first script, and the warning of the second (#2602). */
	@Test
	public void mistakesInTheScripts() throws Exception {
		String text = new String(Files.readAllBytes(TutorialPage.projectFile(pagePath).toPath()), StandardCharsets.UTF_8).replace("\r", "");
		Matcher script = Pattern.compile("```text\n(.*?)\n```", Pattern.DOTALL).matcher(text.substring(text.indexOf("\n## 7. ")));
		ResidentNode danger = mtheory.getDomainResidentNode("DangerToSelf");

		assertTrue("the script with mistakes", script.find());
		List<LpdDiagnostic> errors = LpdChecker.check(script.group(1), danger, Collections.<String>emptyList());
		assertEquals(errors.toString(), 3, errors.size());
		for (LpdDiagnostic error : errors) {
			assertTrue(pagePath + " must give the place of " + error, text.contains("\n| " + error.getLine() + " | " + error.getColumn() + " | `"));
		}

		assertTrue("the script with a warning", script.find());
		assertTrue(LpdChecker.check(script.group(1), danger, Collections.<String>emptyList()).isEmpty());
		List<LpdDiagnostic> warnings = LpdChecker.warnings(script.group(1), danger);
		assertEquals(warnings.toString(), 1, warnings.size());
		assertEquals(LpdDiagnostic.Code.UNUSED_VARIABLE, warnings.get(0).getCode());
	}

	/**
	 * Step 8: the answer stays when the variable st of DangerToSelf_MFrag is called x, because the table follows (#3472). With the old
	 * table, which earlier versions left, it is the table's last case.
	 */
	@Test
	public void aRenamedVariable() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(withX);
		ResidentNode danger = mtheory.getDomainResidentNode("DangerToSelf");
		String oldTable = danger.getTableFunction();
		assertStates(table, 1, query());
		new ModelController(mtheory).renameOrdinaryVariable(danger.getMFrag().getOrdinaryVariableByName("st"), "x");
		assertTrue(danger.getTableFunction(), danger.getTableFunction().startsWith("if any x have"));
		assertStates(table, 2, query());
		danger.setTableFunction(oldTable);
		assertStates(table, 3, query());
	}

	/** Step 9: the table in LPD 2 (#2594). */
	@Test
	public void aTableThatCounts() throws Exception {
		String text = new String(Files.readAllBytes(TutorialPage.projectFile(pagePath).toPath()), StandardCharsets.UTF_8).replace("\r", "");
		Matcher script = Pattern.compile("```lpd\n(.*?)\n```", Pattern.DOTALL).matcher(text.substring(text.indexOf("\n## 9. ")));
		assertTrue("the script", script.find());
		mtheory.getDomainResidentNode("DangerToSelf").setTableFunction(script.group(1));
		assertStates(page.tableWithColumn(withLpd2), 1, query());
	}

	/** Checks one column of the tables of steps 8 and 9, whose rows are the states of DangerToSelf__ST0_T0. */
	private void assertStates(TutorialPage.Table table, int column, Network ssbn) {
		ProbabilisticNode danger = (ProbabilisticNode) ssbn.getNode("DangerToSelf__ST0_T0");
		assertEquals(table.where() + ": rows", danger.getStatesSize(), table.rows().size());
		for (List<String> row : table.rows()) {
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + row.get(0),
					Math.round(table.number(row, column) * 100),
					Math.round(danger.getMarginalAt(stateIndex(danger, row.get(0))) * 10000));
		}
	}

	/** Runs DangerToSelf(ST0, T0) with the editor's default SSBN algorithm and returns the SSBN. */
	private Network query() throws Exception {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		// the step-by-step log is not read here, and with a log the generator saves every SSBN as an XMLBIF file under
		// examples/MEBN/SSBN, half of this test's time (#2773); HeadlessMebn does the same (#2617)
		generator.setLogEnabled(false);
		Query query = service.createQuery(mtheory, "DangerToSelf", "ST0", "T0");
		// the SSBN algorithm prints a long trace on standard output; keep the build log readable
		PrintStream out = System.out;
		System.setOut(new PrintStream(new ByteArrayOutputStream()));
		SSBN ssbn;
		try {
			ssbn = service.executeQuery(mtheory, kb, generator, Collections.singletonList(query));
		} finally {
			System.setOut(out);
		}
		assertNotNull("SSBN of DangerToSelf(ST0, T0)", ssbn);
		return ssbn.getNetwork();
	}

	/** Checks P(row's node = row's state), in percent with two decimals, for every row of one column. */
	private void assertColumn(TutorialPage.Table table, int column, Network ssbn) {
		assertTrue(table + ": no such column", column > 0);
		int nodeColumn = table.column(node), stateColumn = table.column(state);
		for (List<String> row : table.rows()) {
			String name = row.get(nodeColumn);
			ProbabilisticNode n = (ProbabilisticNode) ssbn.getNode(name);
			assertNotNull("Node " + name + " in the SSBN (from " + pagePath + "); it has " + ssbn.getNodes(), n);
			double computed = n.getMarginalAt(stateIndex(n, row.get(stateColumn)));
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + name + " = "
					+ row.get(stateColumn) + " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	private static int stateIndex(ProbabilisticNode node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of node " + node.getName());
	}

	private static Entity state(ResidentNode resident, String name) {
		for (StateLink link : resident.getPossibleValueLinkList()) {
			if (link.getState().getName().equals(name)) {
				return link.getState();
			}
		}
		throw new AssertionError("State " + name + " of " + resident.getName());
	}
}
