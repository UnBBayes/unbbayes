package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeNode;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.datamining.classifiers.decisiontree.Id3;
import unbbayes.datamining.datamanipulation.ArffLoader;
import unbbayes.datamining.datamanipulation.Instance;
import unbbayes.datamining.datamanipulation.InstanceSet;

/**
 * Tutorial test for "Learn a decision tree with UnBMiner" ({@code docs/tutorials/data-mining.md}) and its
 * Portuguese version ({@code docs/pt/mineracao-de-dados.md}), issues #507, #422 and #443.
 * <p>
 * It reads the same data file as Select Program &gt; ID3 Classifier, with {@code play} as the class, and learns
 * the tree as the Learn button does. Then it reads two tables <em>from the page</em>:
 * <ul>
 * <li>the information gain of each attribute over the 14 days, recomputed here from the counts (three
 * decimals), and the attribute with the highest gain must be the one at the tree's root;</li>
 * <li>the learned tree, one row per leaf: the branch from the root, the decision and the number of days that
 * reach it, which must be exactly the tree UnBBayes learns.</li>
 * </ul>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the ID3 code changed its result (fix the
 * code, or update the page and its screenshots if the new result is right), or the page was edited by hand.
 */
@RunWith(Parameterized.class)
public class DataMiningPageTest {

	/** The data file the page uses, from the repository folder. */
	static final String DATA = "modules/unbbayes.datamining/examples/weather.nominal.arff";

	/** A leaf as {@link Id3#getTree()} shows it: {@code play = no (3.0)}. */
	private static final Pattern LEAF = Pattern.compile("(.+) \\((\\d+(?:\\.\\d+)?)\\)");

	/**
	 * @return each page with the headers of its two tables: the gains (attribute, gain) and the tree (branch,
	 *         decision, days)
	 */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/data-mining.md", "Attribute", "Information gain (bits)", "Branch", "Decision", "Days" },
			{ "docs/pt/mineracao-de-dados.md", "Atributo", "Ganho de informação (bits)", "Ramo", "Decisão", "Dias" },
		});
	}

	private final String pagePath;
	private final String attribute, gain, branch, decision, days;
	private TutorialPage page;
	private InstanceSet data;
	private Id3 id3;

	/**
	 * @param pagePath the page, from the repository folder
	 * @param attribute header of the gains table's attribute column
	 * @param gain header of its gain column
	 * @param branch header of the tree table's branch column
	 * @param decision header of its decision column
	 * @param days header of its column of days per leaf
	 */
	public DataMiningPageTest(String pagePath, String attribute, String gain, String branch, String decision,
			String days) {
		this.pagePath = pagePath;
		this.attribute = attribute;
		this.gain = gain;
		this.branch = branch;
		this.decision = decision;
		this.days = days;
	}

	/** Reads the data with the last attribute as the class and learns the tree, as the ID3 window does. */
	@Before
	public void learn() throws Exception {
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(DATA);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		ArffLoader loader = new ArffLoader(file, -1);
		while (loader.getInstance()) {
			// one instance per call
		}
		data = loader.getInstanceSet();
		// the Attributes tab selects the last attribute, play, as the class
		data.setClassIndex(data.numAttributes() - 1);
		id3 = new Id3();
		id3.buildClassifier(data);
	}

	/** The page names this class in its {@code tutorial-test} marker, so the docs check can find it. */
	@Test
	public void pageNamesThisTest() {
		assertEquals(pagePath + " must carry <!-- tutorial-test: " + getClass().getName() + " -->",
				getClass().getName(), page.testClassName());
	}

	/**
	 * The gains table: one row per attribute other than the class, each gain to three decimals, and the
	 * attribute with the highest gain is the one ID3 put at the root.
	 */
	@Test
	public void informationGains() {
		TutorialPage.Table table = page.tableWithColumn(gain);
		int nameColumn = table.column(attribute), gainColumn = table.column(gain);
		assertEquals(table.where() + ": one row per attribute but the class", data.numAttributes() - 1,
				table.rows().size());
		String best = null;
		double bestGain = -1;
		for (List<String> row : table.rows()) {
			int index = attributeIndex(row.get(nameColumn));
			double computed = informationGain(index);
			assertEquals(table.where() + ", gain of " + row.get(nameColumn) + " (computed: " + computed + ")",
					Math.round(table.number(row, gainColumn) * 1000), Math.round(computed * 1000));
			if (computed > bestGain) {
				bestGain = computed;
				best = row.get(nameColumn);
			}
		}
		TreeNode root = (TreeNode) id3.getTree().getModel().getRoot();
		String firstSplit = root.getChildAt(0).toString();
		assertTrue("The tree's root splits on " + firstSplit + ", not on " + best + ", the highest gain",
				firstSplit.startsWith(best + " = "));
	}

	/** The tree table lists every leaf of the learned tree, with its branch and its number of days. */
	@Test
	public void learnedTree() {
		TutorialPage.Table table = page.tableWithColumn(branch);
		int branchColumn = table.column(branch), decisionColumn = table.column(decision),
				daysColumn = table.column(days);
		Set<String> onPage = new TreeSet<String>();
		for (List<String> row : table.rows()) {
			onPage.add(row.get(branchColumn) + " -> " + row.get(decisionColumn) + " ("
					+ Math.round(table.number(row, daysColumn)) + ")");
		}
		Set<String> learned = new TreeSet<String>();
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) id3.getTree().getModel().getRoot();
		for (Enumeration<?> e = root.depthFirstEnumeration(); e.hasMoreElements();) {
			DefaultMutableTreeNode node = (DefaultMutableTreeNode) e.nextElement();
			if (!node.isLeaf()) {
				continue;
			}
			Matcher leaf = LEAF.matcher(node.toString());
			assertTrue("Leaf " + node + " is not shown as 'class = value (days)'", leaf.matches());
			StringBuilder path = new StringBuilder();
			for (Object step : node.getParent() == null ? new Object[0] : ((DefaultMutableTreeNode) node.getParent()).getUserObjectPath()) {
				if (!step.equals(root.getUserObject())) { // the top node, "Root" or "Raiz" by language (#517)
					path.append(path.length() == 0 ? "" : ", ").append(step);
				}
			}
			learned.add(path + " -> " + leaf.group(1) + " (" + Math.round(Double.parseDouble(leaf.group(2))) + ")");
		}
		assertEquals(table.where() + ": the learned tree", learned, onPage);
	}

	/** @return the index of the attribute with this name */
	private int attributeIndex(String name) {
		for (int i = 0; i < data.numAttributes(); i++) {
			if (data.getAttribute(i).getAttributeName().equals(name) && i != data.getClassIndex()) {
				return i;
			}
		}
		throw new AssertionError("No attribute " + name + " in " + DATA + " (from " + pagePath + ")");
	}

	/**
	 * Information gain of splitting all the days on one attribute: the class entropy minus the weighted
	 * entropy of the class within each value, in bits.
	 */
	private double informationGain(int attributeIndex) {
		int values = data.getAttribute(attributeIndex).numValues();
		int classes = data.getClassAttribute().numValues();
		double[][] counts = new double[values][classes];
		double[] classCounts = new double[classes];
		for (int i = 0; i < data.numInstances(); i++) {
			Instance day = data.getInstance(i);
			int value = (int) day.getValue(attributeIndex);
			int klass = (int) day.getValue(data.getClassIndex());
			counts[value][klass] += day.getWeight();
			classCounts[klass] += day.getWeight();
		}
		double total = 0;
		for (double c : classCounts) {
			total += c;
		}
		double remainder = 0;
		for (double[] valueCounts : counts) {
			double n = 0;
			for (double c : valueCounts) {
				n += c;
			}
			remainder += n / total * entropy(valueCounts);
		}
		return entropy(classCounts) - remainder;
	}

	/** @return the entropy, in bits, of a distribution given by counts */
	private static double entropy(double[] counts) {
		double total = 0, h = 0;
		for (double c : counts) {
			total += c;
		}
		for (double c : counts) {
			if (c > 0) {
				h -= c / total * Math.log(c / total) / Math.log(2);
			}
		}
		return h;
	}
}
