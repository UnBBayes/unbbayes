package unbbayes.learning.constraint;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.learning.score.DiscreteData;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Conditional-independence tests for discrete data based on contingency tables: the likelihood-ratio
 * G-squared test and Pearson's chi-squared test.
 * <p>
 * For {@code test(x, y, z)} the rows are split into strata, one per joint value of {@code z} that
 * occurs in the data. In each stratum the statistic compares the observed counts of (x, y) with
 * the counts expected under independence:
 * <ul>
 * <li>G-squared: {@code 2 * sum n_xy ln(n_xy n / (n_x n_y))}</li>
 * <li>chi-squared: {@code sum (n_xy - e_xy)^2 / e_xy}, with {@code e_xy = n_x n_y / n}</li>
 * </ul>
 * Both are summed over the strata and compared with a chi-squared distribution. The degrees of
 * freedom are adjusted for empty cells, as in Tetrad and bnlearn's adjusted tests: each stratum
 * contributes {@code (r_x - 1)(r_y - 1)}, where {@code r_x} and {@code r_y} count only the values of
 * x and y seen in that stratum, and strata that never occur contribute nothing. Without this, sparse
 * tables (large conditioning sets) have far too many degrees of freedom and every test looks like
 * independence.
 * <p>
 * Missing values ({@code -1}, as in {@link unbbayes.learning.LearningToolkit}) are handled by
 * test-wise deletion: a row is skipped only by tests that involve its missing column. Rows can
 * carry weights (repetition counts, as in compacted learning data).
 */
public class ContingencyTest implements ConditionalIndependenceTest {

	/** The test statistic. */
	public enum Statistic {
		/** The likelihood-ratio statistic, 2 N times the conditional mutual information (nats). */
		G_SQUARED,
		/** Pearson's chi-squared statistic. */
		CHI_SQUARED
	}

	/** The value that marks a missing cell. */
	public static final int MISSING = -1;

	private final int[][] data;
	private final int[] arities;
	private final double[] weights;
	private final Statistic statistic;
	private long testCount;

	/**
	 * @param data the rows; {@code data[row][variable]} is a state index in
	 *        {@code [0, arities[variable])}, or {@link #MISSING}
	 * @param arities the number of states of each variable (column)
	 * @param weights how many times each row occurs, or null for 1 each
	 * @param statistic G-squared or chi-squared
	 * @throws IllegalArgumentException if a value is out of range or the sizes disagree
	 */
	public ContingencyTest(int[][] data, int[] arities, int[] weights, Statistic statistic) {
		this(data, arities, toDoubles(weights), statistic);
	}

	/**
	 * Builds a test on the same rows as the scores of a {@link DiscreteData} (#888), so that a
	 * learner that tests and scores (MMHC) uses one data table. The data has already left out the
	 * rows with a missing value (complete-case analysis), so every test here counts the same rows
	 * as every score: there is nothing left for test-wise deletion to skip. Variable {@code i} of
	 * the test is column {@code i} of the data.
	 *
	 * @param data the data, with its row weights
	 * @param statistic G-squared or chi-squared
	 * @return the test
	 * @throws IllegalArgumentException if data or statistic is null
	 */
	public static ContingencyTest fromData(DiscreteData data, Statistic statistic) {
		if (data == null) {
			throw new IllegalArgumentException("data is required");
		}
		int[] arities = new int[data.getVariableCount()];
		for (int v = 0; v < arities.length; v++) {
			arities[v] = data.getArity(v);
		}
		return new ContingencyTest(data.getRows(), arities, data.getWeights(), statistic);
	}

	private static double[] toDoubles(int[] counts) {
		if (counts == null) {
			return null;
		}
		double[] ret = new double[counts.length];
		for (int i = 0; i < counts.length; i++) {
			ret[i] = counts[i];
		}
		return ret;
	}

	private ContingencyTest(int[][] data, int[] arities, double[] weights, Statistic statistic) {
		if (data == null || arities == null || statistic == null) {
			throw new IllegalArgumentException("data, arities and statistic are required");
		}
		if (weights != null && weights.length < data.length) {
			throw new IllegalArgumentException(
					"weights has " + weights.length + " entries for " + data.length + " rows");
		}
		for (int v = 0; v < arities.length; v++) {
			if (arities[v] < 1) {
				throw new IllegalArgumentException("variable " + v + " has no states");
			}
		}
		for (int r = 0; r < data.length; r++) {
			if (data[r].length < arities.length) {
				throw new IllegalArgumentException("row " + r + " has " + data[r].length
						+ " columns, expected " + arities.length);
			}
			for (int v = 0; v < arities.length; v++) {
				int value = data[r][v];
				if (value != MISSING && (value < 0 || value >= arities[v])) {
					throw new IllegalArgumentException(
							"row " + r + ", variable " + v + ": state " + value + " out of range");
				}
			}
		}
		this.data = data;
		this.arities = arities.clone();
		this.weights = weights;
		this.statistic = statistic;
	}

	/**
	 * Builds a test from learning variables, the way the learning toolkits store data: each node's
	 * column is {@link LearningNode#getPos()} and its arity is its number of states.
	 *
	 * @param variables the variables, in the order the learner will index them
	 * @param data the rows, indexed by column position
	 * @param weights repetition counts, or null
	 * @param statistic G-squared or chi-squared
	 * @return a test whose variable {@code i} is {@code variables.get(i)}
	 */
	public static ContingencyTest fromNodes(List<? extends Node> variables, int[][] data,
			int[] weights, Statistic statistic) {
		int[] arities = new int[variables.size()];
		int[] columns = new int[variables.size()];
		for (int i = 0; i < variables.size(); i++) {
			Node node = variables.get(i);
			arities[i] = node.getStatesSize();
			columns[i] = node instanceof LearningNode ? ((LearningNode) node).getPos() : i;
		}
		int[][] projected = new int[data.length][];
		for (int r = 0; r < data.length; r++) {
			projected[r] = new int[columns.length];
			for (int i = 0; i < columns.length; i++) {
				projected[r][i] = data[r][columns[i]];
			}
		}
		return new ContingencyTest(projected, arities, weights, statistic);
	}

	@Override
	public int getVariableCount() {
		return arities.length;
	}

	@Override
	public long getTestCount() {
		return testCount;
	}

	/** @return the statistic this test computes */
	public Statistic getStatistic() {
		return statistic;
	}

	@Override
	public IndependenceTestResult test(int x, int y, int[] z) {
		if (x == y) {
			throw new IllegalArgumentException("x and y must differ: " + x);
		}
		for (int v : z) {
			if (v == x || v == y) {
				throw new IllegalArgumentException("the conditioning set contains x or y: " + v);
			}
		}
		testCount++;
		int rx = arities[x];
		int ry = arities[y];
		Map<Object, double[]> strata = count(x, y, z, rx, ry);

		double total = 0;
		double stat = 0;
		int df = 0;
		for (double[] cells : strata.values()) {
			double[] rowSums = new double[rx];
			double[] columnSums = new double[ry];
			double n = 0;
			for (int i = 0; i < rx; i++) {
				for (int j = 0; j < ry; j++) {
					double c = cells[i * ry + j];
					rowSums[i] += c;
					columnSums[j] += c;
					n += c;
				}
			}
			total += n;
			int nonEmptyRows = 0;
			int nonEmptyColumns = 0;
			for (double s : rowSums) {
				nonEmptyRows += s > 0 ? 1 : 0;
			}
			for (double s : columnSums) {
				nonEmptyColumns += s > 0 ? 1 : 0;
			}
			if (nonEmptyRows < 2 || nonEmptyColumns < 2) {
				continue; // this stratum carries no information on the dependence
			}
			df += (nonEmptyRows - 1) * (nonEmptyColumns - 1);
			for (int i = 0; i < rx; i++) {
				for (int j = 0; j < ry; j++) {
					double expected = rowSums[i] * columnSums[j] / n;
					if (expected <= 0) {
						continue;
					}
					double observed = cells[i * ry + j];
					if (statistic == Statistic.G_SQUARED) {
						if (observed > 0) {
							stat += 2 * observed * Math.log(observed / expected);
						}
					} else {
						double diff = observed - expected;
						stat += diff * diff / expected;
					}
				}
			}
		}
		if (df == 0) {
			// no evidence: unconditionally, a constant variable is independent of anything;
			// conditionally, z determines x or y, and we cannot accept independence
			boolean unconditional = z.length == 0;
			return new IndependenceTestResult(0, 0, unconditional ? 1 : 0, total, unconditional);
		}
		stat = Math.max(0, stat); // rounding can give a tiny negative G-squared
		return new IndependenceTestResult(stat, df, ChiSquaredDistribution.survival(stat, df), total,
				true);
	}

	/** Counts (x, y) in each stratum of z that occurs, skipping rows with a missing tested cell. */
	private Map<Object, double[]> count(int x, int y, int[] z, int rx, int ry) {
		boolean fitsInLong = true;
		long radix = 1;
		for (int v : z) {
			if (radix > Long.MAX_VALUE / arities[v]) {
				fitsInLong = false;
				break;
			}
			radix *= arities[v];
		}
		if (denseStrata && fitsInLong && radix <= Math.max(DENSE_STRATA_MIN, data.length)) {
			return countDense(x, y, z, rx, ry, (int) radix);
		}
		Map<Object, double[]> strata = new HashMap<Object, double[]>();
		rows: for (int r = 0; r < data.length; r++) {
			int[] row = data[r];
			int vx = row[x];
			int vy = row[y];
			if (vx == MISSING || vy == MISSING) {
				continue;
			}
			long key = 0;
			for (int v : z) {
				int value = row[v];
				if (value == MISSING) {
					continue rows;
				}
				key = key * arities[v] + value;
			}
			Object stratum;
			if (fitsInLong) {
				stratum = Long.valueOf(key);
			} else {
				int[] values = new int[z.length];
				for (int i = 0; i < z.length; i++) {
					values[i] = row[z[i]];
				}
				stratum = Arrays.toString(values);
			}
			double[] cells = strata.get(stratum);
			if (cells == null) {
				cells = new double[rx * ry];
				strata.put(stratum, cells);
			}
			cells[vx * ry + vy] += weights == null ? 1 : weights[r];
		}
		return strata;
	}

	/** Up to this many strata (or one per row, if more), {@link #count} counts in an array (#2694). */
	private static final int DENSE_STRATA_MIN = 4096;

	/** Whether {@link #count} may count in an array; tests turn it off to compare both ways (#2694). */
	boolean denseStrata = true;

	/** The data by column, made on the first array count (#2694); see {@link #columns()}. */
	private int[][] columns;

	/**
	 * The data by column: {@code columns()[v][r] == data[r][v]}. A test reads two or three columns of every row, and
	 * reading them from their own arrays, in order, is much faster than visiting one row array after another.
	 */
	private int[][] columns() {
		if (columns == null) {
			int[][] byColumn = new int[arities.length][data.length];
			for (int r = 0; r < data.length; r++) {
				int[] row = data[r];
				for (int v = 0; v < arities.length; v++) {
					byColumn[v][r] = row[v];
				}
			}
			columns = byColumn;
		}
		return columns;
	}

	/**
	 * {@link #count} when every stratum key fits in an array of {@code radix} entries (#2694): no boxed key and no map
	 * lookup per row, and the rows read by column, which were most of PCStableTest's time. The map it returns has the same keys, values and
	 * insertion order (each stratum's first row) as {@link #count}'s own, so it iterates in the same order and the
	 * statistic sums the same numbers in the same order.
	 */
	private Map<Object, double[]> countDense(int x, int y, int[] z, int rx, int ry, int radix) {
		double[][] dense = new double[radix][];
		int[] firstSeen = new int[Math.min(radix, data.length)];
		int seen = 0;
		int[][] columns = columns();
		int[] xs = columns[x];
		int[] ys = columns[y];
		int[][] zs = new int[z.length][];
		int[] zArities = new int[z.length];
		for (int i = 0; i < z.length; i++) {
			zs[i] = columns[z[i]];
			zArities[i] = arities[z[i]];
		}
		rows: for (int r = 0; r < data.length; r++) {
			int vx = xs[r];
			int vy = ys[r];
			if (vx == MISSING || vy == MISSING) {
				continue;
			}
			int key = 0;
			for (int i = 0; i < zs.length; i++) {
				int value = zs[i][r];
				if (value == MISSING) {
					continue rows;
				}
				key = key * zArities[i] + value;
			}
			double[] cells = dense[key];
			if (cells == null) {
				cells = new double[rx * ry];
				dense[key] = cells;
				firstSeen[seen++] = key;
			}
			cells[vx * ry + vy] += weights == null ? 1 : weights[r];
		}
		Map<Object, double[]> strata = new HashMap<Object, double[]>();
		for (int i = 0; i < seen; i++) {
			strata.put(Long.valueOf(firstSeen[i]), dense[firstSeen[i]]);
		}
		return strata;
	}
}
