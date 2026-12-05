package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.NetIO;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.learning.incrementalLearning.controller.ILController;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for "Update a network with new data" ({@code docs/tutorials/incremental-learning.md}) and its
 * Portuguese version ({@code docs/pt/aprendizagem-incremental.md}), issues #415 and #443.
 * <p>
 * It does what the page does with Tools &gt; Incremental Learning, through the same classes: a first update of
 * the network learned from {@code Chest_Clinic.txt} with that file and no frontier set, then a second update
 * with the frontier set of the first and the new cases. The plug-in then learns the tables of the revised
 * structure from the new cases ({@code ProbabilisticController}, which needs the GUI); this test does the same
 * with {@code TextModeLearningToolkit}. Then it reads three tables <em>from the page</em>: the arcs the update
 * adds, the probabilities before and after, and P(Tuberculose = Present) given Asia = Visit, each checked to
 * the two decimals of a percentage the page shows.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the incremental learning code changed a
 * result (fix the code, or update the page and its screenshots if the new result is right), or the page was
 * edited by hand.
 */
@RunWith(Parameterized.class)
public class IncrementalLearningPageTest {

	/** The example folder of the plug-in, from the repository folder. */
	static final String EXAMPLES = "modules/unbbayes.learning.incrementalLearning/examples/";

	/**
	 * @return each page with the headers of its tables: the added arcs (from, to), the probabilities (node,
	 *         state, before, after the new cases) and the probabilities given Asia = Visit (before, after)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/incremental-learning.md", "From", "To", "Node", "State", "Before",
				"After the new cases", "Before, given Asia = Visit", "After, given Asia = Visit" },
			{ "docs/pt/aprendizagem-incremental.md", "De", "Para", "Nó", "Estado", "Antes",
				"Depois dos casos novos", "Antes, dado Asia = Visit", "Depois, dado Asia = Visit" },
		});
	}

	private final String pagePath;
	private final String from, to, node, state, before, after, beforeVisit, afterVisit;
	private TutorialPage page;
	private Set<String> arcsBefore, arcsAfterFirstUpdate, arcsAfter;
	private ProbabilisticNetwork learnedBefore, learnedAfter;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param from header of the added arcs' first column
	 * @param to header of their second column
	 * @param node header of the node column
	 * @param state header of the state column
	 * @param before header of the column before the update
	 * @param after header of the column after the new cases
	 * @param beforeVisit header of the column given Asia = Visit, before the update
	 * @param afterVisit header of the column given Asia = Visit, after it
	 */
	public IncrementalLearningPageTest(String pagePath, String from, String to, String node, String state,
			String before, String after, String beforeVisit, String afterVisit) {
		this.pagePath = pagePath;
		this.from = from;
		this.to = to;
		this.node = node;
		this.state = state;
		this.before = before;
		this.after = after;
		this.beforeVisit = beforeVisit;
		this.afterVisit = afterVisit;
	}

	/** Runs the two updates of the page and learns the tables before and after. */
	@Before
	public void update() throws Exception {
		page = TutorialPage.read(pagePath);
		File networkFile = example("Chest_Clinic_learned.net");
		File firstCases = example("Chest_Clinic.txt");
		File newCases = example("Chest_Clinic_new_cases.txt");
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(networkFile);
		arcsBefore = arcs(net);
		learnedBefore = learnTables(net, firstCases);

		// first run of Tools > Incremental Learning: no frontier set (Cancel), the cases the network came from
		List<Object> frontierSet = new ArrayList<Object>();
		updateWith(net, frontierSet, firstCases);
		arcsAfterFirstUpdate = arcs(net);
		// second run: the frontier set saved by the first, and the new cases
		updateWith(net, frontierSet, newCases);
		arcsAfter = arcs(net);
		learnedAfter = learnTables(net, newCases);
	}

	private static File example(String name) {
		File file = TutorialPage.projectFile(EXAMPLES + name);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		return file;
	}

	/** What ILController does in one run of the plug-in: revises net's structure, updates frontierSet. */
	private static void updateWith(ProbabilisticNetwork net, List<Object> frontierSet, File data) throws Exception {
		TextModeConstructionController reader = new TextModeConstructionController(data, net);
		new ILController(net, frontierSet, new ArrayList<Node>(reader.getVariablesList()), reader.getMatrix(),
				reader.getRepeatingRows(), reader.getCaseNumber(), reader.isCompacted());
	}

	/** A compiled network with the arcs of net and tables learned from data, as the plug-in shows it. */
	private static ProbabilisticNetwork learnTables(ProbabilisticNetwork net, File data) throws Exception {
		TextModeConstructionController reader = new TextModeConstructionController(data, net);
		List<LearningNode> variables = reader.getVariablesList();
		TextModeLearningToolkit learner = new TextModeLearningToolkit(net, variables);
		learner.setData(variables, reader.getMatrix(), reader.getRepeatingRows(), reader.getCaseNumber(),
				reader.isCompacted());
		learner.buildNet(false);
		learner.runParameterLearning(variables, reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber());
		ProbabilisticNetwork learned = learner.getLearnedNet();
		assertNotNull(learned);
		new JunctionTreeAlgorithm(learned).run();
		return learned;
	}

	private static Set<String> arcs(ProbabilisticNetwork net) {
		Set<String> arcs = new TreeSet<String>();
		for (Node child : net.getNodes()) {
			for (Node parent : child.getParents()) {
				arcs.add(parent.getName() + " -> " + child.getName());
			}
		}
		return arcs;
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Section 2: the first update, without a frontier set, keeps the structure. */
	@Test
	public void firstUpdateKeepsTheStructure() {
		assertEquals(arcsBefore, arcsAfterFirstUpdate);
	}

	/** Section 3: the table of added arcs lists exactly the arcs the second update adds, and none is removed. */
	@Test
	public void addedArcs() {
		TutorialPage.Table table = page.tableWithColumn(to);
		int fromColumn = table.column(from), toColumn = table.column(to);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			onPage.add(row.get(fromColumn) + " -> " + row.get(toColumn));
		}
		Set<String> added = new TreeSet<String>(arcsAfter);
		added.removeAll(arcsBefore);
		assertEquals(table.where() + ": the added arcs", added, onPage);
		assertTrue("no arc is removed: " + arcsAfter, arcsAfter.containsAll(arcsBefore));
	}

	/** Section 3: one row per node, before the update and after the new cases. */
	@Test
	public void probabilitiesBeforeAndAfter() {
		TutorialPage.Table table = page.tableWithColumn(after);
		assertEquals(table + ": one row per node", learnedAfter.getNodeCount(), table.rows().size());
		assertColumn(table, table.column(before), learnedBefore);
		assertColumn(table, table.column(after), learnedAfter);
	}

	/** Section 4: P(row's node = row's state) given Asia = Visit, before and after. */
	@Test
	public void probabilitiesGivenAVisitToAsia() {
		TutorialPage.Table table = page.tableWithColumn(afterVisit);
		assertEquals(table + ": one row", 1, table.rows().size());
		enterVisit(learnedBefore);
		enterVisit(learnedAfter);
		assertColumn(table, table.column(beforeVisit), learnedBefore);
		assertColumn(table, table.column(afterVisit), learnedAfter);
	}

	/** Compiles net again, enters Asia = Visit and propagates it, as Propagate evidence does. */
	private static void enterVisit(ProbabilisticNetwork net) {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		ProbabilisticNode asia = (ProbabilisticNode) net.getNode("Asia");
		asia.addFinding(stateIndex(asia, "Visit"));
		algorithm.propagate();
	}

	/** Checks P(row's node = row's state) in net, in percent with two decimals, for every row of one column. */
	private void assertColumn(TutorialPage.Table table, int column, ProbabilisticNetwork net) {
		assertTrue(table + ": no such column", column > 0);
		int nodeColumn = table.column(node), stateColumn = table.column(state);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = (ProbabilisticNode) net.getNode(row.get(nodeColumn));
			assertNotNull(table.where() + ": node " + row.get(nodeColumn), n);
			double computed = n.getMarginalAt(stateIndex(n, row.get(stateColumn)));
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + n.getName() + " = "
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
}
