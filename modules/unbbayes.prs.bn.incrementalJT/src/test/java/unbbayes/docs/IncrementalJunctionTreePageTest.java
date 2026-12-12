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
import unbbayes.prs.bn.IncrementalJunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for "Choose the incremental junction tree" ({@code docs/tutorials/incremental-junction-tree.md})
 * and its Portuguese version ({@code docs/pt/arvore-de-juncao-incremental.md}), issues #419 and #443.
 * <p>
 * It does what the page does in the GUI: open {@code Pathfinder.net} and compile it with the incremental junction
 * tree, the way the editor's Compile button does. Then it reads the page's table of probabilities and checks it
 * against that compilation and against the ordinary junction tree, since the page says they are the same.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the plug-in changed a result (fix the code,
 * or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class IncrementalJunctionTreePageTest {

	/** The network the page uses, from the repository folder. */
	static final String NETWORK = "examples/bn/net/Pathfinder.net";

	/** @return each page with the headers of its table: state and probability */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/incremental-junction-tree.md", "State", "Probability" },
			{ "docs/pt/arvore-de-juncao-incremental.md", "Estado", "Probabilidade" },
		});
	}

	private final String pagePath, state, probability;
	private TutorialPage page;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param state header of the table's state column
	 * @param probability header of the table's probability column
	 */
	public IncrementalJunctionTreePageTest(String pagePath, String state, String probability) {
		this.pagePath = pagePath;
		this.state = state;
		this.probability = probability;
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

	/** Step 1: the network has more nodes than the size above which the algorithm reuses the junction tree. */
	@Test
	public void theNetworkIsLarge() throws Exception {
		ProbabilisticNetwork net = load();
		assertEquals("Pathfinder's nodes", 135, net.getNodeCount());
		assertEquals("the page says the reuse starts above 100 nodes", 100,
				new IncrementalJunctionTreeAlgorithm().getDynamicJunctionTreeNetSizeThreshold());
	}

	/** Step 3: the probabilities after compiling with the incremental junction tree, as the editor does. */
	@Test
	public void probabilitiesWithTheIncrementalJunctionTree() throws Exception {
		ProbabilisticNetwork net = load();
		IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm();
		net.resetEvidences();
		algorithm.setNetwork(net);
		algorithm.run();
		check(net);
	}

	/** Step 3: "the probabilities are those of the ordinary junction tree". */
	@Test
	public void sameProbabilitiesWithTheOrdinaryJunctionTree() throws Exception {
		ProbabilisticNetwork net = load();
		new JunctionTreeAlgorithm(net).run();
		check(net);
	}

	/** Checks each row of the page's table against the compiled network, to the page's two decimals. */
	private void check(ProbabilisticNetwork net) {
		TutorialPage.Table table = page.tableWithColumn(probability);
		assertEquals(table + ": three rows", 3, table.rows().size());
		for (List<String> row : table.rows()) {
			ProbabilisticNode node = (ProbabilisticNode) net.getNode(TutorialPage.Table.key(row));
			assertNotNull(table.where() + ": node " + TutorialPage.Table.key(row), node);
			double computed = node.getMarginalAt(stateIndex(node, row.get(table.column(state))));
			assertEquals(table.where() + ", " + node.getName() + " (computed: " + computed + ")",
					Math.round(table.number(row, table.column(probability)) * 100), Math.round(computed * 10000));
		}
	}

	/** Opens the network as File &gt; Open does. */
	private static ProbabilisticNetwork load() throws Exception {
		File file = TutorialPage.projectFile(NETWORK);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		assertNotNull(net);
		return net;
	}

	private static int stateIndex(ProbabilisticNode node, String name) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (name.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + name + " of node " + node.getName());
	}
}
