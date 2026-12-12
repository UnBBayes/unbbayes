package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.NetIO;
import unbbayes.metaphor.MetaphorTree;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tutorial test for "Try the metaphor plug-ins" ({@code docs/tutorials/metaphor.md}) and its Portuguese version
 * ({@code docs/pt/metafora.md}), issues #505 and #443: the medical metaphor part.
 * <p>
 * It opens the page's network, {@code Cardio7Final4.net}, in a {@link MetaphorTree}, the tree of the Medical
 * Metaphor window, and checks findings in it the way the page's clicks do: nothing, then <i>Síndrome de Down</i>
 * = <i>Sim</i>, then also the ECG finding. After each it propagates, as the diagnosis button does, and compares
 * the probability of each diagnosis's first state (its "yes") with the page's table, to the two decimals the
 * window and the page show. The table must list every diagnosis the report lists.
 * <p>
 * The AFIN part of the page is checked by {@code AfinMetaphorPageTest} in the AFIN module.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either a code change altered a result (fix the
 * code, or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class MetaphorPageTest {

	/** The network the page uses, from the repository folder (the download has it in the same place). */
	static final String NET = "examples/bn/net/Cardio7Final4.net";

	/** The finding of step 2, as the tree shows it. */
	static final String DOWN = "Síndrome de Down";

	/** The finding of step 4, as the tree shows it. */
	static final String ECG = "ECG com padrão de hemibloqueio anterior esquerdo";

	/**
	 * @return each page with the headers of its diagnoses table: the diagnosis (as the report shows it), with no
	 *         findings, with Down syndrome, with Down syndrome and the ECG
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/metaphor.md", "Diagnosis", "No findings", "Down syndrome", "Down syndrome and ECG" },
			{ "docs/pt/metafora.md", "Diagnóstico", "Sem achados", "Síndrome de Down", "Síndrome de Down e ECG" },
		});
	}

	private final String pagePath;
	private final String diagnosis, none, down, downAndEcg;
	private TutorialPage page;
	private ProbabilisticNetwork net;
	private MetaphorTree tree;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param diagnosis header of the diagnosis column
	 * @param none header of the column with no findings
	 * @param down header of the column with Down syndrome
	 * @param downAndEcg header of the column with Down syndrome and the ECG
	 */
	public MetaphorPageTest(String pagePath, String diagnosis, String none, String down, String downAndEcg) {
		this.pagePath = pagePath;
		this.diagnosis = diagnosis;
		this.none = none;
		this.down = down;
		this.downAndEcg = downAndEcg;
	}

	/** Opens the network as the metaphor's open button does: loaded, compiled, shown in the tree. */
	@Before
	public void open() throws Exception {
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(NET);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		net = (ProbabilisticNetwork) new NetIO().load(file);
		net.compile();
		tree = new MetaphorTree(net);
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/** Steps 2 to 5: P(yes) of every diagnosis with no findings, with Down syndrome, then with the ECG too. */
	@Test
	public void diagnosesAfterEachFinding() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(downAndEcg);
		List<ProbabilisticNode> diagnoses = diagnoses();
		assertEquals(table.where() + ": one row per diagnosis of the report", diagnoses.size(), table.rows().size());

		tree.propagate();
		assertColumn(table, table.column(none));

		assertTrue(tree.setCheck(finding(DOWN), 0, MetaphorTree.CHECK_YES));
		tree.propagate();
		assertColumn(table, table.column(down));

		assertTrue(tree.setCheck(finding(ECG), 0, MetaphorTree.CHECK_YES));
		tree.propagate();
		assertColumn(table, table.column(downAndEcg));
	}

	/** Checks P(first state) of the row's diagnosis, in percent with two decimals, for every row of a column. */
	private void assertColumn(TutorialPage.Table table, int column) {
		assertTrue(table + ": no such column", column > 0);
		int nameColumn = table.column(diagnosis);
		for (List<String> row : table.rows()) {
			ProbabilisticNode n = diagnosis(row.get(nameColumn));
			double computed = n.getMarginalAt(0);
			assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + n.getName()
					+ " (computed: " + computed + ")",
					Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
		}
	}

	/** The diagnoses the report lists: explanation nodes with more than one state, as MetaphorResult does. */
	private List<ProbabilisticNode> diagnoses() {
		List<ProbabilisticNode> list = new ArrayList<ProbabilisticNode>();
		for (Node node : net.getExplanationNodes()) {
			if (node.getStatesSize() > 1) {
				list.add((ProbabilisticNode) node);
			}
		}
		return list;
	}

	/** The diagnosis whose label (what the report shows) is the cell's text. */
	private ProbabilisticNode diagnosis(String label) {
		for (ProbabilisticNode node : diagnoses()) {
			if (node.getDescription().equals(label)) {
				return node;
			}
		}
		throw new AssertionError("No diagnosis \"" + label + "\" in " + NET + " (from " + pagePath + ")");
	}

	/** The finding whose label (what the tree shows) is given. */
	private Node finding(String label) {
		for (Node node : net.getDescriptionNodes()) {
			if (node.getDescription().equals(label)) {
				return node;
			}
		}
		throw new AssertionError("No finding \"" + label + "\" in " + NET + " (from " + pagePath + ")");
	}
}
