package unbbayes.learning.score;

import unbbayes.learning.PublicApi;
import java.util.Arrays;

/**
 * A table of discrete cases for scoring (issue #829): one column per variable, values are state
 * indexes from 0, and {@link #MISSING} (-1) is a missing value. Rows may carry a weight, e.g. how
 * many times a row repeats.
 * <p>
 * Rows with a missing value are left out once, when the data is built (complete-case analysis, as
 * pgmpy by default; {@link #getDroppedRowCount()} says how many). Every family is then counted on
 * the same rows, so the scores a search compares rest on the same data. Counting each family on
 * its own available rows would not: a parent that is often missing would shrink its family's rows
 * and raise its score whatever the dependence.
 * <p>
 * When no row is dropped the arrays are not copied; do not change them while the data is in use.
 * <p>
 * Public API of the Learning module (issue #1720, {@link unbbayes.learning.PublicApi}).
 */
@PublicApi
public class DiscreteData {

	/** The value of a missing cell. */
	public static final int MISSING = -1;

	private final String[] names;
	private final int[] arities;
	private final int[][] rows;
	private final double[] weights;
	private final int dropped;

	/**
	 * @param names the variables' names, one per column.
	 * @param arities each variable's number of states.
	 * @param rows the cases; {@code rows[r][c]} is the state of variable {@code c} in case {@code r},
	 *        or {@link #MISSING}. Rows with a missing value are left out.
	 * @param weights each row's weight, or null for one each.
	 * @throws IllegalArgumentException if the sizes do not agree, a variable has no state, a value is
	 *         below {@link #MISSING} or not below its variable's arity, or a weight is negative.
	 */
	public DiscreteData(String[] names, int[] arities, int[][] rows, double[] weights) {
		if (names.length != arities.length) {
			throw new IllegalArgumentException(names.length + " names but " + arities.length + " arities");
		}
		if (weights != null && weights.length != rows.length) {
			throw new IllegalArgumentException(rows.length + " rows but " + weights.length + " weights");
		}
		for (int c = 0; c < arities.length; c++) {
			if (arities[c] < 1) {
				throw new IllegalArgumentException(names[c] + " has no state");
			}
		}
		boolean[] complete = new boolean[rows.length];
		int dropped = 0;
		for (int r = 0; r < rows.length; r++) {
			if (rows[r].length < names.length) {
				throw new IllegalArgumentException("row " + r + " has " + rows[r].length + " values, not " + names.length);
			}
			for (int c = 0; c < names.length; c++) {
				if (rows[r][c] >= arities[c] || rows[r][c] < MISSING) {
					throw new IllegalArgumentException("row " + r + ": " + names[c] + " has " + arities[c]
							+ " states, not state " + rows[r][c] + " (" + MISSING + " is a missing value)");
				}
			}
			complete[r] = true;
			for (int c = 0; c < names.length; c++) {
				if (rows[r][c] == MISSING) {
					complete[r] = false;
					dropped++;
					break;
				}
			}
			if (weights != null && !(weights[r] >= 0)) {
				throw new IllegalArgumentException("row " + r + " has weight " + weights[r]);
			}
		}
		this.names = names;
		this.arities = arities;
		this.dropped = dropped;
		if (dropped == 0) {
			this.rows = rows;
			this.weights = weights;
		} else {
			int[][] kept = new int[rows.length - dropped][];
			double[] keptWeights = weights == null ? null : new double[kept.length];
			int k = 0;
			for (int r = 0; r < rows.length; r++) {
				if (complete[r]) {
					if (keptWeights != null) {
						keptWeights[k] = weights[r];
					}
					kept[k++] = rows[r];
				}
			}
			this.rows = kept;
			this.weights = keptWeights;
		}
	}

	/**
	 * Data with one weight per row given as repetition counts, as UnBBayes' compacted data sets.
	 *
	 * @param names the variables' names.
	 * @param arities each variable's number of states.
	 * @param rows the cases.
	 * @param counts how many times each row repeats, or null for once.
	 * @return the data.
	 */
	public static DiscreteData withCounts(String[] names, int[] arities, int[][] rows, int[] counts) {
		double[] weights = null;
		if (counts != null) {
			weights = new double[counts.length];
			for (int i = 0; i < counts.length; i++) {
				weights[i] = counts[i];
			}
		}
		return new DiscreteData(names, arities, rows, weights);
	}

	/** @return the number of variables (columns). */
	public int getVariableCount() {
		return names.length;
	}

	/**
	 * @param variable a column.
	 * @return its variable's name.
	 */
	public String getName(int variable) {
		return names[variable];
	}

	/**
	 * @param variable a column.
	 * @return its variable's number of states.
	 */
	public int getArity(int variable) {
		return arities[variable];
	}

	/** @return the number of rows used: the complete ones. */
	public int getRowCount() {
		return rows.length;
	}

	/**
	 * The rows used, so that other statistics on the same data (a conditional-independence test,
	 * #888) count the same cases as the scores. Not a copy: do not change it.
	 *
	 * @return the complete rows, in order; none holds {@link #MISSING}.
	 */
	public int[][] getRows() {
		return rows;
	}

	/**
	 * Not a copy: do not change it.
	 *
	 * @return the weight of each row of {@link #getRows()}, or null if every row weighs one.
	 */
	public double[] getWeights() {
		return weights;
	}

	/** @return how many rows were left out because they had a missing value. */
	public int getDroppedRowCount() {
		return dropped;
	}

	/**
	 * @param name a variable's name.
	 * @return its column, or -1.
	 */
	public int indexOf(String name) {
		return Arrays.asList(names).indexOf(name);
	}

	/**
	 * Counts a family. Parent configurations are numbered with the first parent varying slowest.
	 *
	 * @param child the child's column.
	 * @param parents the parents' columns.
	 * @return {@code counts[j][k]}: the weight of the rows with parent configuration {@code j} and
	 *         child state {@code k}, over the complete rows.
	 * @throws IllegalArgumentException if the parents have more than {@link Integer#MAX_VALUE}
	 *         configurations.
	 */
	public double[][] counts(int child, int[] parents) {
		long q = 1;
		for (int parent : parents) {
			q *= arities[parent];
			if (q > Integer.MAX_VALUE) {
				throw new IllegalArgumentException("too many parent configurations for " + names[child]);
			}
		}
		double[][] counts = new double[(int) q][arities[child]];
		for (int r = 0; r < rows.length; r++) {
			int[] row = rows[r];
			int j = 0;
			for (int parent : parents) {
				j = j * arities[parent] + row[parent];
			}
			counts[j][row[child]] += weights == null ? 1 : weights[r];
		}
		return counts;
	}
}
