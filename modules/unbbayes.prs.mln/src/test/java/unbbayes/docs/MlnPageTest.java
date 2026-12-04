package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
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
 * Tuffy's own parser, the engine that Infer runs. Inference itself needs a PostgreSQL server (#511), so the page
 * shows no inference results and this test checks none.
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
			{ "docs/tutorials/mln.md", "Branch", "Items", "Predicate", "Weight", "Formula" },
			{ "docs/pt/mln.md", "Ramo", "Itens", "Predicado", "Peso", "Fórmula" },
		});
	}

	private final String pagePath;
	private final String branch, items, predicate, weight, formula;
	private TutorialPage page;
	private List<String> predicates, formulas, evidence;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param branch header of the branches table's first column
	 * @param items header of its count column
	 * @param predicate header of the predicates table's first column
	 * @param weight header of the formulas table's weight column
	 * @param formula header of its formula column
	 */
	public MlnPageTest(String pagePath, String branch, String items, String predicate, String weight,
			String formula) {
		this.pagePath = pagePath;
		this.branch = branch;
		this.items = items;
		this.predicate = predicate;
		this.weight = weight;
		this.formula = formula;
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
