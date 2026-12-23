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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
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
 * Tutorial test for the MEBN quick start ({@code docs/get-started/mebn-quick-start.md}) and its Portuguese
 * version ({@code docs/pt/mebn-inicio-rapido.md}), issue #1212.
 * <p>
 * The quick start ends on one answer: the probabilities of DangerToSelf(ST0, T0) once the Starship MTheory has its
 * first situation. This test does what the page does, without the editor (as {@link MebnPageTest} does for the
 * longer tutorial): it opens {@code StarTrek.ubf}, loads {@code KnowledgeBase_Situation1.plm} as Load Knowledge
 * Base does, runs the query with the editor's default SSBN algorithm, and compares the result with the answer
 * table <em>of the page</em>, to the two decimals of a percentage the page shows. It also checks that the files
 * the page tells the reader to open are where it says, in the plug-in's {@code examples} folder.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the MEBN code changed the answer (fix the
 * code, or update the page, its Portuguese version and {@code tutorials/mebn.md} if the new answer is right), or
 * the page was edited by hand. The timings on the page are not checked: they depend on the computer, and
 * {@code tools/docs-screenshots/time-mebn-quick-start.sh} measures them.
 */
@RunWith(Parameterized.class)
public class MebnQuickStartPageTest {

	/**
	 * A placeholder left in the page by hand or by a script: a word of three or more capitals followed by an
	 * underscore, such as {@code PROGRAM_TABLE} or what is left of {@code PRE_QUERY_SECONDS} when only part of it
	 * was replaced. The model's names never look like this: they mix cases ({@code DangerToSelf__ST0_T0}), and
	 * {@code ST0_} has a digit.
	 */
	static final Pattern PLACEHOLDER = Pattern.compile("\\b[A-Z]{3,}_");

	/** Where the page says the example is, inside the plug-in's folder (and the module's folder). */
	static final String EXAMPLE_FOLDER = "examples/mebn/StarTrek/";

	/**
	 * @return each page with the headers of its answer table: the node, the state and the probability
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/get-started/mebn-quick-start.md", "Node", "State", "Probability" },
			{ "docs/pt/mebn-inicio-rapido.md", "Nó", "Estado", "Probabilidade" },
		});
	}

	private final String pagePath;
	private final String node, state, probability;
	private TutorialPage page;
	private MultiEntityBayesianNetwork mtheory;
	private KnowledgeBase kb;
	private final MEBNQueryService service = new MEBNQueryService();

	/**
	 * @param pagePath the page, from the repository folder
	 * @param node header of the answer table's node column
	 * @param state header of its state column
	 * @param probability header of its probability column
	 */
	public MebnQuickStartPageTest(String pagePath, String node, String state, String probability) {
		this.pagePath = pagePath;
		this.node = node;
		this.state = state;
		this.probability = probability;
	}

	/** Opens the MTheory and loads the situation as Load Knowledge Base does (see {@link MebnPageTest#load}). */
	@Before
	public void load() throws Exception {
		Debug.setDebug(false);
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(MebnPageTest.MTHEORY);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		mtheory = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file);
		kb = PowerLoomKB.getNewInstanceKB();
		// MEBNController.loadFindingsFile: a fresh knowledge base, the file, then the findings into the MTheory
		service.fillKnowledgeBase(mtheory, kb);
		kb.loadModule(TutorialPage.projectFile(MebnPageTest.SITUATION), true);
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

	/**
	 * The page names the example's two files with the path they have inside the plug-in's folder, and that path is
	 * where the module keeps them (the plug-in's ZIP copies the module's {@code examples} folder).
	 */
	@Test
	public void theFilesThePageOpensAreWhereItSays() throws Exception {
		String text = new String(Files.readAllBytes(TutorialPage.projectFile(pagePath).toPath()),
				StandardCharsets.UTF_8);
		for (String name : new String[] { "StarTrek.ubf", "KnowledgeBase_Situation1.plm" }) {
			assertTrue(pagePath + " names " + EXAMPLE_FOLDER + name, text.contains(EXAMPLE_FOLDER + name));
			File file = TutorialPage.projectFile("modules/unbbayes.prs.mebn/" + EXAMPLE_FOLDER + name);
			assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		}
	}

	/**
	 * The page's numbers were filled in after it was written (the timings), so no placeholder may be left, whole or
	 * in part (the review of #2487 found {@code PRE_1.65 s}).
	 */
	@Test
	public void noPlaceholderIsLeft() throws Exception {
		List<String> lines = Files.readAllLines(TutorialPage.projectFile(pagePath).toPath(), StandardCharsets.UTF_8);
		for (int i = 0; i < lines.size(); i++) {
			Matcher m = PLACEHOLDER.matcher(lines.get(i));
			assertTrue(pagePath + ":" + (i + 1) + " has a placeholder: " + lines.get(i).trim(), !m.find());
		}
	}

	/** The last step: every row of the answer table, P(node = state) to two decimals of a percentage. */
	@Test
	public void theAnswer() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(probability);
		Network ssbn = query();
		int nodeColumn = table.column(node), stateColumn = table.column(state);
		int probabilityColumn = table.column(probability);
		List<List<String>> rows = table.rows();
		// the four states of DangerToSelf, so that a table cut short does not pass
		assertEquals(table.where() + ": rows", 4, rows.size());
		for (List<String> row : rows) {
			String name = row.get(nodeColumn);
			ProbabilisticNode n = (ProbabilisticNode) ssbn.getNode(name);
			assertNotNull("Node " + name + " in the SSBN (from " + pagePath + "); it has " + ssbn.getNodes(), n);
			double computed = n.getMarginalAt(stateIndex(n, row.get(stateColumn)));
			assertEquals(table.where() + ", " + name + " = " + row.get(stateColumn) + " (computed: " + computed + ")",
					Math.round(table.number(row, probabilityColumn) * 100), Math.round(computed * 10000));
		}
	}

	/** Runs DangerToSelf(ST0, T0) with the editor's default SSBN algorithm, as {@link MebnPageTest} does. */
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

	private static int stateIndex(ProbabilisticNode node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of node " + node.getName());
	}
}
