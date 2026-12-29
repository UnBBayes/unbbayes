import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import unbbayes.learning.ParameterFitter;
import unbbayes.learning.TextModeLearningToolkit;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Learning of tables from data. Rows are drawn from the network of the case, and what is shown is each learned table, cell by cell.
 * The right tables are counts with one more case in each cell; with missing values, the same EM as UnBBayes documents, with every
 * posterior added up by {@link RandomCase}.
 * <ul>
 * <li>{@code FITTER}: {@code ParameterFitter.fit}, the learning of the tools and the Java API; columns in any order;</li>
 * <li>{@code PRIOR}: the same, with the tables of the network as a prior worth a few cases;</li>
 * <li>{@code WINDOW}: {@code runParameterLearning}, the calculation of the learning window.</li>
 * </ul>
 */
final class LearningMethod extends UnBBayesMethod {

	enum Way {
		FITTER, PRIOR, WINDOW
	}

	private final Way way;
	private final boolean hasMissing;
	private final boolean hasCounts;

	LearningMethod(Way way, boolean hasMissing, boolean hasCounts) {
		super("learning-" + way.name().toLowerCase() + (hasMissing ? "-missing" : "") + (hasCounts ? "-counts" : ""));
		this.way = way;
		this.hasMissing = hasMissing;
		this.hasCounts = hasCounts;
	}

	/** The rows of a case, with -1 for a missing value, and how often each stands. */
	private static final class Data {
		int[][] rows;
		int[] counts;
		double weight;
	}

	private Data data(RandomCase of) {
		Random data = new Random(Arrays.deepHashCode(of.tables) * 31L + (hasMissing ? 7 : 0) + (hasCounts ? 11 : 0));
		int n = of.states.length;
		Data ret = new Data();
		int size = data.nextInt(4) == 0 ? 3 + data.nextInt(8) : 20 + data.nextInt(200); // few rows leave columns without cases
		ret.rows = new int[size][n];
		ret.counts = new int[size];
		double missing = 0.02 + 0.25 * data.nextDouble();
		for (int r = 0; r < size; r++) {
			for (int i = 0; i < n; i++) {
				int column = 0;
				int step = of.states[i];
				for (int parent : of.parents[i]) {
					column += step * ret.rows[r][parent];
					step *= of.states[parent];
				}
				double drawn = data.nextDouble();
				int s = 0;
				while (s < of.states[i] - 1 && drawn >= of.tables[i][column + s]) {
					drawn -= of.tables[i][column + s++];
				}
				ret.rows[r][i] = s;
			}
			ret.counts[r] = hasCounts ? data.nextInt(5) : 1;
		}
		for (int r = 0; hasMissing && r < size; r++) {
			for (int i = 0; i < n; i++) {
				if (data.nextDouble() < missing) {
					ret.rows[r][i] = -1;
				}
			}
		}
		ret.weight = way == Way.PRIOR ? data.nextInt(30) / 2.0 : 0;
		return ret;
	}

	/** The pseudo-counts of each cell. */
	private double[][] prior(RandomCase of, double weight) {
		double[][] ret = new double[of.states.length][];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = new double[of.tables[i].length];
			for (int c = 0; c < ret[i].length; c++) {
				ret[i][c] = way == Way.PRIOR && weight > 0 ? weight * of.tables[i][c] : 1;
			}
		}
		return ret;
	}

	private static int cell(RandomCase of, int node, int[] row) {
		int column = 0;
		int step = of.states[node];
		if (row[node] < 0) {
			return -1;
		}
		for (int parent : of.parents[node]) {
			if (row[parent] < 0) {
				return -1;
			}
			column += step * row[parent];
			step *= of.states[parent];
		}
		return column + row[node];
	}

	private static double table(int states, double[] counts, double[] alpha, float[] table) {
		double change = 0;
		for (int start = 0; start < counts.length; start += states) {
			double sum = 0;
			for (int s = 0; s < states; s++) {
				sum += counts[start + s] + alpha[start + s];
			}
			for (int s = 0; s < states; s++) {
				double p = sum > 0 ? (counts[start + s] + alpha[start + s]) / sum : 1.0 / states;
				change = Math.max(change, Math.abs(p - table[start + s]));
				table[start + s] = (float) p;
			}
		}
		return change;
	}

	/** @return the counts that the right tables are made from: the plain ones, or EM's expected ones */
	private double[][] counts(RandomCase of, Data data, double[][] alpha, RandomCase learned) {
		int n = of.states.length;
		double[][] complete = new double[n][];
		for (int i = 0; i < n; i++) {
			complete[i] = new double[of.tables[i].length];
		}
		Map<String, double[]> patterns = new LinkedHashMap<>();
		Map<String, int[]> rowOf = new LinkedHashMap<>();
		for (int r = 0; r < data.rows.length; r++) {
			boolean isIncomplete = false;
			for (int i = 0; i < n; i++) {
				int cell = cell(of, i, data.rows[r]);
				if (cell < 0) {
					isIncomplete = true;
				} else {
					complete[i][cell] += data.counts[r];
				}
			}
			if (isIncomplete) {
				String key = Arrays.toString(data.rows[r]);
				patterns.computeIfAbsent(key, k -> new double[1])[0] += data.counts[r];
				rowOf.put(key, data.rows[r]);
			}
		}
		// EM starts from the complete rows where they say something, and from the starting table elsewhere; the window starts even
		for (int i = 0; i < n; i++) {
			int states = of.states[i];
			float[] start = learned.tables[i];
			float[] before = start.clone();
			table(states, complete[i], alpha[i], start);
			for (int c = 0; !patterns.isEmpty() && c < start.length; c += states) {
				double cases = 0;
				for (int s = 0; s < states; s++) {
					cases += complete[i][c + s];
				}
				if (cases == 0) {
					System.arraycopy(before, c, start, c, states);
				}
			}
		}
		if (patterns.isEmpty()) {
			return complete;
		}
		double[][] expected = null;
		double change = Double.POSITIVE_INFINITY;
		for (int iteration = 0; change > 1e-5 && iteration < 200; iteration++) {
			expected = new double[n][];
			for (int i = 0; i < n; i++) {
				expected[i] = complete[i].clone();
			}
			for (Map.Entry<String, double[]> pattern : patterns.entrySet()) {
				int[] row = rowOf.get(pattern.getKey());
				RandomCase.Evidence[] evidence = new RandomCase.Evidence[n];
				for (int i = 0; i < n; i++) {
					if (row[i] >= 0) {
						double[] numbers = new double[of.states[i]];
						numbers[row[i]] = 1;
						evidence[i] = new RandomCase.Evidence(numbers, false);
					}
				}
				RandomCase.Answer answer = learned.answer(evidence);
				if (answer.total <= 0) {
					continue;
				}
				int[] state = new int[n];
				for (int c = 0; c < answer.joint.length; c++) {
					int rest = c;
					for (int i = 0; i < n; i++) {
						state[i] = rest % of.states[i];
						rest /= of.states[i];
					}
					if (answer.joint[c] == 0) {
						continue;
					}
					for (int i = 0; i < n; i++) {
						if (cell(of, i, row) < 0) {
							expected[i][cell(of, i, state)] += pattern.getValue()[0] * answer.joint[c] / answer.total;
						}
					}
				}
			}
			change = 0;
			for (int i = 0; i < n; i++) {
				change = Math.max(change, table(of.states[i], expected[i], alpha[i], learned.tables[i]));
			}
		}
		return expected;
	}

	@Override
	public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
		RandomCase.Answer ret = new RandomCase.Answer();
		ret.total = 1;
		Data data = data(now);
		double[][] alpha = prior(now, data.weight);
		if (way == Way.PRIOR && data.weight == 0) {
			for (double[] each : alpha) {
				Arrays.fill(each, 1); // a prior worth nothing is no prior: the default, one case in each cell
			}
		}
		RandomCase learned = now.copy();
		if (way == Way.WINDOW) {
			for (int i = 0; i < now.states.length; i++) {
				Arrays.fill(learned.tables[i], 1f / now.states[i]);
			}
		}
		double[][] counts = counts(now, data, alpha, learned);
		ret.probabilities = new double[now.states.length][];
		for (int i = 0; i < now.states.length; i++) {
			float[] table = learned.tables[i].clone();
			table(now.states[i], counts[i], alpha[i], table);
			ret.probabilities[i] = new double[table.length];
			for (int c = 0; c < table.length; c++) {
				ret.probabilities[i][c] = table[c];
			}
		}
		return ret;
	}

	@Override
	public boolean takes(Kind kind) {
		return false;
	}

	@Override
	public boolean has(Situation situation) {
		return situation == Situation.NOTHING;
	}

	@Override
	protected void compile() {
	}

	@Override
	protected void compileAgain() {
	}

	@Override
	public void clear() {
	}

	@Override
	public Shown calculate(long samples) throws Exception {
		Data data = data(of);
		double[][] shown = new double[of.states.length][];
		if (way == Way.WINDOW) {
			List<LearningNode> variables = new ArrayList<>();
			for (int i = 0; i < of.states.length; i++) {
				LearningNode node = new LearningNode("N" + i, i);
				for (int s = 0; s < of.states[i]; s++) {
					node.appendState("s" + s);
				}
				node.getProbabilityFunction().addVariable(node);
				variables.add(node);
			}
			TextModeLearningToolkit toolkit = new TextModeLearningToolkit(null, variables);
			ProbabilisticNetwork net = new ProbabilisticNetwork("learned");
			for (LearningNode node : variables) {
				net.addNode(node);
			}
			toolkit.setLearnedNet(net);
			for (int i = 0; i < of.states.length; i++) {
				for (int parent : of.parents[i]) {
					variables.get(i).addParent(variables.get(parent));
					variables.get(parent).addChild(variables.get(i));
				}
			}
			toolkit.setData(variables, data.rows, hasCounts ? data.counts : null, data.rows.length, hasCounts);
			toolkit.forceParameterLearning();
			for (int i = 0; i < shown.length; i++) {
				shown[i] = read(variables.get(i).getProbabilityFunction(), i, variables);
			}
		} else {
			// the columns in another order than the nodes
			List<Integer> order = new ArrayList<>();
			for (int i = 0; i < of.states.length; i++) {
				order.add(i);
			}
			java.util.Collections.shuffle(order, new Random(data.rows.length));
			String[] columns = new String[order.size()];
			List<String[]> rows = new ArrayList<>();
			for (int c = 0; c < columns.length; c++) {
				columns[c] = "N" + order.get(c);
			}
			for (int[] row : data.rows) {
				String[] line = new String[columns.length];
				for (int c = 0; c < columns.length; c++) {
					line[c] = row[order.get(c)] < 0 ? "?" : "s" + row[order.get(c)];
				}
				rows.add(line);
			}
			ParameterFitter fitter = new ParameterFitter(network);
			if (way == Way.PRIOR && data.weight > 0) {
				fitter.setPrior(network, data.weight);
			}
			fitter.fit(columns, rows, hasCounts ? data.counts : null);
			List<Node> nodes = new ArrayList<>();
			for (int i = 0; i < of.states.length; i++) {
				nodes.add(node(i));
			}
			for (int i = 0; i < shown.length; i++) {
				shown[i] = read(node(i).getProbabilityFunction(), i, nodes);
			}
		}
		return new Shown(shown, null, 0);
	}

	/** The cells in the order of the case: the node's own state fastest, then its parents in their order; found by the variables. */
	private double[] read(PotentialTable table, int number, List<? extends Node> nodes) {
		double[] ret = new double[of.tables[number].length];
		int[] coordinate = new int[of.parents[number].length + 1];
		if (table.getVariablesSize() != coordinate.length || table.tableSize() != ret.length) {
			Arrays.fill(ret, Double.NaN);
			return ret;
		}
		for (int cell = 0; cell < ret.length; cell++) {
			int rest = cell;
			coordinate[table.indexOfVariable(nodes.get(number))] = rest % of.states[number];
			rest /= of.states[number];
			for (int parent : of.parents[number]) {
				coordinate[table.indexOfVariable(nodes.get(parent))] = rest % of.states[parent];
				rest /= of.states[parent];
			}
			ret[cell] = table.getValue(coordinate);
		}
		return ret;
	}
}
