package unbbayes.docs;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.UtilityNode;

/** Checks the expected values of the decision tutorial for the new window, in both languages (#5136). */
@RunWith(Parameterized.class)
public class InfluenceDiagram5PageTest {

	/** @return each page with the headings that find its three tables */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/influence-diagrams-5.md", "Expected value", "Drill: yes", "Price of the test" },
			{ "docs/pt/diagramas-de-influencia-5.md", "Valor esperado", "Drill: yes", "Preço do teste" },
		});
	}

	private final String path, value, drill, price;
	private ProbabilisticNetwork net;
	private JunctionTreeAlgorithm algorithm;

	public InfluenceDiagram5PageTest(String path, String value, String drill, String price) {
		this.path = path;
		this.value = value;
		this.drill = drill;
		this.price = price;
	}

	/** The first table: what each option of the test is worth. */
	@Test
	public void theTestIsWorthWhatThePageSays() throws Exception {
		TutorialPage page = TutorialPage.read(path);
		assertEquals(getClass().getName(), page.testClassName());
		compile(-10);
		for (List<String> row : page.tableWithColumn(value).rows()) {
			assertValue(row.get(1), "Test", TutorialPage.Table.key(row));
		}
	}

	/** The second table: drilling or not, after each result of the test. */
	@Test
	public void drillingIsWorthWhatThePageSays() throws Exception {
		TutorialPage.Table table = TutorialPage.read(path).tableWithColumn(drill);
		assertEquals(3, table.rows().size());
		for (List<String> row : table.rows()) {
			compile(-10);
			find("Test", "yes");
			find("Seismic", TutorialPage.Table.key(row));
			assertValue(row.get(1), "Drill", "yes");
			assertValue(row.get(2), "Drill", "no");
			assertBest(row.get(3), "Drill");
		}
	}

	/** The third table: the test at each price. */
	@Test
	public void thePriceChangesTheChoice() throws Exception {
		TutorialPage.Table table = TutorialPage.read(path).tableWithColumn(price);
		assertEquals(2, table.rows().size());
		for (List<String> row : table.rows()) {
			compile(-Integer.parseInt(TutorialPage.Table.key(row)));
			assertValue(row.get(1), "Test", "yes");
			assertValue(row.get(2), "Test", "no");
			assertBest(row.get(3), "Test");
		}
	}

	/** Loads the example with this utility for testing, and compiles it. */
	private void compile(int cost) throws Exception {
		net = (ProbabilisticNetwork) new NetIO()
				.load(TutorialPage.projectFile("examples/bn/net/oil-wildcatter.net"));
		PotentialTable costs = ((UtilityNode) net.getNode("Cost")).getProbabilityFunction();
		int[] coordinates = new int[costs.getVariablesSize()];
		coordinates[costs.indexOfVariable(net.getNode("Test"))] = state(net.getNode("Test"), "yes");
		costs.setValue(coordinates, cost);
		algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
	}

	private void find(String node, String state) {
		TreeVariable variable = (TreeVariable) net.getNode(node);
		variable.addFinding(state(variable, state));
		algorithm.propagate();
	}

	private double worth(String node, String option) {
		TreeVariable variable = (TreeVariable) net.getNode(node);
		return variable.getMarginalAt(state(variable, option));
	}

	/** A cell holds the value with one decimal, as the window shows it. */
	private void assertValue(String cell, String node, String option) {
		assertEquals(path + " " + node + " = " + option, String.format(Locale.ROOT, "%.1f", worth(node, option)),
				cell.trim().replace(',', '.'));
	}

	private void assertBest(String cell, String node) {
		assertEquals(path + " best of " + node, worth(node, "yes") > worth(node, "no") ? "yes" : "no", cell.trim());
	}

	private static int state(Node node, String name) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals(name)) {
				return i;
			}
		}
		throw new AssertionError("no state " + name + ": " + node);
	}
}
