package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.prm.DefaultSQLPRMIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.prm.IAttributeValue;
import unbbayes.prs.prm.IPRM;
import unbbayes.prs.prm.IPRMClass;
import unbbayes.prs.prm.IPRMObject;
import unbbayes.prs.prm.compiler.PRMToBNCompiler;

/**
 * Tutorial test for "Try probabilistic relational models (PRM)" ({@code docs/tutorials/prm.md}) and its
 * Portuguese version ({@code docs/pt/prm.md}), issues #502 and #443.
 * <p>
 * It opens the same {@code .sql} file the page opens and does what the Skeleton tab's compile button does:
 * compiles the PRM into a Bayesian network from George Washington's BloodType cell, first with no evidence, then
 * with O typed in Mary's BloodType cell. Then it reads two tables <em>from the page</em>: the probabilities of
 * every node of the first network (one row per node, one column per blood type) and George Washington's blood
 * type without and with Mary's evidence, checked to the two decimals of a percentage the page shows.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the PRM code changed a result (fix the code,
 * or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class PrmPageTest {

	/** The example the page uses, from the repository folder. */
	static final String EXAMPLE = "modules/unbbayes.prs.prm/examples/BloodType_AUX.sql";

	/** The cell the page compiles from: its object (the id column) and its attribute (column). */
	static final String QUERY_ID = "George Washington", ATTRIBUTE = "BloodType";

	/**
	 * @return each page with the headers of its two tables: the nodes table's first column, and the blood type,
	 *         no evidence and given-Mary columns of George Washington's table
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/prm.md", "Node", "Blood type", "No evidence", "Given Mary's is O" },
			{ "docs/pt/prm.md", "Nó", "Tipo sanguíneo", "Sem evidência", "Dado que o de Mary é O" },
		});
	}

	private final String pagePath;
	private final String node, bloodType, noEvidence, givenMary;
	private TutorialPage page;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param node header of the first column of the nodes table
	 * @param bloodType header of the first column of George Washington's table
	 * @param noEvidence header of its column without evidence
	 * @param givenMary header of its column given Mary's blood type is O
	 */
	public PrmPageTest(String pagePath, String node, String bloodType, String noEvidence, String givenMary) {
		this.pagePath = pagePath;
		this.node = node;
		this.bloodType = bloodType;
		this.noEvidence = noEvidence;
		this.givenMary = givenMary;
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

	/** Step 3: every node of the compiled network, one row each, with the probability of each blood type. */
	@Test
	public void compiledNetwork() throws Exception {
		ProbabilisticNetwork net = compile(null);
		TutorialPage.Table table = page.tableWithColumn(node);
		assertEquals(table + ": one row per node", net.getNodeCount(), table.rows().size());
		int nodeColumn = table.column(node);
		for (List<String> row : table.rows()) {
			TreeVariable n = (TreeVariable) net.getNode(row.get(nodeColumn));
			assertNotNull(table.where() + ": no node " + row.get(nodeColumn) + " in " + net.getNodes(), n);
			for (int s = 0; s < n.getStatesSize(); s++) {
				int column = table.column(n.getStateAt(s));
				assertTrue(table + ": no column " + n.getStateAt(s), column >= 0);
				assertPercent(table, row, column, n.getMarginalAt(s), n.getName() + " = " + n.getStateAt(s));
			}
		}
	}

	/** Step 4: George Washington's blood type, with no evidence and given Mary's is O. */
	@Test
	public void georgeWashingtonGivenMary() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(givenMary);
		assertColumn(table, table.column(noEvidence), compile(null));
		assertColumn(table, table.column(givenMary), compile("O"));
	}

	/** Checks P(George Washington's BloodType = the row's blood type) for every row of one column. */
	private void assertColumn(TutorialPage.Table table, int column, ProbabilisticNetwork net) {
		assertTrue(table + ": no such column", column > 0);
		TreeVariable gw = (TreeVariable) net.getNode("Person_" + QUERY_ID + "_" + ATTRIBUTE);
		assertNotNull(gw);
		assertEquals(table + ": one row per blood type", gw.getStatesSize(), table.rows().size());
		int typeColumn = table.column(bloodType);
		for (List<String> row : table.rows()) {
			int state = stateIndex(gw, row.get(typeColumn));
			assertPercent(table, row, column, gw.getMarginalAt(state), gw.getName() + " = " + row.get(typeColumn));
		}
	}

	private void assertPercent(TutorialPage.Table table, List<String> row, int column, double computed,
			String what) {
		assertEquals(table.where() + ", column \"" + table.header().get(column) + "\", " + what + " (computed: "
				+ computed + ")", Math.round(table.number(row, column) * 100), Math.round(computed * 10000));
	}

	/**
	 * Opens the example and compiles it from George Washington's BloodType, as the Skeleton tab's compile button
	 * does (the plug-in's GUI calls the same compiler with a single-cell query).
	 *
	 * @param maryBloodType the value typed in Mary's BloodType cell, or null for none
	 * @return the compiled network, with its evidence propagated
	 */
	static ProbabilisticNetwork compile(String maryBloodType) throws Exception {
		File file = TutorialPage.projectFile(EXAMPLE);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		IPRM prm = (IPRM) new DefaultSQLPRMIO().load(file);
		if (maryBloodType != null) {
			cell(prm, "Mary").setValue(maryBloodType);
		}
		return (ProbabilisticNetwork) PRMToBNCompiler.newInstance().compile(null, prm,
				Collections.singleton(cell(prm, QUERY_ID)));
	}

	/** @return the BloodType cell of the Person whose id is given */
	private static IAttributeValue cell(IPRM prm, String id) {
		IPRMClass person = prm.findPRMClassByName("Person");
		for (IPRMObject object : person.getPRMObjects()) {
			if (id.equals(object.getAttributeValueMap().get(person.findAttributeDescriptorByName("id")).getValue())) {
				return object.getAttributeValueMap().get(person.findAttributeDescriptorByName(ATTRIBUTE));
			}
		}
		throw new AssertionError("No Person " + id + " in " + EXAMPLE);
	}

	private static int stateIndex(TreeVariable node, String state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (state.equals(node.getStateAt(i))) {
				return i;
			}
		}
		throw new AssertionError("State " + state + " of node " + node.getName());
	}
}
