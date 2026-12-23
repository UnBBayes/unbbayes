package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A data set that load_data read into a session (issue #1088): named columns and one row of
 * state names per case. A missing value is {@code null}. The table cannot change once made,
 * so a learner may read it on another thread while the session goes on.
 * <p>
 * Example:
 * <pre>
 * DataTable data = new DataTable("visits", Arrays.asList("Smoker", "Cancer"),
 *         Arrays.asList(new String[] { "yes", "no" }, new String[] { "no", null }));
 * data.getStates(0); // [yes, no]
 * </pre>
 */
public final class DataTable {

	private final String name;
	private final List<String> columns;
	private final List<String[]> rows;
	private final List<List<String>> states;
	private final int missing;

	/**
	 * @param name    the data set's name in the session
	 * @param columns the variables' names, each once
	 * @param rows    one array per case, as long as {@code columns}; null, {@code ""} and
	 *                {@code "?"} are missing values (kept as null)
	 * @throws IllegalArgumentException for a repeated or empty column name, or a row of the
	 *                                  wrong length (the message gives the row's number, not its values)
	 */
	public DataTable(String name, List<String> columns, List<String[]> rows) {
		this.name = name;
		Set<String> seen = new LinkedHashSet<String>();
		for (String column : columns) {
			if (column == null || column.trim().isEmpty()) {
				throw new IllegalArgumentException("a column has no name");
			}
			if (!seen.add(column)) {
				throw new IllegalArgumentException("column " + column + " is named twice");
			}
		}
		this.columns = Collections.unmodifiableList(new ArrayList<String>(columns));
		List<String[]> copy = new ArrayList<String[]>(rows.size());
		List<Set<String>> found = new ArrayList<Set<String>>();
		for (int c = 0; c < columns.size(); c++) {
			found.add(new LinkedHashSet<String>());
		}
		int gaps = 0;
		for (int r = 0; r < rows.size(); r++) {
			String[] row = rows.get(r);
			if (row == null || row.length != columns.size()) {
				throw new IllegalArgumentException("row " + (r + 1) + " has " + (row == null ? 0 : row.length)
						+ " values; there are " + columns.size() + " columns");
			}
			String[] clean = new String[row.length];
			for (int c = 0; c < row.length; c++) {
				String value = row[c] == null ? null : row[c].trim();
				if (value == null || value.isEmpty() || "?".equals(value)) {
					gaps++;
					continue;
				}
				clean[c] = value;
				found.get(c).add(value);
			}
			copy.add(clean);
		}
		this.rows = Collections.unmodifiableList(copy);
		List<List<String>> statesList = new ArrayList<List<String>>();
		for (Set<String> set : found) {
			statesList.add(Collections.unmodifiableList(new ArrayList<String>(set)));
		}
		this.states = Collections.unmodifiableList(statesList);
		this.missing = gaps;
	}

	/** The data set's name in the session. */
	public String getName() {
		return name;
	}

	/** The column (variable) names, in order. */
	public List<String> getColumns() {
		return columns;
	}

	/** The rows; a missing value is null. Do not change the arrays. */
	public List<String[]> getRows() {
		return rows;
	}

	/** The number of rows (cases). */
	public int size() {
		return rows.size();
	}

	/** The states of column {@code c}, in the order they first appear in the rows. */
	public List<String> getStates(int c) {
		return states.get(c);
	}

	/** How many values are missing, over all rows and columns. */
	public int getMissingCount() {
		return missing;
	}

	/** The rows with no missing value. */
	public List<String[]> completeRows() {
		List<String[]> ret = new ArrayList<String[]>();
		for (String[] row : rows) {
			if (!Arrays.asList(row).contains(null)) {
				ret.add(row);
			}
		}
		return ret;
	}
}
