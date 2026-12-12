package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import tuffy.mln.Clause;
import tuffy.mln.MarkovLogicNetwork;
import tuffy.util.UIMan;
import unbbayes.prs.mln.Janela;

/**
 * Tutorial test for "Try Markov logic networks" ({@code docs/tutorials/mln.md}) and its Portuguese version
 * ({@code docs/pt/mln.md}), an experimental plug-in, issues #503 and #443.
 * <p>
 * It loads the smoke example into the MLN window's panel ({@link Janela}) the way its three Load buttons do, and
 * reads what the window lists in its tree ({@link Janela#simpleTree(int)}): the predicates, the formulas and the
 * evidence. Then it reads three tables <em>from the page</em> and checks them against the window: how many items
 * each branch has, the predicates, and the formulas with their weights. The weights are also checked against
 * Tuffy's own parser, the engine that Infer runs.
 * <p>
 * Infer (#511) needs a PostgreSQL server, which CI doesn't have, so this test checks the page's Infer tables
 * without one: the exact column against an exact computation (every possible world of the example is enumerated
 * here, from the program and the evidence Tuffy reads), and Tuffy's columns against stored Infer output,
 * {@value MlnInferRecorder#RECORD}, which {@link MlnInferRecorder} records with a real server. Tuffy samples, so its
 * numbers change from run to run (#663); the stored runs make the page's numbers reproducible.
 * <p>
 * The panel is created in this module's folder, where {@code plugins/unbbayes.prs.mln/parameters.txt} is, so it
 * finds its parameters (#509).
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the plug-in now reads the example
 * differently (fix the code, or update the page and its screenshots if the new result is right), or the page was
 * edited by hand.
 */
@RunWith(Parameterized.class)
public class MlnPageTest {

	/** The example's folder, from the repository folder. */
	static final String SAMPLES = "modules/unbbayes.prs.mln/samples/smoke/";

	/**
	 * @return each page with the headers of its three tables: the branches (branch, items), the predicates
	 *         (predicate) and the formulas (weight, formula), and the names of the three branches
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/mln.md", "Branch", "Items", "Predicate", "Weight", "Formula",
				new String[] { "Most likely world", "Infer runs that agree (of 10)", "smokes", "doesn't smoke",
						"Exact", "Tuffy, lowest", "Tuffy, highest", "not listed" } },
			{ "docs/pt/mln.md", "Ramo", "Itens", "Predicado", "Peso", "Fórmula",
				new String[] { "Mundo mais provável", "Execuções do Infer que concordam (de 10)", "fuma", "não fuma",
						"Exata", "Tuffy, menor", "Tuffy, maior", "não listada" } },
		});
	}

	private final String pagePath;
	private final String branch, items, predicate, weight, formula;
	/** Headers and words of the Infer tables, see {@link #pages()} */
	private final String[] infer;
	private TutorialPage page;
	private List<String> predicates, formulas, evidence;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param branch header of the branches table's first column
	 * @param items header of its count column
	 * @param predicate header of the predicates table's first column
	 * @param weight header of the formulas table's weight column
	 * @param formula header of its formula column
	 * @param infer the Infer tables: the MAP table's world column, its count column, the words for smokes and
	 *        doesn't smoke; the marginals table's exact, lowest and highest columns, and the text for not listed
	 */
	public MlnPageTest(String pagePath, String branch, String items, String predicate, String weight,
			String formula, String[] infer) {
		this.pagePath = pagePath;
		this.branch = branch;
		this.items = items;
		this.predicate = predicate;
		this.weight = weight;
		this.formula = formula;
		this.infer = infer;
	}

	/** Loads the three files as the window's Load buttons do, and reads the window's tree. */
	@Before
	public void load() throws Exception {
		page = TutorialPage.read(pagePath);
		Janela window = new Janela();
		set(window, "MLNFile", sample("prog.mln").getPath());
		set(window, "EvdFile", sample("evidence.db").getPath());
		set(window, "QryFile", sample("query.db").getPath());
		window.simpleTree(0);
		predicates = get(window, "predicates");
		formulas = get(window, "formulas");
		evidence = get(window, "evidences");
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Step 2: the three branches of the tree and how many items each has. */
	@Test
	public void branchCounts() {
		TutorialPage.Table table = page.tableWithColumn(items);
		assertEquals(table + ": one row per branch", 3, table.rows().size());
		int[] expected = { predicates.size(), formulas.size(), evidence.size() };
		int countColumn = table.column(items);
		for (int i = 0; i < expected.length; i++) {
			List<String> row = table.rows().get(i);
			assertEquals(table.where() + ", " + row.get(table.column(branch)), expected[i],
					(int) table.number(row, countColumn));
		}
	}

	/** Step 2: the predicates, in the window's order. */
	@Test
	public void predicates() {
		TutorialPage.Table table = page.tableWithColumn(predicate);
		List<String> onPage = new ArrayList<String>();
		for (List<String> row : table.rows()) {
			onPage.add(row.get(table.column(predicate)));
		}
		assertEquals(table.where() + ": the predicates", predicates, onPage);
	}

	/**
	 * Step 2: the formulas, in the window's order, each a weight and a clause; the weights are also those Tuffy
	 * reads from the program.
	 */
	@Test
	public void formulasAndWeights() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(formula);
		assertEquals(table + ": one row per formula", formulas.size(), table.rows().size());
		UIMan.setSilent(true);
		MarkovLogicNetwork mln = new MarkovLogicNetwork();
		mln.loadProgramsButNotNormalizeClauses(new String[] { sample("prog.mln").getPath() });
		List<Clause> clauses = mln.getAllUnnormalizedClauses();
		assertEquals("Tuffy reads as many formulas as the window lists", formulas.size(), clauses.size());
		for (int i = 0; i < formulas.size(); i++) {
			// the window lists a formula as its line in the program: the weight, spaces, the clause
			String[] parts = formulas.get(i).trim().split("\\s+", 2);
			List<String> row = table.rows().get(i);
			assertEquals(table.where() + ", row " + (i + 1) + ": the formula", parts[1].trim(),
					row.get(table.column(formula)));
			double onPage = table.number(row, table.column(weight));
			assertEquals(table.where() + ", row " + (i + 1) + ": the weight in the window",
					Double.parseDouble(parts[0]), onPage, 1e-9);
			assertEquals(table.where() + ", row " + (i + 1) + ": the weight Tuffy reads", clauses.get(i).getWeight(),
					onPage, 1e-9);
		}
	}

	/**
	 * Step 4, MAP: the most likely world (from {@link SmokeWorlds}) and, per person, how many stored Infer runs
	 * agree with it.
	 */
	@Test
	public void mapTable() throws Exception {
		SmokeWorlds worlds = new SmokeWorlds(sample("prog.mln"), sample("evidence.db"));
		InferRuns runs = InferRuns.read(TutorialPage.projectFile("modules/unbbayes.prs.mln/" + MlnInferRecorder.RECORD));
		assertEquals("stored runs", MlnInferRecorder.RUNS, runs.count());
		TutorialPage.Table table = page.tableWithColumn(infer[0]);
		assertEquals(table + ": one row per person", worlds.people().size(), table.rows().size());
		for (List<String> row : table.rows()) {
			String person = TutorialPage.Table.key(row);
			boolean smokes = worlds.mostLikely(person);
			String world = row.get(table.column(infer[0])).trim();
			assertTrue(table.where() + ", " + person + ": \"" + world + "\" should start with \""
					+ (smokes ? infer[2] : infer[3]) + "\"", world.startsWith(smokes ? infer[2] : infer[3]));
			assertEquals(table.where() + ", " + person + ": runs that agree", runs.mapAgrees(person, smokes),
					(int) table.number(row, table.column(infer[1])));
		}
	}

	/**
	 * Step 4, marginals: the exact probability that each person in question smokes ({@link SmokeWorlds}), and the
	 * lowest and highest of Tuffy's estimates in the stored Infer runs, or "not listed" if Tuffy never listed one.
	 */
	@Test
	public void marginalsTable() throws Exception {
		SmokeWorlds worlds = new SmokeWorlds(sample("prog.mln"), sample("evidence.db"));
		InferRuns runs = InferRuns.read(TutorialPage.projectFile("modules/unbbayes.prs.mln/" + MlnInferRecorder.RECORD));
		TutorialPage.Table table = page.tableWithColumn(infer[4]);
		List<String> asked = new ArrayList<String>();
		for (String person : worlds.people()) {
			if (!worlds.isEvidence(person)) {
				asked.add(person);
			}
		}
		assertEquals(table + ": one row per person in question", asked.size(), table.rows().size());
		for (int i = 0; i < asked.size(); i++) {
			List<String> row = table.rows().get(i);
			String person = asked.get(i);
			assertEquals(table.where() + ", row " + (i + 1), person, TutorialPage.Table.key(row));
			assertEquals(table.where() + ", " + person + ": exact", 100 * worlds.probabilityOfSmoking(person),
					table.number(row, table.column(infer[4])), 0.005);
			List<Double> estimates = runs.marginals(person);
			int low = table.column(infer[5]), high = table.column(infer[6]);
			if (estimates.isEmpty()) {
				assertEquals(table.where() + ", " + person, infer[7], row.get(low).trim());
				assertEquals(table.where() + ", " + person, infer[7], row.get(high).trim());
			} else {
				assertEquals(table.where() + ", " + person + ": lowest", Collections.min(estimates),
						table.number(row, low), 1e-9);
				assertEquals(table.where() + ", " + person + ": highest", Collections.max(estimates),
						table.number(row, high), 1e-9);
			}
		}
	}

	private static File sample(String name) {
		File file = TutorialPage.projectFile(SAMPLES + name);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		return file;
	}

	private static void set(Janela window, String field, String value) throws Exception {
		Field f = Janela.class.getDeclaredField(field);
		f.setAccessible(true);
		f.set(window, value);
	}

	@SuppressWarnings("unchecked")
	private static List<String> get(Janela window, String field) throws Exception {
		Field f = Janela.class.getDeclaredField(field);
		f.setAccessible(true);
		List<String> list = (List<String>) f.get(window);
		assertNotNull(field, list);
		return list;
	}
}
