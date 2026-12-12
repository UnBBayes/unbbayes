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
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;

/**
 * Tutorial test for "Find the most probable explanation" ({@code docs/tutorials/most-probable-explanation.md})
 * and its Portuguese version ({@code docs/pt/explicacao-mais-provavel.md}), issues #419 and #443.
 * <p>
 * It does what the page does in the GUI: open {@code asia.net}, choose Maximum a Posteriori with every node
 * checked (the MPE), compile, enter X = yes and propagate; then the same with Junction Tree Least PE (the LPE).
 * Then it reads the page's tables: the state of each node in the MPE and the relative value of its other state,
 * the probabilities of the MPE, the state of each node in the LPE and the probability of the LPE.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the plug-in changed a result (fix the code,
 * or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class MostProbableExplanationPageTest {

	/** The network the page uses, from the repository folder. */
	static final String NETWORK = "examples/bn/net/asia.net";

	/**
	 * @return each page with the headers of its tables: node, state in the MPE, the other state's value, the
	 *         probabilities table's value column and its first row's text, the LPE states and the LPE probability
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/most-probable-explanation.md", "Node", "State in the MPE",
				"Best explanation with the other state", "Value", "State in the LPE", "LPE" },
			{ "docs/pt/explicacao-mais-provavel.md", "Nó", "Estado na MPE", "Melhor explicação com o outro estado",
				"Valor", "Estado na LPE", "LPE" },
		});
	}

	private final String pagePath;
	private final String node, mpeState, otherState, value, lpeState, lpeProbability;
	private TutorialPage page;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param node header of the node column of the MPE and LPE tables
	 * @param mpeState header of the MPE table's state column
	 * @param otherState header of the MPE table's column for the other state
	 * @param value header of the value column of the MPE probabilities table
	 * @param lpeState header of the LPE table's state column
	 * @param lpeProbability header of the value column of the LPE probability table
	 */
	public MostProbableExplanationPageTest(String pagePath, String node, String mpeState, String otherState,
			String value, String lpeState, String lpeProbability) {
		this.pagePath = pagePath;
		this.node = node;
		this.mpeState = mpeState;
		this.otherState = otherState;
		this.value = value;
		this.lpeState = lpeState;
		this.lpeProbability = lpeProbability;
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

	/**
	 * Step 3: with Maximum a Posteriori and X = yes, each node's MPE state is at 100 %, and its other state shows
	 * the value the page gives.
	 */
	@Test
	public void mostProbableExplanation() throws Exception {
		ProbabilisticNetwork net = load();
		JunctionTreeMAPAlgorithm mpe = new JunctionTreeMAPAlgorithm(net);
		propagateXrayPositive(net, mpe);
		TutorialPage.Table table = page.tableWithColumn(otherState);
		// every node but the evidence X has a row
		assertEquals(table + ": one row per node but X", net.getNodeCount() - 1, table.rows().size());
		int stateColumn = table.column(mpeState), otherColumn = table.column(otherState);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = node(net, TutorialPage.Table.key(row));
			int best = stateIndex(n, row.get(stateColumn));
			assertEquals(table.where() + ", " + n.getName() + ": the MPE state is at 100 %", 1.0,
					n.getMarginalAt(best), 1e-6);
			double other = n.getMarginalAt(1 - best);
			assertEquals(table.where() + ", " + n.getName() + " (computed: " + other + ")",
					Math.round(table.number(row, otherColumn) * 100), Math.round(other * 10000));
		}
	}

	/**
	 * Step 3: the probability of the MPE together with X = yes (the status bar), of X = yes, and of the MPE given
	 * X = yes, computed with the ordinary junction tree from the MPE's states.
	 */
	@Test
	public void probabilityOfTheMostProbableExplanation() throws Exception {
		// the MPE's states, as the page's MPE table gives them (checked by mostProbableExplanation)
		TutorialPage.Table states = page.tableWithColumn(otherState);
		ProbabilisticNetwork net = load();
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
		jt.run();
		ProbabilisticNode x = node(net, "X");
		x.addFinding(stateIndex(x, "yes"));
		jt.propagate();
		double evidence = net.PET();
		for (List<String> row : states.rows()) {
			ProbabilisticNode n = node(net, TutorialPage.Table.key(row));
			n.addFinding(stateIndex(n, row.get(states.column(mpeState))));
		}
		jt.propagate();
		double joint = net.PET();

		TutorialPage.Table table = page.tableWithColumn(value);
		assertEquals(table + ": three rows", 3, table.rows().size());
		double[] computed = { joint, evidence, joint / evidence };
		for (int i = 0; i < 3; i++) {
			List<String> row = table.rows().get(i);
			assertEquals(table.where() + ", row " + (i + 1) + " (computed: " + computed[i] + ")",
					Math.round(table.number(row, table.column(value)) * 100), Math.round(computed[i] * 10000));
		}
	}

	/**
	 * Step 4: with Junction Tree Least PE and X = yes, the state of each node in the LPE is at 100 %, and the
	 * LPE's probability together with X = yes is the page's.
	 */
	@Test
	public void leastProbableExplanation() throws Exception {
		ProbabilisticNetwork net = load();
		JunctionTreeLPEAlgorithm lpe = new JunctionTreeLPEAlgorithm(net);
		propagateXrayPositive(net, lpe);
		TutorialPage.Table table = page.tableWithColumn(lpeState);
		assertEquals(table + ": one row per node but X", net.getNodeCount() - 1, table.rows().size());
		int stateColumn = table.column(lpeState);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = node(net, TutorialPage.Table.key(row));
			int state = stateIndex(n, row.get(stateColumn));
			assertEquals(table.where() + ", " + n.getName() + ": the LPE state is at 100 %", 1.0,
					n.getMarginalAt(state), 1e-6);
		}

		// the same algorithm, entering the LPE as evidence: the network's evidence probability is the LPE's
		ProbabilisticNetwork again = load();
		JunctionTreeLPEAlgorithm asEvidence = new JunctionTreeLPEAlgorithm(again);
		asEvidence.setToCalculateProbOfNonMPE(false);
		propagateXrayPositive(again, asEvidence);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = node(again, TutorialPage.Table.key(row));
			assertEquals(table.where() + ", " + n.getName() + " in the LPE entered as evidence",
					row.get(stateColumn), n.getStateAt(n.getEvidence()));
		}
		double probability = again.PET();
		TutorialPage.Table probabilityTable = page.tableWithColumn(lpeProbability);
		List<String> row = probabilityTable.rows().get(0);
		// the page shows it in percent with three significant digits
		double onPage = probabilityTable.number(row, probabilityTable.column(lpeProbability)) / 100;
		assertEquals(probabilityTable.where() + " (computed: " + probability + ")", 1.0, onPage / probability,
				0.005);
	}

	/** Opens the network as File &gt; Open with the NET reader does. */
	private static ProbabilisticNetwork load() throws Exception {
		File file = TutorialPage.projectFile(NETWORK);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		assertNotNull(net);
		return net;
	}

	/** Compiles, enters X = yes and propagates, as the page's steps do. */
	private static void propagateXrayPositive(ProbabilisticNetwork net, JunctionTreeAlgorithm algorithm) {
		algorithm.run();
		ProbabilisticNode x = (ProbabilisticNode) net.getNode("X");
		x.addFinding(stateIndex(x, "yes"));
		algorithm.propagate();
	}

	private ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode n = (ProbabilisticNode) net.getNode(name);
		assertNotNull("Node " + name + " of " + NETWORK + " (from " + pagePath + ")", n);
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
