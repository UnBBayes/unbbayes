package unbbayes.docs;

import static org.junit.Assert.assertEquals;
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
import unbbayes.metaphor.afin.AFINMetaphorTree;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for the AFIN part of "Try the metaphor plug-ins" ({@code docs/tutorials/metaphor.md}) and its
 * Portuguese version ({@code docs/pt/metafora.md}), issues #505 and #443. The page's marker names
 * {@code MetaphorPageTest}, in the medical metaphor's module, which checks the rest of the page.
 * <p>
 * It opens {@code asia.net} in an {@link AFINMetaphorTree}, the tree of the AFIN Metaphor window, checks
 * <i>Positive X-ray?</i> = yes and <i>Dyspnoea?</i> = yes the way a left click does, and propagates, as the
 * result button does. The page's table is the window's "Highest probability values" list: one row per variable,
 * with its most probable state and that state's probability, to two decimals.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either a code change altered a result (fix the
 * code, or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class AfinMetaphorPageTest {

	/** The network of the page's AFIN part, from the repository folder (the download has it there too). */
	static final String NET = "examples/bn/net/asia.net";

	/** @return each page with the headers of its AFIN table: variable, state, probability */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/metaphor.md", "Variable", "Most probable state", "Probability" },
			{ "docs/pt/metafora.md", "Variável", "Estado mais provável", "Probabilidade" },
		});
	}

	private final String pagePath;
	private final String variable, state, probability;
	private ProbabilisticNetwork net;
	private TutorialPage page;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param variable header of the variable column
	 * @param state header of the state column
	 * @param probability header of the probability column
	 */
	public AfinMetaphorPageTest(String pagePath, String variable, String state, String probability) {
		this.pagePath = pagePath;
		this.variable = variable;
		this.state = state;
		this.probability = probability;
	}

	/** Opens the network, checks the page's two findings in the AFIN tree and propagates. */
	@Before
	public void diagnose() throws Exception {
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(NET);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		net = (ProbabilisticNetwork) new NetIO().load(file);
		net.compile();
		AFINMetaphorTree tree = new AFINMetaphorTree(net);
		assertTrue(tree.setCheck(variable("Positive X-ray?"), stateIndex(variable("Positive X-ray?"), "yes"),
				AFINMetaphorTree.CHECK_YES));
		assertTrue(tree.setCheck(variable("Dyspnoea?"), stateIndex(variable("Dyspnoea?"), "yes"),
				AFINMetaphorTree.CHECK_YES));
		tree.propagate();
	}

	/** The table is the "Highest probability values" list: every variable, its likely state, its probability. */
	@Test
	public void highestProbabilityValues() {
		TutorialPage.Table table = page.tableWithColumn(state);
		assertEquals(table.where() + ": one row per variable", net.getNodeCount(), table.rows().size());
		int variableColumn = table.column(variable), stateColumn = table.column(state),
				probabilityColumn = table.column(probability);
		for (List<String> row : table.rows()) {
			ProbabilisticNode node = variable(row.get(variableColumn));
			double computed = node.getMarginalAt(stateIndex(node, row.get(stateColumn)));
			String where = table.where() + ", " + node.getDescription() + " = " + row.get(stateColumn)
					+ " (computed: " + computed + ")";
			assertTrue(where + ": the window lists it under the highest values only from 50 %", computed >= 0.5);
			assertEquals(where, Math.round(table.number(row, probabilityColumn) * 100), Math.round(computed * 10000));
		}
	}

	/** The variable whose label (what the AFIN window shows) is given. */
	private ProbabilisticNode variable(String label) {
		for (Node node : net.getNodes()) {
			if (node.getDescription().equals(label)) {
				return (ProbabilisticNode) node;
			}
		}
		throw new AssertionError("No variable \"" + label + "\" in " + NET + " (from " + pagePath + ")");
	}

	private static int stateIndex(ProbabilisticNode node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i).trim())) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of " + node.getDescription());
	}
}
