package unbbayes.datamining.datamanipulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.datamining.classifiers.Classifier;
import unbbayes.datamining.classifiers.CombinatorialNeuralModel;
import unbbayes.datamining.classifiers.NaiveBayes;
import unbbayes.datamining.classifiers.NeuralNetwork;
import unbbayes.datamining.classifiers.decisiontree.C45;
import unbbayes.datamining.classifiers.decisiontree.DecisionTreeLearning;
import unbbayes.datamining.classifiers.decisiontree.Id3;
import unbbayes.datamining.discretize.sample.UniformDistributionSampler;
import unbbayes.datamining.discretize.FrequencyDiscretization;
import unbbayes.datamining.discretize.IDiscretization;
import unbbayes.datamining.discretize.RangeDiscretization;
import unbbayes.datamining.discretize.RangeDiscretizationWithZero;

/** A {@code ?} in a data file is a value that is not there (#3108): not the first category, and not zero. */
public class MissingValuesTest {

	private static final String GAPS = "@relation gaps\n@attribute colour {red, green}\n@attribute size real\n"
			+ "@attribute play {yes, no}\n@data\n"
			+ "red,10,yes\n?,20,yes\ngreen,?,no\ngreen,40,no\nred,30,?\nred,50,yes\n";

	private static InstanceSet load(File file) throws Exception {
		ArffLoader loader = new ArffLoader(file, -1);
		while (loader.getInstance()) {
			// read all instances
		}
		InstanceSet set = loader.getInstanceSet();
		set.setClassIndex(set.numAttributes() - 1);
		return set;
	}

	private static InstanceSet load(String text) throws Exception {
		File file = File.createTempFile("gaps", ".arff");
		file.deleteOnExit();
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return load(file);
	}

	@Test
	public void weather2HasThreeOutlooksAndOneMissing() throws Exception {
		InstanceSet set = load(new File("examples/weather2.arff"));
		assertEquals(3, set.getAttribute(0).numValues());
		int missing = 0;
		for (int i = 0; i < set.numInstances(); i++) {
			if (set.getInstance(i).isMissing(0)) {
				missing++;
				assertEquals("?", set.getInstance(i).stringValue(0));
			}
		}
		assertEquals(1, missing);
	}

	@Test
	public void aQuestionMarkInANumberColumnIsNotZero() throws Exception {
		InstanceSet set = load(GAPS);
		assertTrue(set.getInstance(2).isMissing(1));
		assertFalse(set.getInstance(0).isMissing(1));
		assertTrue(set.getInstance(1).isMissing(0));
		assertTrue(set.getInstance(4).classIsMissing());

		// the column's numbers are 10, 20, 40, 30, 50
		Stats stats = set.getAttributeStats(1).getNumericStats();
		assertEquals(10, stats.getMin(), 0);
		assertEquals(50, stats.getMax(), 0);
		assertEquals(30, stats.getMean(), 1e-5);
		assertEquals(30, Utils.mean(set, 1), 1e-5);
		assertEquals(Math.sqrt((400 + 100 + 100 + 0 + 400) / 4.0), Utils.standardDeviation(set, 1, 30), 1e-5);
	}

	@Test
	public void textInANumberColumnSaysWhere() throws Exception {
		try {
			load(GAPS.replace("green,40,no", "green,big,no"));
			fail("text was read as a number");
		} catch (IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("\"big\""));
			assertTrue(e.getMessage(), e.getMessage().contains("line 9, column 2"));
		}
	}

	@Test
	public void naiveBayesLeavesTheMissingClueOut() throws Exception {
		File file = new File("examples/weather.nominal.arff");
		InstanceSet set = load(file);
		NaiveBayes classifier = new NaiveBayes();
		classifier.buildClassifier(set);
		Instance asked = new Instance(set.numAttributes());
		// outlook missing, temperature cool, humidity high, windy TRUE, class unused, weight
		asked.data = new float[] { Instance.MISSING_VALUE, 2, 0, 0, 0, 1 };
		float[] found = classifier.distributionForInstance(asked);

		// Laplace counts over the file's rows, without outlook
		List<String[]> rows = new ArrayList<String[]>();
		boolean data = false;
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
			if (data && !line.trim().isEmpty()) {
				rows.add(line.trim().split(","));
			}
			data |= line.trim().equalsIgnoreCase("@data");
		}
		double[] p = new double[2];
		String[] classes = { "yes", "no" };
		for (int k = 0; k < 2; k++) {
			int total = 0, cool = 0, high = 0, windy = 0;
			for (String[] row : rows) {
				if (row[4].equals(classes[k])) {
					total++;
					cool += row[1].equals("cool") ? 1 : 0;
					high += row[2].equals("high") ? 1 : 0;
					windy += row[3].equals("TRUE") ? 1 : 0;
				}
			}
			p[k] = (total + 1.0) / (rows.size() + 2) * (cool + 1.0) / (total + 3) * (high + 1.0) / (total + 2)
					* (windy + 1.0) / (total + 2);
		}
		assertEquals(0.419, p[0] / (p[0] + p[1]), 5e-4); // the number on the issue
		assertEquals(p[0] / (p[0] + p[1]), found[0], 1e-4);
		assertEquals(p[1] / (p[0] + p[1]), found[1], 1e-4);
	}

	@Test
	public void discretizingKeepsAGapMissing() throws Exception {
		IDiscretization[] methods = { new RangeDiscretization(load(GAPS)), new FrequencyDiscretization(load(GAPS)),
				new RangeDiscretizationWithZero(load(GAPS)) };
		for (IDiscretization method : methods) {
			InstanceSet set = method.getInstances();
			method.transformAttribute(set.getAttribute(1), 2);
			set = method.getInstances();
			for (int i = 0; i < set.numInstances(); i++) {
				assertEquals(method.getName() + ", row " + i, i == 2, set.getInstance(i).isMissing(1));
			}
		}
		// two equal ranges over 10..50
		RangeDiscretization range = new RangeDiscretization(load(GAPS));
		range.transformAttribute(range.getInstances().getAttribute(1), 2);
		int[] bins = { 0, 0, -1, 1, 1, 1 };
		for (int i = 0; i < bins.length; i++) {
			if (bins[i] >= 0) {
				assertEquals("row " + i, bins[i], (int) range.getInstances().getInstance(i).getValue(1));
			}
		}
	}

	@Test
	public void theLearnersDoNotReadAGapAsAValue() throws Exception {
		// neural network: finite answers, also when a clue is missing
		NeuralNetwork network = new NeuralNetwork(0.3f, false, 0.2f, 3, NeuralNetwork.SIGMOID, 20,
				NeuralNetwork.LINEAR_NORMALIZATION, 1, NeuralNetwork.NO_ERROR_VARIATION_STOP_CRITERION);
		InstanceSet set = load(GAPS);
		network.buildClassifier(set);
		assertEquals("the data given is not changed", 6, set.numInstances());
		for (int i = 0; i < set.numInstances(); i++) {
			for (float value : network.distributionForInstance(set.getInstance(i))) {
				assertFalse("row " + i, Float.isNaN(value));
			}
		}

		// combinatorial model
		CombinatorialNeuralModel model = new CombinatorialNeuralModel(2);
		InstanceSet nominal = load(GAPS.replace("size real", "size {10,20,30,40,50}"));
		model.buildClassifier(nominal);
		for (int i = 0; i < nominal.numInstances(); i++) {
			model.distributionForInstance(nominal.getInstance(i));
		}

		// C4.5 learns from the rows with a class
		C45 tree = new C45();
		tree.buildClassifier(load(GAPS));
		tree.distributionForInstance(set.getInstance(2));

		// ID3 does not accept gaps in a clue and says so
		try {
			new Id3().buildClassifier(nominal);
			fail("ID3 accepted missing values");
		} catch (Exception e) {
			assertTrue(e.getMessage(), e.getMessage().toLowerCase().contains("missing"));
		}
	}

	@Test
	public void theTreesDoNotReadAGapAsTheFirstValue() throws Exception {
		// play follows the clue: red is yes (2 rows), green is no (3 rows)
		InstanceSet set = load("@relation t\n@attribute colour {red, green}\n@attribute play {yes, no}\n@data\n"
				+ "red,yes\nred,yes\ngreen,no\ngreen,no\ngreen,no\n");
		Instance asked = new Instance(2);
		asked.data = new float[] { Instance.MISSING_VALUE, 0, 1 };
		Classifier[] trees = { new C45(), new Id3() };
		((C45) trees[0]).buildClassifier(set);
		((Id3) trees[1]).buildClassifier(set);
		for (Classifier tree : trees) {
			asked.setInstanceSet(set);
			float[] found = ((DecisionTreeLearning) tree).distributionForInstance(asked);
			// all five rows: 2 yes and 3 no, with the Laplace correction the trees use
			assertEquals(tree.getClass().getSimpleName(), 3 / 7.0, found[0], 1e-5);
			assertEquals(tree.getClass().getSimpleName(), 4 / 7.0, found[1], 1e-5);
		}
	}

	@Test
	public void samplingBackFromIntervalsKeepsAGapMissing() throws Exception {
		InstanceSet set = load("@relation t\n@attribute width {_0_to_1, _1_to_2}\n@data\n_1_to_2\n?\n");
		UniformDistributionSampler sampler = new UniformDistributionSampler(set);
		sampler.transformAttribute(sampler.getInstances().getAttribute(0), 2);
		InstanceSet sampled = sampler.getInstances();
		assertTrue(sampled.getInstance(1).isMissing(0));
		assertTrue(sampled.getInstance(0).getValue(0) >= 1);
	}

	/** Trees learned from {@code rows}, asked {@code values} (the clues, then an unused class) */
	private static float[] ask(DecisionTreeLearning tree, InstanceSet set, float... values) throws Exception {
		Instance asked = new Instance(set.numAttributes());
		asked.data = new float[values.length + 2];
		System.arraycopy(values, 0, asked.data, 0, values.length);
		asked.data[values.length + 1] = 1;
		asked.setInstanceSet(set);
		return tree.distributionForInstance(asked);
	}

	private static String times(int n, String row) {
		return String.join("", java.util.Collections.nCopies(n, row + "\n"));
	}

	@Test
	public void aBranchNoRowReachedIsNotCountedForAGap() throws Exception {
		InstanceSet set = load("@relation t\n@attribute a {p, q, z1, z2, z3, z4}\n@attribute b {u, v}\n"
				+ "@attribute play {yes, no}\n@data\n" + times(6, "p,u,yes") + times(14, "p,v,no")
				+ times(6, "q,u,yes") + times(6, "q,v,yes"));
		C45 c45 = new C45();
		c45.buildClassifier(set);
		Id3 id3 = new Id3();
		id3.buildClassifier(set);
		for (DecisionTreeLearning tree : new DecisionTreeLearning[] { c45, id3 }) {
			// b = v: a = p says no (14 rows), a = q does not use b and says yes (12 rows); no z has a row
			float[] found = ask(tree, set, Instance.MISSING_VALUE, 1);
			assertEquals(tree.getClass().getSimpleName(), 13 / 28.0, found[0], 1e-5);
		}
	}

	@Test
	public void aGapWhereNoBranchHasARowAnswersFromTheNodesAbove() throws Exception {
		InstanceSet set = load("@relation t\n@attribute a {p, q}\n@attribute b {u, w, v}\n@attribute play {yes, no}\n"
				+ "@data\n" + times(6, "p,u,yes") + times(2, "p,w,no") + times(3, "q,u,no") + times(5, "q,w,yes"));
		C45 c45 = new C45();
		c45.buildClassifier(set);
		Id3 id3 = new Id3();
		id3.buildClassifier(set);
		for (DecisionTreeLearning tree : new DecisionTreeLearning[] { c45, id3 }) {
			// neither a = p nor a = q has a row with b = v: both answer with their own rows, 11 yes of 16
			float[] found = ask(tree, set, Instance.MISSING_VALUE, 2);
			assertEquals(tree.getClass().getSimpleName(), 12 / 18.0, found[0], 1e-5);
		}
	}

	@Test
	public void c45DoesNotSplitOnAColumnWithNoValues() throws Exception {
		InstanceSet set = load("@relation t\n@attribute a {p, q}\n@attribute b {u, v}\n@attribute play {yes, no}\n"
				+ "@data\n" + times(3, "?,u,yes") + times(2, "?,v,no"));
		C45 tree = new C45();
		tree.buildClassifier(set);
		// b alone gives the class: none of the 2 rows with v is yes
		assertEquals(1 / 4.0, ask(tree, set, Instance.MISSING_VALUE, 1)[0], 1e-5);
	}

	@Test
	public void c45SharesAGapInANumberColumnBetweenBothSides() throws Exception {
		InstanceSet set = load("@relation t\n@attribute x real\n@attribute play {yes, no}\n@data\n"
				+ times(6, "1,no") + times(2, "9,yes") + times(1, "?,yes"));
		C45 tree = new C45();
		tree.buildClassifier(set);
		// both sides together are the 9 rows, 3 of them yes
		assertEquals(4 / 11.0, ask(tree, set, Instance.MISSING_VALUE)[0], 1e-5);
	}

	@Test
	public void c45LearnsWithANumberColumnOfOnlyGaps() throws Exception {
		String header = "@relation t\n@attribute colour {red, green}\n@attribute size real\n"
				+ "@attribute play {yes, no}\n@data\n";
		// no size at all, and size only on the red rows, so that a node below has none
		String[] data = { "red,?,yes\nred,?,yes\ngreen,?,no\ngreen,?,no\nred,?,no\n",
				"red,1,yes\nred,2,yes\ngreen,?,no\ngreen,?,no\ngreen,?,yes\nred,3,no\n" };
		for (String rows : data) {
			InstanceSet set = load(header + rows);
			C45 tree = new C45();
			tree.buildClassifier(set);
			Instance asked = new Instance(3);
			asked.data = new float[] { 1, Instance.MISSING_VALUE, Instance.MISSING_VALUE };
			asked.setInstanceSet(set);
			float[] found = tree.distributionForInstance(asked);
			assertEquals(1.0, found[0] + found[1], 1e-5);
			assertTrue("green is mostly no", found[1] > found[0]);
		}
	}
}
