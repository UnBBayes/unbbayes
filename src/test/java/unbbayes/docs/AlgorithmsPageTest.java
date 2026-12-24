package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Checks "Inference and learning algorithms" ({@code docs/reference/algorithms.md}, #1938) against the program:
 * the classes and plug-ins it names exist, and each algorithm its first table offers in text mode does on Asia what
 * the table says.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree</b>: fix whichever is wrong.
 */
public class AlgorithmsPageTest {

	private static final String PAGE = "docs/reference/algorithms.md";
	private static final String ASIA = "examples/bn/net/asia.net";
	private static final String TEXT_MODE = "Text mode (-a CLASS)";
	private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)\\]\\(");

	private TutorialPage page;

	@Before
	public void readPage() throws Exception {
		page = TutorialPage.read(PAGE);
	}

	@Test
	public void pageNamesThisTest() {
		assertEquals(getClass().getName(), page.testClassName());
	}

	/** Every class of the first table can be loaded; a name without a package is in the package of the one before it. */
	@Test
	public void classesExist() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(TEXT_MODE);
		for (List<String> row : table.rows()) {
			List<String> names = classNames(row.get(table.column("Class")));
			assertTrue(table.where() + ": a class in " + row, !names.isEmpty());
			for (String name : names) {
				Class.forName(name);
			}
		}
	}

	/** "yes" and "default" give the junction tree's numbers; "wrong output" does not. */
	@Test
	public void textModeAlgorithmsDoWhatTheTableSays() throws Exception {
		TutorialPage.Table table = page.tableWithColumn(TEXT_MODE);
		List<Float> expected = marginals(new JunctionTreeAlgorithm());
		int right = 0;
		int wrong = 0;
		for (List<String> row : table.rows()) {
			String textMode = row.get(table.column(TEXT_MODE));
			if (textMode.equals("no")) {
				continue;
			}
			String name = classNames(row.get(table.column("Class"))).get(0);
			List<Float> computed = marginals((IInferenceAlgorithm) Class.forName(name).newInstance());
			boolean same = same(expected, computed);
			if (textMode.contains("wrong output")) {
				assertTrue(name + " gives the right numbers now: correct the page", !same);
				wrong++;
			} else {
				assertTrue(name + ": expected " + expected + ", computed " + computed, same);
				right++;
			}
		}
		assertEquals("algorithms that work in text mode", 4, right);
		assertEquals("algorithms that give wrong output", 1, wrong);
	}

	/** Every plug-in of the last table is a module of this repository. */
	@Test
	public void pluginsExist() {
		TutorialPage.Table table = page.tableWithColumn("Plug-in");
		assertTrue(table + ": rows", !table.rows().isEmpty());
		for (List<String> row : table.rows()) {
			Matcher plugin = LINK.matcher(row.get(table.column("Plug-in")));
			assertTrue(table.where() + ": a plug-in in " + row, plugin.find());
			assertTrue("modules/" + plugin.group(1) + "/pom.xml",
					TutorialPage.projectFile("modules/" + plugin.group(1) + "/pom.xml").isFile());
		}
	}

	private static List<String> classNames(String cell) {
		List<String> names = new ArrayList<String>();
		String packageName = "";
		for (String name : cell.split(", *")) {
			if (name.indexOf('.') < 0) {
				name = packageName + name;
			}
			packageName = name.substring(0, name.lastIndexOf('.') + 1);
			names.add(name);
		}
		return names;
	}

	/** The marginals of all nodes of Asia given X = yes. */
	private static List<Float> marginals(IInferenceAlgorithm algorithm) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(TutorialPage.projectFile(ASIA));
		algorithm.setNetwork(net);
		algorithm.run();
		ProbabilisticNode xRay = (ProbabilisticNode) net.getNode("X");
		assertEquals("yes", xRay.getStateAt(0));
		xRay.addFinding(0);
		algorithm.propagate();
		List<Float> marginals = new ArrayList<Float>();
		for (Node node : net.getNodes()) {
			for (int i = 0; i < node.getStatesSize(); i++) {
				marginals.add(((ProbabilisticNode) node).getMarginalAt(i));
			}
		}
		return marginals;
	}

	private static boolean same(List<Float> expected, List<Float> computed) {
		if (expected.size() != computed.size()) {
			return false;
		}
		for (int i = 0; i < expected.size(); i++) {
			// written so that NaN counts as different
			if (!(Math.abs(expected.get(i) - computed.get(i)) < 1e-6)) {
				return false;
			}
		}
		return true;
	}
}
