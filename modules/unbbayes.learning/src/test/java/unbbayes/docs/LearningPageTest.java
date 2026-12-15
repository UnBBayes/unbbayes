package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.learning.LearnerDefaults;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for "Learn a network from data" ({@code docs/tutorials/learning.md}) and its Portuguese
 * version ({@code docs/pt/aprendizagem.md}), issues #414, #443 and #1086.
 * <p>
 * It learns from the same file with the settings the page keeps in Tools &gt; Learning: all columns, not
 * compacted, the column order, and the algorithm dialog's defaults read from {@link LearnerDefaults} (GES with
 * BIC since #1083), so the test follows the dialog if its default changes. As the GUI does, it learns the
 * structure first, then the probability tables. It reads two tables <em>from the page</em>:
 * <ul>
 * <li>the learned edges, which must be exactly the edges learned: an arc by its direction, an edge GES leaves
 * undirected by its two ends (the page writes it in the direction the reader gives it);</li>
 * <li>the probabilities before and after XRay = Abnormal, checked to the two decimals of a percentage the page
 * shows, on the network the reader ends up with: each undirected edge oriented as the page's table says, as
 * the reader does by clicking it in the Edit the Learned Network dialog.</li>
 * </ul>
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
	 * @return each page with the headers of its two tables: the edges (from, to, how it was learned, and the
	 *         words for an arc and for an undirected edge in that column) and the probabilities (node, state,
	 *         before, after the evidence)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/learning.md", "From", "To", "Learned as", "arc", "undirected edge", "Node", "State",
				"Before", "Given XRay = Abnormal" },
			{ "docs/pt/aprendizagem.md", "De", "Para", "Aprendida como", "arco", "aresta sem direção", "Nó",
				"Estado", "Antes", "Dado XRay = Abnormal" },
		});
	}

	private final String pagePath;
	private final String from, to, learnedAs, arc, undirected, node, state, before, after;
	private TutorialPage page;
	private TextModeConstructionController reader;
	private TextModeLearningToolkit learner;
	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param from header of the arcs table's first column
	 * @param to header of its second column
	 * @param learnedAs header of its column that says whether the edge was learned with a direction
	 * @param arc that column's word for an edge learned with a direction
	 * @param undirected that column's word for an edge learned without one
	 * @param node header of the probabilities table's node column
	 * @param state header of its state column
	 * @param before header of the column before evidence
	 * @param after header of the column given XRay = Abnormal
	 */
	public LearningPageTest(String pagePath, String from, String to, String learnedAs, String arc, String undirected,
			String node, String state, String before, String after) {
		this.pagePath = pagePath;
		this.from = from;
		this.to = to;
		this.learnedAs = learnedAs;
		this.arc = arc;
		this.undirected = undirected;
		this.node = node;
		this.state = state;
		this.before = before;
		this.after = after;
	}

	/**
	 * Learns the structure as Tools &gt; Learning does with the page's choices (the dialog's defaults). The
	 * probability tables come later, in {@link #learnTablesAsTheReaderDoes()}, once the undirected edges are
	 * oriented as the page says.
	 */
	@Before
	public void learn() throws Exception {
		page = TutorialPage.read(pagePath);
		File data = TutorialPage.projectFile(DATA);
		assertTrue("Missing " + data.getAbsolutePath(), data.isFile());
		TextModeConstructionController reader = new TextModeConstructionController(data, null);
		TextModeLearningToolkit learner = new TextModeLearningToolkit(null, reader.getVariablesList());
		learner.setData(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber(), reader.isCompacted());
		// the algorithm dialog's defaults (OrdenationWindow selects them through LearnerDefaults), no parameter
		learner.setParadigmAlgorithmMetricParam(
				new String[] { LearnerDefaults.PARADIGM, LearnerDefaults.ALGORITHM, LearnerDefaults.METRIC, "" });
		learner.buildNet(true);
		this.reader = reader;
		this.learner = learner;
		net = learner.getLearnedNet();
		assertNotNull(net);
	}

	/**
	 * What the reader does in the Edit the Learned Network dialog, then the second toolbar button: each
	 * undirected edge is clicked until it points the way the page's table says (the dialog's rebuild button
	 * refuses undirected edges), then the tables are learned from the counts and the network is compiled.
	 * {@link Edge#changeDirection()} is what a click on the line calls.
	 */
	private void learnTablesAsTheReaderDoes() {
		Set<String> pageArcs = new TreeSet<String>(edgesOnThePage().keySet());
		for (Edge edge : net.getEdges()) {
			if (!edge.hasDirection()) {
				if (!pageArcs.contains(arcName(edge))) {
					edge.changeDirection();
				}
				edge.setDirection(true);
				assertTrue(table().where() + ": the page orients " + arcName(edge), pageArcs.contains(arcName(edge)));
			}
		}
		learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber());
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/**
	 * Section 3: the table of learned edges lists every learned edge and nothing else. An arc must be on the page
	 * in its direction; an edge learned without a direction may be written either way round, since the reader
	 * chooses it.
	 */
	@Test
	public void learnedEdges() {
		Set<String> onPage = new TreeSet<String>();
		for (Map.Entry<String, Boolean> edge : edgesOnThePage().entrySet()) {
			onPage.add(edge.getValue() ? edge.getKey() : undirectedName(edge.getKey().split(" -> ")));
		}
		Set<String> learned = new TreeSet<String>();
		int undirectedEdges = 0;
		for (Edge edge : net.getEdges()) {
			learned.add(edge.hasDirection() ? arcName(edge)
					: undirectedName(edge.getOriginNode().getName(), edge.getDestinationNode().getName()));
			undirectedEdges += edge.hasDirection() ? 0 : 1;
		}
		assertEquals(table().where() + ": the learned edges", learned, onPage);
		assertTrue("GES leaves some edges of Chest_Clinic undirected; the page explains them", undirectedEdges > 0);
	}

	/**
	 * Section 3's last paragraph: with a known order (the file's columns) K2 with MDL learns the same seven
	 * connections, each with an arrow, pointing as the page's table says once the undirected edges are oriented.
	 * K2 is the run the page offers when the reader knows the order; this keeps that sentence true.
	 */
	@Test
	public void k2OnTheColumnOrderLearnsTheOrientedEdges() throws Exception {
		TextModeConstructionController k2Reader = new TextModeConstructionController(
				TutorialPage.projectFile(DATA), null);
		TextModeLearningToolkit k2 = new TextModeLearningToolkit(null, k2Reader.getVariablesList());
		k2.setData(k2Reader.getVariablesList(), k2Reader.getMatrix(), k2Reader.getRepeatingRows(),
				k2Reader.getCaseNumber(), k2Reader.isCompacted());
		k2.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "K2", "MDL", "" });
		k2.buildNet(true);
		Set<String> learned = new TreeSet<String>();
		for (Edge edge : k2.getLearnedNet().getEdges()) {
			assertTrue("K2 learns arcs only: " + edge, edge.hasDirection());
			learned.add(arcName(edge));
		}
		assertEquals(table().where() + ": K2 with MDL on the column order", edgesOnThePage().keySet(), learned);
	}

	/** @return the page's edges, "from -> to", each with whether the page says it was learned with a direction */
	private Map<String, Boolean> edgesOnThePage() {
		TutorialPage.Table table = table();
		int fromColumn = table.column(from), toColumn = table.column(to), kindColumn = table.column(learnedAs);
		Map<String, Boolean> edges = new TreeMap<String, Boolean>();
		for (List<String> row : table.rows()) {
			String kind = row.get(kindColumn);
			assertTrue(table.where() + ": \"" + kind + "\" must be \"" + arc + "\" or \"" + undirected + "\"",
					kind.equals(arc) || kind.equals(undirected));
			edges.put(row.get(fromColumn) + " -> " + row.get(toColumn), kind.equals(arc));
		}
		return edges;
	}

	/** @return the page's table of learned edges */
	private TutorialPage.Table table() {
		return page.tableWithColumn(learnedAs);
	}

	private static String arcName(Edge edge) {
		return edge.getOriginNode().getName() + " -> " + edge.getDestinationNode().getName();
	}

	/** @return the two ends in alphabetical order, so that an undirected edge has one name */
	private static String undirectedName(String... ends) {
		return ends[0].compareTo(ends[1]) < 0 ? ends[0] + " - " + ends[1] : ends[1] + " - " + ends[0];
	}

	/** Section 4: one row per node, before any evidence and given XRay = Abnormal. */
	@Test
	public void probabilitiesBeforeAndGivenAnAbnormalXRay() {
		learnTablesAsTheReaderDoes();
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
