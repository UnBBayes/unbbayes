package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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

import unbbayes.learning.ClassOrientation;
import unbbayes.learning.LearnerDefaults;
import unbbayes.learning.TextModeConstructionController;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for "Learn a network from data" ({@code docs/tutorials/learning.md}) and its Portuguese
 * version ({@code docs/pt/aprendizagem.md}), issues #414, #443, #1086 and #1906.
 * <p>
 * It learns from the same file with the settings the page keeps in Tools &gt; Learning: all columns, not
 * compacted, the column order, and the algorithm dialog's defaults read from {@link LearnerDefaults} (GES with
 * BIC since #1083), so the test follows the dialog if its default changes. As the GUI does, it learns the
 * structure first, then the probability tables. It reads two tables <em>from the page</em>:
 * <ul>
 * <li>the learned edges, which must be exactly the edges learned, each in the direction it is learned: an edge
 * GES leaves undirected is written in the direction the Edit the Learned Network dialog shows it (dashed), the
 * one the API gives it (#1672, #1906), and the page says which ones the class leaves undirected;</li>
 * <li>the probabilities before and after XRay = Abnormal, checked to the two decimals of a percentage the page
 * shows, on the network the reader ends up with: the learned one as it comes, since the dialog now goes on
 * with no click (#1906).</li>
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
	 *         before, after the evidence), and the sentence under "Install the Learning plug-in" that says the
	 *         Learning windows follow the UnBBayes language and are owned by and centred on the UnBBayes
	 *         window (#492, #2227)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/learning.md", "From", "To", "Learned as", "arc", "dashed arc", "Node", "State",
				"Before", "Given XRay = Abnormal",
				"The Learning windows follow the language of UnBBayes, English or Portuguese, and open centred on the UnBBayes window, which owns them" },
			{ "docs/pt/aprendizagem.md", "De", "Para", "Aprendida como", "arco", "arco tracejado", "Nó",
				"Estado", "Antes", "Dado XRay = Abnormal",
				"As janelas da aprendizagem seguem o idioma do UnBBayes, português ou inglês, e abrem centradas na janela do UnBBayes, que é a dona delas" },
		});
	}

	private final String pagePath;
	private final String from, to, learnedAs, arc, undirected, node, state, before, after, windowsSentence;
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
	 * @param undirected that column's word for an edge the class leaves undirected (a dashed arc)
	 * @param node header of the probabilities table's node column
	 * @param state header of its state column
	 * @param before header of the column before evidence
	 * @param after header of the column given XRay = Abnormal
	 * @param windowsSentence the #492 sentence, in this page's language, saying the Learning windows follow
	 *        the UnBBayes language and are owned by and centred on the UnBBayes window
	 */
	public LearningPageTest(String pagePath, String from, String to, String learnedAs, String arc, String undirected,
			String node, String state, String before, String after, String windowsSentence) {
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
		this.windowsSentence = windowsSentence;
	}

	/**
	 * Learns the structure as Tools &gt; Learning does with the page's choices (the dialog's defaults). The
	 * probability tables come later, in {@link #learnTablesAsTheReaderDoes()}, as the rebuild button learns them
	 * after the structure step.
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
	 * What the reader does in the Edit the Learned Network dialog: nothing but the second toolbar button. The
	 * edges GES leaves undirected already have the direction of a network of the class (#1906), the one the API
	 * gives them, so the tables are learned from the counts on the network as learned, and it is compiled.
	 */
	private void learnTablesAsTheReaderDoes() {
		learner.runParameterLearning(reader.getVariablesList(), reader.getMatrix(), reader.getRepeatingRows(),
				reader.getCaseNumber());
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	/**
	 * Install: the page says the Learning windows follow the language of UnBBayes (English or Portuguese) and
	 * open centred on the UnBBayes window, which owns them (#492), with a link to the issue. The sentence is
	 * checked in the page's own language, so dropping or anglicising the Portuguese version fails the build;
	 * the audit of #2227 found both versions missing from the released docs.
	 */
	@Test
	public void learningWindowsAreOwnedByAndCentredOnTheUnbbayesWindow() {
		String text = String.join(" ", page.lines()).replaceAll("\\s+", " ");
		assertTrue(pagePath + ": the #492 sentence must be present, in this page's language: \"" + windowsSentence
				+ "\"", text.contains(windowsSentence));
		assertTrue(pagePath + ": the #492 sentence must link the issue",
				text.contains("https://github.com/UnBBayes/unbbayes/issues/492"));
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/**
	 * Section 3: the table of learned edges lists every learned edge, in the direction it is learned, and
	 * nothing else; its last column says which ones the class leaves undirected (the dashed arcs, #1906).
	 */
	@Test
	public void learnedEdges() {
		Map<String, Boolean> learned = new TreeMap<String, Boolean>();
		int undirectedEdges = 0;
		for (Edge edge : net.getEdges()) {
			learned.put(arcName(edge), edge.hasDirection());
			undirectedEdges += edge.hasDirection() ? 0 : 1;
		}
		assertEquals(table().where() + ": the learned edges (true: an arc; false: undirected in the class)", learned,
				edgesOnThePage());
		assertTrue("GES leaves some edges of Chest_Clinic undirected; the page explains them", undirectedEdges > 0);
	}

	/**
	 * Section 3's last paragraph: with a known order (the file's columns) K2 with MDL learns the same seven
	 * connections, each with an arrow: the arcs as the page's table points them, and the edges the class leaves
	 * undirected pointing away from Fumante, as the page says, so its network is in the same class as GES's.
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
		Set<String> expected = new TreeSet<String>();
		for (Map.Entry<String, Boolean> edge : edgesOnThePage().entrySet()) {
			String[] ends = edge.getKey().split(" -> ");
			// the page: K2 points the class's undirected edges away from Fumante
			expected.add(edge.getValue() || ends[0].equals("Fumante") ? edge.getKey() : ends[1] + " -> " + ends[0]);
		}
		assertEquals(table().where() + ": K2 with MDL on the column order", expected, learned);
		assertFalse("K2's network is in GES's class", ClassOrientation.leftTheClass(
				ClassOrientation.graphOf(net.getNodes()), ClassOrientation.graphOf(k2.getLearnedNet().getNodes())));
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
