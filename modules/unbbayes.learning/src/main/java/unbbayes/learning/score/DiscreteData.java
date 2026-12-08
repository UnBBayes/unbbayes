package unbbayes.learning.score;

import java.util.Arrays;

/**
 * A table of discrete cases for scoring (issue #829): one column per variable, values are state
 * indexes from 0, and a negative value is missing. Rows may carry a weight, e.g. how many times a
 * row repeats.
 * <p>
 * {@link #counts(int, int[])} counts the rows that have every value of the family, so a row with a
 * missing value still counts for families that do not use that variable (available-case
 * analysis). The arrays are not copied; do not change them while the data is in use.
 */
public class DiscreteData {

	private final String[] names;
	private final int[] arities;
	private final int[][] rows;
	private final double[] weights;

	/**
	 * @param names the variables' names, one per column.
	 * @param arities each variable's number of states.
	 * @param rows the cases; {@code rows[r][c]} is the state of variable {@code c} in case {@code r},
	 *        or negative if missing.
	 * @param weights each row's weight, or null for one each.
	 * @throws IllegalArgumentException if the sizes do not agree, a variable has no state, a value is
	 *         not below its variable's arity, or a weight is negative.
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
		for (int r = 0; r < rows.length; r++) {
			if (rows[r].length < names.length) {
				throw new IllegalArgumentException("row " + r + " has " + rows[r].length + " values, not " + names.length);
			}
			for (int c = 0; c < names.length; c++) {
				if (rows[r][c] >= arities[c]) {
					throw new IllegalArgumentException("row " + r + ": " + names[c] + " has " + arities[c]
							+ " states, not state " + rows[r][c]);
				}
			}
			if (weights != null && !(weights[r] >= 0)) {
				throw new IllegalArgumentException("row " + r + " has weight " + weights[r]);
			}
		}
		this.names = names;
		this.arities = arities;
		this.rows = rows;
		this.weights = weights;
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

	/** @return the number of rows. */
	public int getRowCount() {
		return rows.length;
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
	 *         child state {@code k}, over the rows where no value of the family is missing.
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
		rows: for (int r = 0; r < rows.length; r++) {
			int[] row = rows[r];
			int state = row[child];
			if (state < 0) {
				continue;
			}
			int j = 0;
			for (int parent : parents) {
				int value = row[parent];
				if (value < 0) {
					continue rows;
				}
				j = j * arities[parent] + value;
			}
			counts[j][state] += weights == null ? 1 : weights[r];
		}
		return counts;
	}
}
