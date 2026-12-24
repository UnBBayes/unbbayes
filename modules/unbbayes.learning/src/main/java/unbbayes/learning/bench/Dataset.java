package unbbayes.learning.bench;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.prs.bn.LearningNode;

/**
 * A complete (no missing values) discrete data set: one column per variable, one row per case,
 * each cell the index of a state. The variables and their states are fixed up front, so a state
 * that never occurs in a small sample still exists (as in the network the data came from).
 * <p>
 * Data sets are written as comma-separated files with a header of variable names and the state
 * names in the cells, which is what the pgmpy and bnlearn baseline scripts read (issue #828).
 */
public class Dataset {

	private final String[] names;
	private final String[][] states;
	private final int[][] rows;
	/** How many cases each row stands for; null when each is one. */
	private final int[] counts;

	/**
	 * @param names  variable names, one per column.
	 * @param states the states of each variable, in the same order as {@code names}.
	 * @param rows   the cases; {@code rows[r][c]} is a state index of variable {@code c}.
	 */
	public Dataset(String[] names, String[][] states, int[][] rows) {
		this(names, states, rows, null);
	}

	/**
	 * Data with counts (#3131), which take no more memory than their rows. Only a learner that reads
	 * {@link #getCounts()} can learn from them, as {@link UnBBayesLearner} does.
	 *
	 * @param counts how many cases each row stands for, 0 or more; null when each is one.
	 * @see #Dataset(String[], String[][], int[][])
	 */
	public Dataset(String[] names, String[][] states, int[][] rows, int[] counts) {
		if (counts != null && counts.length != rows.length) {
			throw new IllegalArgumentException(counts.length + " counts but " + rows.length + " rows");
		}
		if (names.length != states.length) {
			throw new IllegalArgumentException(names.length + " names but " + states.length + " state lists");
		}
		for (int[] row : rows) {
			if (row.length != names.length) {
				throw new IllegalArgumentException("a row has " + row.length + " cells, expected " + names.length);
			}
			for (int c = 0; c < row.length; c++) {
				if (row[c] < 0 || row[c] >= states[c].length) {
					throw new IllegalArgumentException(names[c] + " has no state " + row[c]);
				}
			}
		}
		this.names = names.clone();
		this.states = states.clone();
		this.rows = rows;
		this.counts = counts;
	}

	/** @return how many cases each row stands for, not a copy; null when each is one (#3131). */
	public int[] getCounts() {
		return counts;
	}

	/** @return the number of cases: the sum of the counts, or the number of rows (#3131). */
	public long getCaseCount() {
		if (counts == null) {
			return rows.length;
		}
		long sum = 0;
		for (int count : counts) {
			sum += count;
		}
		return sum;
	}

	/** @return the number of variables (columns). */
	public int getVariableCount() {
		return names.length;
	}

	/** @return the number of rows; with counts, {@link #getCaseCount()} is the number of cases. */
	public int size() {
		return rows.length;
	}

	/** @return the name of variable {@code i}. */
	public String getName(int i) {
		return names[i];
	}

	/** @return a copy of the variable names. */
	public String[] getNames() {
		return names.clone();
	}

	/** @return the states of variable {@code i}. */
	public String[] getStates(int i) {
		return states[i].clone();
	}

	/** @return the number of states of variable {@code i}. */
	public int getArity(int i) {
		return states[i].length;
	}

	/** @return the column of the variable with this name, or -1. */
	public int indexOf(String name) {
		for (int i = 0; i < names.length; i++) {
			if (names[i].equals(name)) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * @return the cases, not a copy: {@code getRows()[r][c]} is the state index of variable
	 *         {@code c} in case {@code r}. Callers must not change it.
	 */
	public int[][] getRows() {
		return rows;
	}

	/**
	 * Makes a data set from the Learning plug-in's data, as read by
	 * {@code TextModeConstructionController}: its variable list, its matrix and its row repetitions
	 * (issue #833). Variables that do not take part ({@code getParticipa()} false) and the repetition
	 * column are left out; a compacted row is repeated as many times as it says.
	 *
	 * @param variables   the variables; {@code getPos()} is each one's column in {@code matrix}.
	 * @param matrix      the state indexes, one row per (distinct) case.
	 * @param repetitions how many times each row occurs, used only if {@code compacted}; may be null.
	 * @param compacted   whether the rows carry a repetition count.
	 * @throws IllegalArgumentException if a value is missing (state index -1): this data set holds
	 *                                  complete data only.
	 */
	public static Dataset fromLearningData(List<LearningNode> variables, int[][] matrix, int[] repetitions,
			boolean compacted) {
		List<LearningNode> used = new ArrayList<LearningNode>();
		for (LearningNode node : variables) {
			if (node.getParticipa() && !node.getRep()) {
				used.add(node);
			}
		}
		String[] names = new String[used.size()];
		String[][] states = new String[used.size()][];
		for (int c = 0; c < names.length; c++) {
			LearningNode node = used.get(c);
			names[c] = node.getName();
			states[c] = new String[node.getStatesSize()];
			for (int s = 0; s < states[c].length; s++) {
				states[c][s] = node.getStateAt(s);
			}
		}
		List<int[]> rows = new ArrayList<int[]>();
		for (int r = 0; r < matrix.length; r++) {
			int[] row = new int[names.length];
			for (int c = 0; c < names.length; c++) {
				row[c] = matrix[r][used.get(c).getPos()];
				if (row[c] < 0) {
					throw new IllegalArgumentException("case " + (r + 1) + " has no value for " + names[c]
							+ "; only complete data are supported here");
				}
			}
			int times = compacted && repetitions != null ? repetitions[r] : 1;
			for (int t = 0; t < times; t++) {
				rows.add(row);
			}
		}
		return new Dataset(names, states, rows.toArray(new int[rows.size()][]));
	}

	/** @return a data set with the first {@code n} cases of this one (sharing the rows). */
	public Dataset head(int n) {
		if (n > rows.length) {
			throw new IllegalArgumentException("asked for " + n + " cases of " + rows.length);
		}
		return new Dataset(names, states, Arrays.copyOf(rows, n));
	}

	/**
	 * Writes the data set as CSV: a header of variable names, then one line of state names per case.
	 *
	 * @param file the file to write (its folder must exist).
	 */
	public void writeCsv(File file) throws IOException {
		int[] order = new int[names.length];
		for (int c = 0; c < order.length; c++) {
			order[c] = c;
		}
		writeCsv(file, order);
	}

	/**
	 * Writes the data set as CSV with the columns in another order. The benchmark writes columns
	 * in a seeded random order, so that no external learner gains from the order of the network
	 * file (which is often a topological order).
	 * 
	 * @param file  the file to write (its folder must exist).
	 * @param order the variable written in each column: a permutation of the column indexes.
	 */
	public void writeCsv(File file, int[] order) throws IOException {
		if (order.length != names.length) {
			throw new IllegalArgumentException("order has " + order.length + " columns, expected " + names.length);
		}
		try (Writer out = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
			for (int c = 0; c < order.length; c++) {
				out.write(c > 0 ? "," + names[order[c]] : names[order[c]]);
			}
			out.write('\n');
			StringBuilder line = new StringBuilder();
			for (int[] row : rows) {
				line.setLength(0);
				for (int c = 0; c < order.length; c++) {
					if (c > 0) {
						line.append(',');
					}
					line.append(states[order[c]][row[order[c]]]);
				}
				line.append('\n');
				out.write(line.toString());
			}
		}
	}

	/**
	 * Reads a CSV file written by {@link #writeCsv(File)}. The variables and states come from
	 * {@code template}, so the columns may be in any order; the result uses the template's order.
	 *
	 * @throws IOException if a column or a state is unknown to the template.
	 */
	public static Dataset readCsv(File file, Dataset template) throws IOException {
		List<int[]> cases = new ArrayList<int[]>();
		try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
			String header = in.readLine();
			if (header == null) {
				throw new IOException(file + " is empty");
			}
			String[] columns = header.trim().split(",");
			int[] target = new int[columns.length];
			for (int c = 0; c < columns.length; c++) {
				target[c] = template.indexOf(columns[c].trim());
				if (target[c] < 0) {
					throw new IOException(file + ": unknown column " + columns[c]);
				}
			}
			String line;
			while ((line = in.readLine()) != null) {
				if (line.trim().isEmpty()) {
					continue;
				}
				String[] cells = line.trim().split(",");
				int[] row = new int[template.getVariableCount()];
				for (int c = 0; c < columns.length; c++) {
					int v = target[c];
					row[v] = Arrays.asList(template.states[v]).indexOf(cells[c].trim());
					if (row[v] < 0) {
						throw new IOException(file + ": " + template.names[v] + " has no state " + cells[c]);
					}
				}
				cases.add(row);
			}
		}
		return new Dataset(template.names, template.states, cases.toArray(new int[cases.size()][]));
	}
}
