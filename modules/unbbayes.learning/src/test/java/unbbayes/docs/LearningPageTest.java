package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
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

import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for "Learn a network from data" ({@code docs/tutorials/learning.md}) and its Portuguese
 * version ({@code docs/pt/aprendizagem.md}), issues #414 and #443.
 * <p>
 * It learns from the same file with the settings the page uses in Tools &gt; Learning (all columns, not
 * compacted, Scoring, K2, MDL, the column order), as the GUI does: structure first, then the probability
 * tables. Then it reads two tables <em>from the page</em>: the learned arcs, which must be exactly the arcs
 * learned, and the probabilities before and after XRay = Abnormal, checked to the two decimals of a
 * percentage the page shows.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the learning code changed a result (fix
 * the code, or update the page and its screenshots if the new result is right), or the page was edited by
 * hand.
 */
@RunWith(Parameterized.class)
public class LearningPageTest {

	/** The data file the page uses, from the repository folder. */
	static final String DATA = "modules/unbbayes.learning/examples/Chest_Clinic.txt";

	/**
	 * @return each page with the headers of its two tables: the arcs (from, to) and the probabilities (node,
	 *         state, before, after the evidence)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/learning.md", "From", "To", "Node", "State", "Before", "Given XRay = Abnormal" },
			{ "docs/pt/aprendizagem.md", "De", "Para", "Nó", "Estado", "Antes", "Dado XRay = Abnormal" },
		});
	}

	private final String pagePath;
	private final String from, to, node, state, before, after;
	private TutorialPage page;
	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param from header of the arcs table's first column
	 * @param to header of its second column
	 * @param node header of the probabilities table's node column
	 * @param state header of its state column
	 * @param before header of the column before evidence
	 * @param after header of the column given XRay = Abnormal
	 */
	public LearningPageTest(String pagePath, String from, String to, String node, String state, String before,
			String after) {
		this.pagePath = pagePath;
		this.from = from;
		this.to = to;
		this.node = node;
		this.state = state;
		this.before = before;
		this.after = after;
	}

	/** Learns the network as Tools &gt; Learning does with the page's choices, and compiles it. */
	@Before
	public void learn() throws Exception {
		page = TutorialPage.read(pagePath);
		File data = TutorialPage.projectFile(DATA);
		assertTrue("Missing " + data.getAbsolutePath(), data.isFile());
		TextModeConstructionController reader = new TextModeConstructionController(data, null);
		TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
		learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber(), reader.isCompacted());
		// the defaults of the algorithm dialog (OrdenationWindow): Scoring, K2, MDL, no parameter
		learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "K2", "MDL", "" });
		learner.buildNet(true);
		learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber());
		net = learner.getLearnedNet();
		assertNotNull(net);
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Section 3: the table of learned arcs lists every learned arc and nothing else. */
	@Test
	public void learnedArcs() {
		TutorialPage.Table table = page.tableWithColumn(to);
		int fromColumn = table.column(from), toColumn = table.column(to);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			onPage.add(row.get(fromColumn) + " -> " + row.get(toColumn));
		}
		Set<String> learned = new TreeSet<String>();
		for (Edge arc : net.getEdges()) {
			learned.add(arc.getOriginNode().getName() + " -> " + arc.getDestinationNode().getName());
		}
		assertEquals(table.where() + ": the learned arcs", learned, onPage);
	}

	/** Section 4: one row per node, before any evidence and given XRay = Abnormal. */
	@Test
	public void probabilitiesBeforeAndGivenAnAbnormalXRay() {
		TutorialPage.Table table = page.tableWithColumn(after);
		assertEquals(table + ": one row per node", net.getNodeCount(), table.rows().size());
		assertColumn(table, table.column(before));
		ProbabilisticNode xray = node("XRay");
		xray.addFinding(stateIndex(xray, "Abnormal"));
		algorithm.propagate();
		assertColumn(table, table.column(after));
	}

	/** Checks P(row's node = row's state), in percent with two decimals, for every row of one column. */
	private void assertColumn(TutorialPage.Table table, int column) {
		assertTrue(table + ": no such column", column > 0);
		int nodeColumn = table.column(node), stateColumn = table.column(state);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = node(row.get(nodeColumn));
			double computed = n.getMarginalAt(stateIndex(n, row.get(stateColumn)));
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + n.getName() + " = "
					+ row.get(stateColumn) + " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	private ProbabilisticNode node(String name) {
		ProbabilisticNode n = (ProbabilisticNode) net.getNode(name);
		assertNotNull("Node " + name + " in the network learned from " + DATA + " (from " + pagePath + ")", n);
		return n;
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
