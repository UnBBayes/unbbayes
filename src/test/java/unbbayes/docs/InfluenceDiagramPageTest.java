package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.UtilityNode;

/**
 * Tutorial test for "Make a decision with an influence diagram" ({@code docs/tutorials/influence-diagrams.md})
 * and its Portuguese version ({@code docs/pt/diagramas-de-influencia.md}), issue #413.
 * <p>
 * It reads every table of the page and checks it against {@code examples/bn/net/oil-wildcatter.net}: the
 * story's tables (the prior of Oil, the seismic test's results, the two utility tables) against the file, and
 * the expected utilities against the junction tree, after the page's steps: compile; Test = yes; then each
 * result of the seismic test, as the editor does it (findings entered one at a time, propagating after each).
 * Probabilities are checked to the two decimals of a percentage the page shows, utilities to two decimals.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the code changed a result (fix the code,
 * or update the page and its screenshots if the new number is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class InfluenceDiagramPageTest {

	/** The example the page opens, relative to the project folder. */
	static final String NETWORK = "examples/bn/net/oil-wildcatter.net";

	/**
	 * @return each page with the headers of its tables and the words of its "best decision" column
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/influence-diagrams.md", "Probability", "Cost", "Expected utility",
				"Expected utility, Test = yes", "Best decision", "drill", "don't drill" },
			{ "docs/pt/diagramas-de-influencia.md", "Probabilidade", "Custo", "Utilidade esperada",
				"Utilidade esperada, Test = yes", "Melhor decisão", "perfurar", "não perfurar" },
		});
	}

	private final String pagePath;
	private final String probability, cost, expectedUtility, drillAfterTest, best, drill, dontDrill;
	private TutorialPage page;
	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	/**
	 * @param pagePath the page, from the project folder
	 * @param probability header of the prior table of Oil
	 * @param cost header of the utility table of Cost
	 * @param expectedUtility header of the table of Test's expected utilities, after Compile
	 * @param drillAfterTest header of the table of Drill's expected utilities, after Test = yes
	 * @param best header of the column of the best decision, in the table of the seismic results
	 * @param drill the page's word for "drill" in that column
	 * @param dontDrill the page's word for "don't drill" in that column
	 */
	public InfluenceDiagramPageTest(String pagePath, String probability, String cost, String expectedUtility,
			String drillAfterTest, String best, String drill, String dontDrill) {
		this.pagePath = pagePath;
		this.probability = probability;
		this.cost = cost;
		this.expectedUtility = expectedUtility;
		this.drillAfterTest = drillAfterTest;
		this.best = best;
		this.drill = drill;
		this.dontDrill = dontDrill;
	}

	/** Reads the page, opens the network and compiles it, as Compile in the editor does. */
	@Before
	public void compile() throws Exception {
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(NETWORK);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		net = (ProbabilisticNetwork) new NetIO().load(file);
		assertNotNull(net);
		assertTrue(NETWORK + " is an influence diagram", net.isID());
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** "The story": the prior of Oil, one row per state, in percent. */
	@Test
	public void priorOfOil() {
		TutorialPage.Table table = page.tableWithColumn(probability);
		TreeVariable oil = variable("Oil");
		assertEquals(table + ": one row per state of Oil", oil.getStatesSize(), table.rows().size());
		PotentialTable cpt = ((ProbabilisticNode) oil).getProbabilityFunction();
		for (List<String> row : table.rows()) {
			int state = stateIndex(oil, TutorialPage.Table.key(row));
			assertPercent(table, row, table.column(probability), cpt.getValue(state));
		}
	}

	/** "The story": P(Seismic | Oil) when the test is done, one row per amount of oil, one column per result. */
	@Test
	public void resultsOfTheSeismicTest() {
		TutorialPage.Table table = page.tableWithColumn("diffuse");
		TreeVariable oil = variable("Oil"), seismic = variable("Seismic");
		assertEquals(table + ": one row per state of Oil", oil.getStatesSize(), table.rows().size());
		assertEquals(table + ": one column per result, after the first", seismic.getStatesSize() + 1,
				table.header().size());
		PotentialTable cpt = ((ProbabilisticNode) seismic).getProbabilityFunction();
		for (List<String> row : table.rows()) {
			for (int column = 1; column < table.header().size(); column++) {
				// the table of the test that is done: Test = yes
				double value = cell(cpt, new String[] { "Seismic", "Oil", "Test" },
						new String[] { table.header().get(column), TutorialPage.Table.key(row), "yes" });
				assertPercent(table, row, column, value);
			}
		}
	}

	/** "The story": the utility tables of Payoff (one row per option of Drill) and of Cost. */
	@Test
	public void utilityTables() {
		TutorialPage.Table payoff = page.tableWithColumn("soaking");
		TreeVariable oil = variable("Oil"), drillNode = variable("Drill");
		assertEquals(payoff + ": one row per option of Drill", drillNode.getStatesSize(), payoff.rows().size());
		assertEquals(payoff + ": one column per amount of oil, after the first", oil.getStatesSize() + 1,
				payoff.header().size());
		PotentialTable payoffTable = utility("Payoff").getProbabilityFunction();
		for (List<String> row : payoff.rows()) {
			for (int column = 1; column < payoff.header().size(); column++) {
				assertUtility(payoff, row, column, cell(payoffTable, new String[] { "Drill", "Oil" },
						new String[] { TutorialPage.Table.key(row), payoff.header().get(column) }));
			}
		}

		TutorialPage.Table costs = page.tableWithColumn(cost);
		TreeVariable test = variable("Test");
		assertEquals(costs + ": one row per option of Test", test.getStatesSize(), costs.rows().size());
		PotentialTable costTable = utility("Cost").getProbabilityFunction();
		for (List<String> row : costs.rows()) {
			assertUtility(costs, row, costs.column(cost), cell(costTable, new String[] { "Test" },
					new String[] { TutorialPage.Table.key(row) }));
		}
	}

	/** Step 3, "Compile": the expected utility of each option of Test. */
	@Test
	public void expectedUtilitiesOfTheTest() {
		TutorialPage.Table table = page.tableWithColumn(expectedUtility);
		TreeVariable test = variable("Test");
		assertEquals(table + ": one row per option of Test", test.getStatesSize(), table.rows().size());
		for (List<String> row : table.rows()) {
			int option = stateIndex(test, TutorialPage.Table.key(row));
			assertUtility(table, row, table.column(expectedUtility), test.getMarginalAt(option));
		}
	}

	/** Step 4, "Decide to test": Test = yes, then the expected utility of each option of Drill. */
	@Test
	public void expectedUtilitiesOfDrillingAfterDecidingToTest() {
		finding("Test", "yes");
		TutorialPage.Table table = page.tableWithColumn(drillAfterTest);
		TreeVariable drillNode = variable("Drill");
		assertEquals(table + ": one row per option of Drill", drillNode.getStatesSize(), table.rows().size());
		for (List<String> row : table.rows()) {
			int option = stateIndex(drillNode, TutorialPage.Table.key(row));
			assertUtility(table, row, table.column(drillAfterTest), drillNode.getMarginalAt(option));
		}
	}

	/**
	 * Step 5, "Read the test": for each result of the seismic test, its probability once Test = yes, the expected
	 * utility of each option of Drill after Test = yes and that result, and the best option.
	 */
	@Test
	public void bestDecisionForEachResult() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(best);
		TreeVariable seismic = variable("Seismic");
		assertEquals(table + ": one row per result", seismic.getStatesSize(), table.rows().size());
		int pColumn = table.column("P(Seismic)"), yesColumn = table.column("Drill = yes"),
				noColumn = table.column("Drill = no"), bestColumn = table.column(best);
		assertTrue(table + ": columns P(Seismic), Drill = yes, Drill = no", pColumn > 0 && yesColumn > 0
				&& noColumn > 0);
		for (List<String> row : table.rows()) {
			String result = TutorialPage.Table.key(row);
			// as the page does it: a fresh start (Reset beliefs), Test = yes, then the result
			compile();
			seismic = variable("Seismic");
			finding("Test", "yes");
			assertPercent(table, row, pColumn, seismic.getMarginalAt(stateIndex(seismic, result)));
			finding("Seismic", result);
			TreeVariable drillNode = variable("Drill");
			double yes = drillNode.getMarginalAt(stateIndex(drillNode, "yes"));
			double no = drillNode.getMarginalAt(stateIndex(drillNode, "no"));
			assertUtility(table, row, yesColumn, yes);
			assertUtility(table, row, noColumn, no);
			assertEquals(table.where() + ", row " + result + ", column \"" + best + "\"", yes > no ? drill : dontDrill,
					row.get(bestColumn).replace("*", "").trim());
		}
	}

	/**
	 * Step 3, "What the numbers show before a decision is entered" (#627): right after Compile, before Test is
	 * decided, Drill leaves out the cost of the test and Seismic averages "tested" and "not tested". The page
	 * quotes these numbers in prose, so this test pins them: if the editor changes (the open decision of #627),
	 * the page has to change with it.
	 */
	@Test
	public void numbersBeforeADecisionIsEntered() {
		TreeVariable drillNode = variable("Drill");
		assertEquals("Drill = yes, Test not decided", 20.0, drillNode.getMarginalAt(stateIndex(drillNode, "yes")), 0.005);
		assertEquals("Drill = no, Test not decided", 0.0, drillNode.getMarginalAt(stateIndex(drillNode, "no")), 0.005);
		TreeVariable seismic = variable("Seismic");
		// the page writes 28.67 / 34.17 / 37.17 % (28,67 / 34,17 / 37,17 in Portuguese)
		assertEquals("closed", 0.2867, seismic.getMarginalAt(stateIndex(seismic, "closed")), 0.00005);
		assertEquals("open", 0.3417, seismic.getMarginalAt(stateIndex(seismic, "open")), 0.00005);
		assertEquals("diffuse", 0.3717, seismic.getMarginalAt(stateIndex(seismic, "diffuse")), 0.00005);
		String text = String.join(" ", page.lines());
		assertTrue(pagePath + " quotes the Seismic numbers", text.contains(pagePath.contains("/pt/") ? "28,67" : "28.67"));
	}

	/** Enters a finding, as a double-click in the evidence tree does, and propagates. */
	private void finding(String nodeName, String state) {
		TreeVariable node = variable(nodeName);
		node.addFinding(stateIndex(node, state));
		algorithm.propagate();
	}

	/**
	 * @param table a potential or utility table
	 * @param variables names of the table's variables
	 * @param states the state of each, by name
	 * @return the table's value at those states
	 */
	private double cell(PotentialTable table, String[] variables, String[] states) {
		int[] coordinates = new int[table.getVariablesSize()];
		for (int i = 0; i < variables.length; i++) {
			Node variable = net.getNode(variables[i]);
			int index = table.indexOfVariable(variable);
			assertTrue(variables[i] + " in the table", index >= 0);
			coordinates[index] = stateIndex(variable, states[i]);
		}
		// a utility table also holds its own utility node, with one state: index 0; every other variable is given
		for (int i = 0; i < table.getVariablesSize(); i++) {
			Node variable = (Node) table.getVariableAt(i);
			assertTrue(variable.getName() + " of the table is given",
					variable instanceof UtilityNode || Arrays.asList(variables).contains(variable.getName()));
		}
		return table.getValue(coordinates);
	}

	/** Checks a percentage cell to two decimals. */
	private static void assertPercent(TutorialPage.Table table, List<String> row, int column, double computed) {
		assertEquals(table.where() + ", row " + TutorialPage.Table.key(row) + ", column \""
				+ table.header().get(column) + "\" (computed: " + computed + ")",
				Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
	}

	/** Checks a utility cell to two decimals. */
	private static void assertUtility(TutorialPage.Table table, List<String> row, int column, double computed) {
		assertEquals(table.where() + ", row " + TutorialPage.Table.key(row) + ", column \""
				+ table.header().get(column) + "\" (computed: " + computed + ")",
				Math.round(table.number(row, column) * 100), Math.round(computed * 100));
	}

	private TreeVariable variable(String name) {
		Node node = net.getNode(name);
		assertNotNull("Node " + name + " in " + NETWORK + " (from " + pagePath + ")", node);
		return (TreeVariable) node;
	}

	private UtilityNode utility(String name) {
		Node node = net.getNode(name);
		assertNotNull("Node " + name + " in " + NETWORK + " (from " + pagePath + ")", node);
		return (UtilityNode) node;
	}

	private static int stateIndex(Node node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of node " + node.getName() + " in " + NETWORK);
	}
}
