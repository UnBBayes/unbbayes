package unbbayes.docs;

import static org.junit.Assert.assertEquals;

import java.io.File;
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
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** Checks the probabilities of the tutorial for the new window against UnBBayes, in both languages (#5136). */
@RunWith(Parameterized.class)
public class FirstNetwork5PageTest {

	/** The short names behind the rows of the page's table, in its order. */
	private static final String[] ROWS = { "A", "S", "T", "L", "B", "E", "X", "D" };

	/** @return each page with the heading of its table's second column */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/get-started/first-network-5.md", "Nothing observed" },
			{ "docs/pt/primeira-rede-5.md", "Nada observado" },
		});
	}

	private final String path;
	private final String heading;

	public FirstNetwork5PageTest(String path, String heading) {
		this.path = path;
		this.heading = heading;
	}

	/** Each column of the table holds what UnBBayes gives after the observations up to it. */
	@Test
	public void theTableIsWhatUnBBayesGives() throws Exception {
		TutorialPage page = TutorialPage.read(path);
		assertEquals(getClass().getName(), page.testClassName());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(TutorialPage.projectFile("examples/bn/net/asia.net"));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		TutorialPage.Table table = page.tableWithColumn(heading);
		List<List<String>> rows = table.rows();
		assertEquals(ROWS.length, rows.size());
		String[] observed = { null, "X", "D", "A" }; // what each column adds
		for (int column = 1; column <= observed.length; column++) {
			if (observed[column - 1] != null) {
				ProbabilisticNode node = (ProbabilisticNode) net.getNode(observed[column - 1]);
				node.addFinding(yes(node));
				algorithm.propagate();
			}
			for (int row = 0; row < ROWS.length; row++) {
				String cell = rows.get(row).get(column).replace("*", "").trim();
				if (cell.endsWith("%")) {
					ProbabilisticNode node = (ProbabilisticNode) net.getNode(ROWS[row]);
					assertEquals(path + " " + ROWS[row] + " column " + column,
							String.format(Locale.ROOT, "%.1f %%", 100 * node.getMarginalAt(yes(node))), cell);
				}
			}
		}
	}

	private static int yes(Node node) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equals("yes")) {
				return i;
			}
		}
		throw new AssertionError("no state yes: " + node);
	}
}
