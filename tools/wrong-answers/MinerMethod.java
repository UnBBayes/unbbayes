import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import unbbayes.datamining.classifiers.NaiveBayes;
import unbbayes.datamining.datamanipulation.Attribute;
import unbbayes.datamining.datamanipulation.Instance;
import unbbayes.datamining.datamanipulation.InstanceSet;

/**
 * UnBMiner's naive Bayes classifier: random nominal data with a weight per row, and the class in any column. The right answers come
 * from the counts with one added to each (Laplace), as the classifier describes itself. The case is that network: the class (N0) and
 * one child for each other attribute. Only the class is judged; a finding is a known value of an attribute.
 */
final class MinerMethod implements Method {

	private NaiveBayes classifier;
	private int[][] rows;
	private float[] weights;
	private int classColumn;
	private RandomCase of;
	private final Integer[] found = new Integer[64];

	@Override
	public String name() {
		return "miner-naive-bayes";
	}

	@Override
	public boolean takes(Kind kind) {
		return kind == Kind.STATE;
	}

	@Override
	public boolean has(Situation situation) {
		return situation == Situation.NOTHING || situation == Situation.STATE || situation == Situation.SEVERAL || situation == Situation.TAKEN_BACK
				|| situation == Situation.CLEARED;
	}

	@Override
	public boolean allows(RandomCase now, RandomCase.Evidence[] evidence) {
		return evidence[0] == null;
	}

	@Override
	public RandomCase suited(RandomCase ignored, Random random) {
		int attributes = 1 + random.nextInt(5);
		int[] states = new int[attributes + 1];
		for (int i = 0; i < states.length; i++) {
			states[i] = 2 + random.nextInt(3);
		}
		classColumn = random.nextInt(states.length);
		rows = new int[1 + random.nextInt(60)][states.length];
		weights = new float[rows.length];
		for (int r = 0; r < rows.length; r++) {
			weights[r] = random.nextBoolean() ? 1 : 1 + random.nextInt(20);
			for (int i = 0; i < states.length; i++) {
				rows[r][i] = random.nextInt(1 + random.nextInt(states[i]));
			}
		}
		int[][] parents = new int[states.length][];
		float[][] tables = new float[states.length][];
		for (int node = 0; node < states.length; node++) {
			parents[node] = node == 0 ? new int[0] : new int[] { 0 };
			int columns = node == 0 ? 1 : states[0];
			double[] counts = new double[columns * states[node]];
			double[] sums = new double[columns];
			Arrays.fill(counts, 1);
			Arrays.fill(sums, states[node]);
			for (int r = 0; r < rows.length; r++) {
				int column = node == 0 ? 0 : rows[r][0];
				counts[column * states[node] + rows[r][node]] += weights[r];
				sums[column] += weights[r];
			}
			tables[node] = new float[counts.length];
			for (int cell = 0; cell < counts.length; cell++) {
				tables[node][cell] = (float) (counts[cell] / sums[cell / states[node]]);
			}
		}
		return new RandomCase(states, parents, tables);
	}

	/** The column of the data for a node of the case: the class is node 0, the other attributes keep their order. */
	private int column(int node) {
		return node == 0 ? classColumn : node <= classColumn ? node - 1 : node;
	}

	@Override
	public void open(RandomCase newCase, Random random) throws Exception {
		of = newCase;
		Arrays.fill(found, null);
		int count = of.states.length;
		Attribute[] attributes = new Attribute[count];
		for (int node = 0; node < count; node++) {
			String[] values = new String[of.states[node]];
			for (int s = 0; s < values.length; s++) {
				values[s] = "s" + s;
			}
			int at = column(node);
			attributes[at] = new Attribute("N" + node, values, at);
		}
		// the loaders set the position of each attribute; the constructor for names doesn't
		for (int at = 0; at < count; at++) {
			java.lang.reflect.Field position = Attribute.class.getDeclaredField("attIndex");
			position.setAccessible(true);
			position.setInt(attributes[at], at);
		}
		InstanceSet data = new InstanceSet(rows.length, attributes);
		data.setClassIndex(classColumn);
		for (int r = 0; r < rows.length; r++) {
			float[] values = new float[count + 1];
			for (int node = 0; node < count; node++) {
				values[column(node)] = rows[r][node];
			}
			values[count] = weights[r];
			data.insertInstance(values);
		}
		classifier = new NaiveBayes();
		classifier.buildClassifier(data);
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) {
		found[node] = state;
	}

	@Override
	public void takeBack(int node) {
		found[node] = null;
	}

	@Override
	public void clear() {
		Arrays.fill(found, null);
	}

	@Override
	public void change(RandomCase to) {
		throw new UnsupportedOperationException();
	}

	@Override
	public void saveAndOpen() {
		throw new UnsupportedOperationException();
	}

	@Override
	public Shown calculate(long samples) throws Exception {
		float[] values = new float[of.states.length + 1];
		values[of.states.length] = 1;
		values[classColumn] = Instance.MISSING_VALUE;
		for (int node = 1; node < of.states.length; node++) {
			values[column(node)] = found[node] == null ? Instance.MISSING_VALUE : found[node];
		}
		float[] shown = classifier.distributionForInstance(new Instance(values, 0));
		double[][] ret = new double[of.states.length][];
		for (int node = 0; node < ret.length; node++) {
			ret[node] = new double[of.states[node]];
			Arrays.fill(ret[node], NOT_JUDGED);
		}
		for (int s = 0; s < of.states[0]; s++) {
			ret[0][s] = shown[s];
		}
		return new Shown(ret, null, 0);
	}

	@Override
	public String describe() {
		List<String> data = new ArrayList<>();
		for (int r = 0; r < Math.min(rows.length, 10); r++) {
			data.add(Arrays.toString(rows[r]) + " x " + weights[r]);
		}
		return "  class column " + classColumn + ", " + rows.length + " rows (N0.., weight), first " + data + "\n";
	}
}
