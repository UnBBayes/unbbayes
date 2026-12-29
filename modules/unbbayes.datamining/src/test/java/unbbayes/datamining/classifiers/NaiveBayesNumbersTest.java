package unbbayes.datamining.classifiers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.datamining.datamanipulation.ArffLoader;
import unbbayes.datamining.datamanipulation.Instance;
import unbbayes.datamining.datamanipulation.InstanceSet;

/**
 * Naive Bayes on {@code weather.arff}, whose number columns come after a category (#3109), against the same classifier
 * written here from the file's text: Laplace counts for categories, and for numbers a normal per class with the sample
 * deviation, taken over the column's precision (the mean gap between its different values).
 */
public class NaiveBayesNumbersTest {

	private static final File WEATHER = new File("examples/weather.arff");
	private static final String[] OUTLOOK = { "sunny", "overcast", "rainy" };
	private static final String[] WINDY = { "TRUE", "FALSE" };
	private static final String[] PLAY = { "yes", "no" };

	private static InstanceSet load() throws Exception {
		ArffLoader loader = new ArffLoader(WEATHER, -1);
		while (loader.getInstance()) {
			// read all instances
		}
		InstanceSet set = loader.getInstanceSet();
		set.setClassIndex(set.numAttributes() - 1);
		return set;
	}

	private static List<String[]> rows() throws Exception {
		List<String[]> rows = new ArrayList<String[]>();
		boolean data = false;
		for (String line : Files.readAllLines(WEATHER.toPath(), StandardCharsets.UTF_8)) {
			if (data && !line.trim().isEmpty()) {
				rows.add(line.trim().split(","));
			}
			data |= line.trim().equalsIgnoreCase("@data");
		}
		return rows;
	}

	private static double precision(List<String[]> rows, int column) {
		TreeSet<Double> values = new TreeSet<Double>();
		for (String[] row : rows) {
			values.add(Double.parseDouble(row[column]));
		}
		return (values.last() - values.first()) / (values.size() - 1);
	}

	/** The area of the normal density from {@code from} to {@code to}, by Simpson's rule. */
	private static double area(double from, double to, double mean, double deviation) {
		int steps = 1000;
		double width = (to - from) / steps, sum = 0;
		for (int i = 0; i <= steps; i++) {
			double z = (from + i * width - mean) / deviation;
			sum += (i == 0 || i == steps ? 1 : i % 2 == 1 ? 4 : 2) * Math.exp(-z * z / 2);
		}
		return sum * width / 3 / (deviation * Math.sqrt(2 * Math.PI));
	}

	/** @return P(yes), P(no) for the observation: outlook, temperature, humidity, windy */
	private static double[] expected(List<String[]> rows, String outlook, double temperature, double humidity, String windy)
			throws Exception {
		double[] out = new double[PLAY.length];
		for (int k = 0; k < PLAY.length; k++) {
			List<String[]> of = new ArrayList<String[]>();
			for (String[] row : rows) {
				if (row[4].equals(PLAY[k])) {
					of.add(row);
				}
			}
			double p = (of.size() + 1.0) / (rows.size() + PLAY.length);
			int sunny = 0, windyRows = 0;
			for (String[] row : of) {
				sunny += row[0].equals(outlook) ? 1 : 0;
				windyRows += row[3].equals(windy) ? 1 : 0;
			}
			p *= (sunny + 1.0) / (of.size() + OUTLOOK.length) * (windyRows + 1.0) / (of.size() + WINDY.length);
			double[] values = { temperature, humidity };
			for (int column = 1; column <= 2; column++) {
				double mean = 0, squares = 0;
				for (String[] row : of) {
					mean += Double.parseDouble(row[column]) / of.size();
				}
				for (String[] row : of) {
					double difference = Double.parseDouble(row[column]) - mean;
					squares += difference * difference;
				}
				double deviation = Math.sqrt(squares / (of.size() - 1));
				double half = precision(rows, column) / 2;
				p *= area(values[column - 1] - half, values[column - 1] + half, mean, deviation);
			}
			out[k] = p;
		}
		double sum = out[0] + out[1];
		out[0] /= sum;
		out[1] /= sum;
		return out;
	}

	@Test
	public void everyNumberColumnHasAPrecision() throws Exception {
		float[] precision = load().computePrecision();
		assertEquals(2, precision.length);
		assertEquals(precision(rows(), 1), precision[0], 1e-4);
		assertEquals(precision(rows(), 2), precision[1], 1e-4);
		assertTrue(precision[1] > 0);
	}

	@Test
	public void theAnswerChangesWithTheHumidity() throws Exception {
		NaiveBayes classifier = new NaiveBayes();
		InstanceSet set = load();
		classifier.buildClassifier(set);
		double previous = -1;
		for (double humidity : new double[] { 65, 75, 90, 96 }) {
			Instance asked = new Instance(set.numAttributes());
			asked.data = new float[] { 0, 66, (float) humidity, 0, 0, 1 }; // sunny, 66, humidity, TRUE, class unused, weight
			float[] found = classifier.distributionForInstance(asked);
			double[] expected = expected(rows(), "sunny", 66, humidity, "TRUE");
			assertEquals("yes at " + humidity, expected[0], found[0], 1e-4);
			assertEquals("no at " + humidity, expected[1], found[1], 1e-4);
			assertNotEquals(previous, expected[0], 1e-3);
			previous = expected[0];
		}
	}
}
