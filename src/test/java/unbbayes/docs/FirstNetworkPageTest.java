package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for "Your first Bayesian network" ({@code docs/get-started/first-network.md}) and its
 * Portuguese version ({@code docs/pt/primeira-rede.md}), issues #152, #410 and #411.
 * <p>
 * It follows the tutorial's steps on the same file, {@code examples/bn/net/asia.net}: compile with the
 * junction tree, then enter X = yes, D = yes and A = yes, propagating after each finding as the editor does.
 * After each step it reads the matching table <em>from the page</em> and checks every row against the
 * computed marginals, to the two decimals of a percentage the page shows. The command-line output block is
 * checked to the precision it prints. Section 6 does the same on a bigger model,
 * {@code examples/gallery/bnlearn/insurance.net} (#2464).
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the code changed a result (fix the code,
 * or update the page if the new number is right), or the page was edited by hand (rerun the example).
 */
@RunWith(Parameterized.class)
public class FirstNetworkPageTest {

	/** The example the page opens, relative to the project folder. */
	private static final String ASIA = "examples/bn/net/asia.net";

	/** The bigger model of section 6, "Try a bigger model" (#2464), relative to the project folder. */
	private static final String INSURANCE = "examples/gallery/bnlearn/insurance.net";

	/** One line of the text-mode output, e.g. {@code T=0.092410885,0.9075892}. */
	private static final Pattern OUTPUT = Pattern.compile("([A-Z])=([0-9.E-]+),([0-9.E-]+)");

	/** @return the pages this test checks: the English page and its Portuguese version */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/get-started/first-network.md" },
			{ "docs/pt/primeira-rede.md" },
		});
	}

	private final String pagePath;
	private TutorialPage page;
	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	/** @param pagePath the page to check, relative to the project folder */
	public FirstNetworkPageTest(String pagePath) {
		this.pagePath = pagePath;
	}

	@Before
	public void compileAsia() throws Exception {
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(ASIA);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		net = (ProbabilisticNetwork) new NetIO().load(file);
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

	/** Section 3, "Compile": every row of the P(yes) table, and every node of the network appears in it. */
	@Test
	public void priors() {
		TutorialPage.Table table = page.tableWithColumn("P(yes)");
		assertEquals(table + ": one row per node", net.getNodeCount(), table.rows().size());
		assertColumn(table, table.column("P(yes)"));
	}

	/** Section 4, first table: the "before" column again, then the posteriors given X = yes. */
	@Test
	public void posteriorsGivenAPositiveXRay() {
		TutorialPage.Table table = page.tableWithColumn("P(yes | X = yes)");
		assertColumn(table, 1); // P(yes) before
		addYesAndPropagate("X");
		assertColumn(table, table.column("P(yes | X = yes)"));
	}

	/** Section 4, second table: X = yes, then also D = yes, then also A = yes ("explaining away"). */
	@Test
	public void posteriorsAsEvidenceAccumulates() {
		TutorialPage.Table table = page.tableWithColumn("X = yes, D = yes, A = yes");
		addYesAndPropagate("X");
		assertColumn(table, table.column("X = yes"));
		addYesAndPropagate("D");
		assertColumn(table, table.column("X = yes, D = yes"));
		addYesAndPropagate("A");
		assertColumn(table, table.column("X = yes, D = yes, A = yes"));
	}

	/** "Check it from the command line": each output line, both states, given X = yes. */
	@Test
	public void commandLineOutput() {
		addYesAndPropagate("X");
		List<Matcher> output = page.codeLinesMatching(OUTPUT);
		assertEquals(pagePath + ": the output shows T, L and B", 3, output.size());
		for (Matcher line : output) {
			ProbabilisticNode node = node(line.group(1));
			assertEquals(pagePath + ": output line " + line.group(), Double.parseDouble(line.group(2)),
					node.getMarginalAt(stateIndex(node, "yes")), 1e-6);
			assertEquals(pagePath + ": output line " + line.group(), Double.parseDouble(line.group(3)),
					node.getMarginalAt(stateIndex(node, "no")), 1e-6);
		}
	}

	/**
	 * Section 6, "Try a bigger model" (#2464): Insurance compiled, then Age = Adolescent. The table has one row
	 * per state of Accident; its second column is before the finding (headed "Before" or "Antes"), its third
	 * after it. Every state of Accident must have a row.
	 */
	@Test
	public void biggerModelGivenAnAdolescentDriver() throws Exception {
		File file = TutorialPage.projectFile(INSURANCE);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		ProbabilisticNetwork insurance = (ProbabilisticNetwork) new NetIO().load(file);
		JunctionTreeAlgorithm insuranceAlgorithm = new JunctionTreeAlgorithm(insurance);
		insuranceAlgorithm.run();
		ProbabilisticNode accident = (ProbabilisticNode) insurance.getNode("Accident");
		ProbabilisticNode age = (ProbabilisticNode) insurance.getNode("Age");
		assertNotNull(INSURANCE + ": node Accident", accident);
		assertNotNull(INSURANCE + ": node Age", age);

		TutorialPage.Table table = page.tableWithColumn("Age = Adolescent");
		assertEquals(table + ": one row per state of Accident", accident.getStatesSize(), table.rows().size());
		assertStates(table, 1, accident);
		age.addFinding(stateIndex(age, "Adolescent"));
		insuranceAlgorithm.propagate();
		assertStates(table, table.column("Age = Adolescent"), accident);
	}

	/** Checks P(node = row's state), in percent with two decimals, for every row of one column. */
	private void assertStates(TutorialPage.Table table, int column, ProbabilisticNode node) {
		assertTrue(table + ": no such column", column > 0);
		for (List<String> row : table.rows()) {
			double computed = node.getMarginalAt(stateIndex(node, TutorialPage.Table.key(row)));
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + node.getName() + " = "
					+ TutorialPage.Table.key(row) + " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	/** Checks P(row's node = yes), in percent with two decimals, for every row of one column. */
	private void assertColumn(TutorialPage.Table table, int column) {
		assertTrue(table + ": no such column", column > 0);
		for (List<String> row : table.rows()) {
			ProbabilisticNode node = node(TutorialPage.Table.key(row));
			double computed = node.getMarginalAt(stateIndex(node, "yes"));
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", node " + node.getName()
					+ " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	private void addYesAndPropagate(String nodeName) {
		ProbabilisticNode node = node(nodeName);
		node.addFinding(stateIndex(node, "yes"));
		algorithm.propagate();
	}

	private ProbabilisticNode node(String name) {
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(name);
		assertNotNull("Node " + name + " in " + ASIA + " (from " + pagePath + ")", node);
		return node;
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
