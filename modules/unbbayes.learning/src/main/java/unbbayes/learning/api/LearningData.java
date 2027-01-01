package unbbayes.learning.api;

import java.security.NoSuchAlgorithmException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.math.BigInteger;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import unbbayes.actions.DataTable;

/**
 * The data to learn from: one row per case, or per group of equal cases with their count. It can't change.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearningData {

	private static final Set<String> COUNT_NAMES = Collections.unmodifiableSet(new LinkedHashSet<String>(
			Arrays.asList("count", "freq", "frequency")));

	private final List<String> names;
	private final List<String> namesInFile;
	private final List<List<String>> states;
	/** The position of each value's state; -1 for a gap. */
	private final int[][] rows;
	/** How often each row occurs; null when no column says so. */
	private final int[] counts;
	private final int[] missing;
	/** The column of each name, so that looking one up doesn't take longer with more columns. */
	private final Map<String, Integer> columnOf = new HashMap<String, Integer>();
	private final boolean fromFile;
	private final LearningDataReader reader;
	private final char separator;

	LearningData(List<String> names, List<String> namesInFile, List<List<String>> states, int[][] rows, int[] counts,
			boolean fromFile, LearningDataReader reader, char separator) {
		this.names = Collections.unmodifiableList(new ArrayList<String>(names));
		this.namesInFile = Collections.unmodifiableList(new ArrayList<String>(namesInFile));
		List<List<String>> copy = new ArrayList<List<String>>();
		for (List<String> some : states) {
			copy.add(Collections.unmodifiableList(new ArrayList<String>(some)));
		}
		this.states = Collections.unmodifiableList(copy);
		this.rows = rows;
		this.counts = counts;
		this.fromFile = fromFile;
		this.reader = reader;
		this.separator = separator;
		for (int c = 0; c < this.names.size(); c++) {
			columnOf.putIfAbsent(this.names.get(c), c);
		}
		missing = new int[names.size()];
		for (int[] row : rows) {
			for (int c = 0; c < row.length; c++) {
				missing[c] += row[c] < 0 ? 1 : 0;
			}
		}
	}

	/**
	 * Reads a file with the names in its first row. A comma in that row means that commas separate the values, else a
	 * semicolon that semicolons do, otherwise blanks and tabs do. {@code ?} and an empty cell are missing values. No column is taken as the count of the rows;
	 * see {@link #getSuggestedCountColumn()}.
	 *
	 * @throws LearningDataException if the file isn't such a table; it names the line
	 * @throws IOException           if the file can't be read
	 */
	public static LearningData read(File file) throws IOException {
		return from(file).read();
	}

	/** @return the choices for reading a file; {@link LearningDataReader#read()} then reads it */
	public static LearningDataReader from(File file) {
		return new LearningDataReader(file);
	}

	/**
	 * @param table    the rows, with null for a missing value
	 * @param fromFile whether the rows came from a person's file. A network learned from them then has a note that says so,
	 *                 and the Assistant asks before an online model sees it. When you don't know, pass {@code true}
	 */
	public static LearningData of(DataTable table, boolean fromFile) {
		List<List<String>> states = new ArrayList<List<String>>();
		for (int c = 0; c < table.getColumns().size(); c++) {
			states.add(table.getStates(c));
		}
		int[][] rows = new int[table.size()][states.size()];
		for (int r = 0; r < rows.length; r++) {
			String[] row = table.getRows().get(r);
			for (int c = 0; c < row.length; c++) {
				rows[r][c] = row[c] == null ? -1 : states.get(c).indexOf(row[c]);
			}
		}
		return new LearningData(table.getColumns(), table.getColumns(), states, rows, null, fromFile, null, '\0');
	}

	/** @return the names of the variables, without the count column, in the order of the columns */
	public List<String> getNames() {
		return names;
	}

	/**
	 * @return the names as the file writes them, in the same order. {@link #getNames()} has {@code _} for the blanks,
	 *         commas and quotes in them
	 */
	public List<String> getNamesInFile() {
		return namesInFile;
	}

	/**
	 * @return the states of a variable, in the order they first occur. Two spellings that differ only in upper and lower
	 *         case are one state in a file
	 * @throws IllegalArgumentException if there is no such variable
	 */
	public List<String> getStates(String name) {
		return states.get(indexOf(name));
	}

	/** @return how many rows there are; with counts, a row that occurs three times is one row */
	public int getRowCount() {
		return rows.length;
	}

	/** @return how many cases the rows stand for: the sum of the counts, or the number of rows */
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

	/** @return how often a row occurs */
	public int getCount(int row) {
		return counts == null ? 1 : counts[row];
	}

	/** @return whether a column says how often each row occurs */
	public boolean hasCounts() {
		return counts != null;
	}

	/**
	 * @return the value of a variable in a row; empty if it is missing
	 * @throws IllegalArgumentException if there is no such variable
	 */
	public Optional<String> getValue(int row, String name) {
		int column = indexOf(name);
		int state = rows[row][column];
		return state < 0 ? Optional.<String>empty() : Optional.of(states.get(column).get(state));
	}

	/** @return how many cases have each of the {@link #getStates(String) states} of a variable; a missing value counts for none */
	public long[] getStateCounts(String name) {
		int column = indexOf(name);
		long[] cases = new long[states.get(column).size()];
		for (int r = 0; r < rows.length; r++) {
			int state = rows[r][column];
			if (state >= 0) {
				cases[state] += getCount(r);
			}
		}
		return cases;
	}

	/**
	 * @return in how many rows a variable's value is missing
	 * @throws IllegalArgumentException if there is no such variable
	 */
	public int getMissingCount(String name) {
		return missing[indexOf(name)];
	}

	/** @return whether the data came from a person's file */
	public boolean isFromFile() {
		return fromFile;
	}

	/** @return how the file was read, for example its count column; empty if a program gave the rows */
	public Optional<LearningDataReader> getReader() {
		return Optional.ofNullable(reader);
	}

	/** @return what separated the values, with a blank for blanks and tabs; empty if a program gave the rows */
	public Optional<Character> getSeparator() {
		return reader == null ? Optional.<Character>empty() : Optional.of(separator);
	}

	/**
	 * @return the last column, if it looks like the count of the rows and wasn't read as one: it has only whole numbers
	 *         and is named {@code count}, {@code freq} or {@code frequency}
	 */
	public Optional<String> getSuggestedCountColumn() {
		int last = names.size() - 1;
		if (counts != null || last < 0 || missing[last] > 0 || states.get(last).isEmpty()
				|| !COUNT_NAMES.contains(names.get(last).toLowerCase(Locale.ROOT))) {
			return Optional.empty();
		}
		for (String state : states.get(last)) {
			if (LearningDataReader.countOf(state) < 0) {
				return Optional.empty();
			}
		}
		return Optional.of(names.get(last));
	}

	/**
	 * The SHA-256 of the rows as they were read: the column names, then the values and the count of each row. The separator
	 * of the file doesn't change it; another order of the rows does, because the resamples depend on the order.
	 *
	 * @return 64 hexadecimal digits
	 */
	public String getFingerprint() {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e); // every Java has SHA-256
		}
		digest.update((names.size() + ";" + rows.length + ";").getBytes(StandardCharsets.UTF_8));
		for (String name : names) {
			add(digest, name);
		}
		for (int row = 0; row < rows.length; row++) {
			for (String name : names) {
				add(digest, getValue(row, name).orElse(null));
			}
			add(digest, String.valueOf(getCount(row)));
		}
		return String.format("%064x", new BigInteger(1, digest.digest()));
	}

	/** Adds a text with its length before it, so that no two lists of texts give the same bytes; null is a missing value. */
	private static void add(MessageDigest digest, String text) {
		if (text == null) {
			digest.update((byte) '?');
			return;
		}
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		digest.update((bytes.length + ":").getBytes(StandardCharsets.UTF_8));
		digest.update(bytes);
	}

	int indexOf(String name) {
		Integer index = columnOf.get(name);
		if (index == null) {
			throw new IllegalArgumentException("No variable is named " + name);
		}
		return index;
	}

	int state(int row, int column) {
		return rows[row][column];
	}

	@Override
	public String toString() {
		return names.size() + " variables, " + rows.length + " rows";
	}
}
