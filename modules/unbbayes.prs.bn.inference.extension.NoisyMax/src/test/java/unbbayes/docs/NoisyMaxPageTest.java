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
import unbbayes.prs.INode;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;
import unbbayes.util.extension.bn.inference.ICIFactorizationJunctionTreeAlgorithm;
import unbbayes.util.extension.bn.inference.SimpleICICPTConverter;

/**
 * Tutorial test for "Fill a table with Noisy-MAX" ({@code docs/tutorials/noisy-max.md}) and its Portuguese
 * version ({@code docs/pt/tabela-noisy-max.md}), issues #419 and #443.
 * <p>
 * It does what the page does in the GUI: open the plug-in's {@code Fever.net}, type the page's number for each
 * cause in the Noisy Min/Max/XOR/Add tab (NOISY_MAX) and click Confirm, which writes each number into the column
 * where only that cause is present and fills the rest of the table with {@link SimpleICICPTConverter}; then
 * compile, enter Fever = yes and propagate. It checks the filled table and the probabilities the page shows, with
 * the ordinary junction tree and with the plug-in's Junction Tree with ICI.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the plug-in changed a result (fix the code,
 * or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class NoisyMaxPageTest {

	/** The network the page uses, from the repository folder. */
	static final String NETWORK = "modules/unbbayes.prs.bn.inference.extension.NoisyMax/examples/Fever.net";

	/** The node whose table the page fills. */
	static final String EFFECT = "Fever";

	/** The state of every node meaning "present"; the first state, {@code no}, has index 0. */
	static final int YES = 1;

	/**
	 * @return each page with the headers of its tables: the typed number per cause, the filled table's Fever =
	 *         yes column, and the probabilities after compiling and given Fever = yes
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/noisy-max.md", "Fever if only this cause", "After compiling", "Given Fever = yes" },
			{ "docs/pt/tabela-noisy-max.md", "Febre só com esta causa", "Depois de compilar", "Dado Fever = yes" },
		});
	}

	private final String pagePath;
	private final String typed, afterCompiling, givenFever;
	private TutorialPage page;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param typed header of the column of numbers typed per cause (step 2)
	 * @param afterCompiling header of the column of probabilities after compiling (step 4)
	 * @param givenFever header of the column of probabilities given Fever = yes (step 4)
	 */
	public NoisyMaxPageTest(String pagePath, String typed, String afterCompiling, String givenFever) {
		this.pagePath = pagePath;
		this.typed = typed;
		this.afterCompiling = afterCompiling;
		this.givenFever = givenFever;
	}

	/** Reads the page. */
	@Before
	public void readPage() throws Exception {
		page = TutorialPage.read(pagePath);
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Step 3: after Confirm, every column of Fever's table has the page's probability of Fever = yes. */
	@Test
	public void filledTable() throws Exception {
		ProbabilisticNetwork net = loadAndFill();
		PotentialTable table = ((ProbabilisticNode) net.getNode(EFFECT)).getProbabilityFunction();
		TutorialPage.Table filled = page.tableWithColumn("Fever = yes");
		assertEquals(filled + ": one row per column of the table", table.tableSize() / 2, filled.rows().size());
		int value = filled.column("Fever = yes");
		for (List<String> row : filled.rows()) {
			int[] cell = new int[table.getVariablesSize()];
			cell[0] = YES;
			for (int v = 1; v < table.getVariablesSize(); v++) {
				INode parent = table.getVariableAt(v);
				int column = filled.column(parent.getName());
				assertTrue(filled.where() + ": a column for " + parent.getName(), column >= 0);
				cell[v] = state(parent, row.get(column));
			}
			double computed = table.getValue(cell);
			assertEquals(filled.where() + ", row " + row + " (computed: " + computed + ")",
					filled.number(row, value), computed, 0.0005);
		}
	}

	/** Step 4 with the ordinary junction tree: the probabilities after compiling and given Fever = yes. */
	@Test
	public void probabilities() throws Exception {
		ProbabilisticNetwork net = loadAndFill();
		checkProbabilities(net, new JunctionTreeAlgorithm(net));
	}

	/**
	 * Step 4's last paragraph: Junction Tree with ICI gives the same probabilities. It adds helper nodes while
	 * compiled, so the rows are counted against the network as it was opened.
	 */
	@Test
	public void sameProbabilitiesWithJunctionTreeWithICI() throws Exception {
		ProbabilisticNetwork net = loadAndFill();
		ICIFactorizationJunctionTreeAlgorithm ici = new ICIFactorizationJunctionTreeAlgorithm();
		ici.setNetwork(net);
		checkProbabilities(net, ici);
	}

	/** Compiles, checks the page's column after compiling, enters Fever = yes, checks the other column. */
	private void checkProbabilities(ProbabilisticNetwork net, JunctionTreeAlgorithm algorithm) {
		int nodes = net.getNodeCount();
		algorithm.run();
		TutorialPage.Table table = page.tableWithColumn(givenFever);
		assertEquals(table + ": one row per node", nodes, table.rows().size());
		checkColumn(net, table, afterCompiling);
		ProbabilisticNode fever = node(net, EFFECT);
		fever.addFinding(YES);
		algorithm.propagate();
		checkColumn(net, table, givenFever);
	}

	/** Checks P(node = yes) for every row of a column, to the page's two decimals of a percentage. */
	private void checkColumn(ProbabilisticNetwork net, TutorialPage.Table table, String header) {
		int column = table.column(header);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = node(net, TutorialPage.Table.key(row));
			double computed = n.getMarginalAt(YES);
			assertEquals(table.where() + ", " + n.getName() + ", " + header + " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	/**
	 * Opens the network, then does steps 2 and 3: each typed number goes into the column where only its cause is
	 * present, as the tab's table does, and Confirm fills the table with Noisy-MAX.
	 */
	private ProbabilisticNetwork loadAndFill() throws Exception {
		File file = TutorialPage.projectFile(NETWORK);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		assertNotNull(net);
		PotentialTable table = node(net, EFFECT).getProbabilityFunction();

		TutorialPage.Table causes = page.tableWithColumn(typed);
		assertEquals(causes + ": one row per parent", table.getVariablesSize() - 1, causes.rows().size());
		for (List<String> row : causes.rows()) {
			float value = (float) causes.number(row, causes.column(typed));
			int[] cell = new int[table.getVariablesSize()]; // every parent at no
			cell[table.getVariableIndex(node(net, TutorialPage.Table.key(row)))] = YES;
			cell[0] = YES;
			table.setValue(cell, value);
			cell[0] = 0;
			table.setValue(cell, 1 - value);
		}
		new SimpleICICPTConverter(Distribution.NOISY_MAX).forceCPTToIndependenceCausalInfluence(table);
		return net;
	}

	private ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode n = (ProbabilisticNode) net.getNode(name);
		assertNotNull("Node " + name + " of " + NETWORK + " (from " + pagePath + ")", n);
		return n;
	}

	private static int state(INode node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of node " + node.getName());
	}
}
