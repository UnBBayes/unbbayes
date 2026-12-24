package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * What the Ask page needs to know of a finished run before it asks (#3023): the columns that were learned, the key of every row that was kept, and why
 * a row was left out. It reads the files that python/mebn-learning/docs/own-data.md describes. A row is its number in {@code keys.json}, which is the
 * one that {@code mebn-learning ask --row} takes; the user never sees it.
 */
final class AskTables {

	/** How many rows are listed for what was typed so far. */
	static final int LISTED = 50;

	/** A table of the run, with the keys of its rows. */
	static final class Table {
		final String name;
		final List<String> keyColumns;
		private final List<String[]> keys = new ArrayList<String[]>();

		private Table(String name, JSONObject json) {
			this.name = name;
			keyColumns = Collections.unmodifiableList(strings(json.getJSONArray("columns")));
			for (Object key : json.getJSONArray("keys")) {
				keys.add(strings((JSONArray) key).toArray(new String[0]));
			}
		}

		int rows() {
			return keys.size();
		}

		List<String> key(int row) {
			return Arrays.asList(keys.get(row));
		}

		/** @return the row with this key, or -1. One that differs only in upper and lower case counts when no other does */
		int row(List<String> typed) {
			int close = -1, found = 0;
			for (int i = 0; i < keys.size(); i++) {
				boolean same = true, alike = true;
				for (int k = 0; k < keyColumns.size() && alike; k++) {
					String mine = keys.get(i)[k], wanted = typed.get(k).trim();
					same &= mine.equals(wanted);
					alike = mine.equalsIgnoreCase(wanted);
				}
				if (same && alike) {
					return i;
				}
				if (alike) {
					close = i;
					found++;
				}
			}
			return found == 1 ? close : -1;
		}

		/** @return the rows whose key has what was typed in each field: whole keys first, then those that begin with it */
		Matches matching(List<String> typed) {
			List<List<Integer>> ranked = Arrays.<List<Integer>>asList(new ArrayList<Integer>(), new ArrayList<Integer>(), new ArrayList<Integer>());
			String[] wanted = new String[keyColumns.size()];
			for (int k = 0; k < wanted.length; k++) {
				wanted[k] = typed.get(k).trim().toLowerCase(Locale.ROOT);
			}
			int count = 0;
			for (int i = 0; i < keys.size(); i++) {
				int rank = 0;
				for (int k = 0; k < wanted.length && rank < 3; k++) {
					if (!wanted[k].isEmpty()) {
						String mine = keys.get(i)[k].toLowerCase(Locale.ROOT);
						rank = Math.max(rank, mine.equals(wanted[k]) ? 0 : mine.startsWith(wanted[k]) ? 1 : mine.contains(wanted[k]) ? 2 : 3);
					}
				}
				if (rank < 3) {
					count++;
					if (ranked.get(rank).size() < LISTED) {
						ranked.get(rank).add(i);
					}
				}
			}
			List<Integer> first = new ArrayList<Integer>();
			for (List<Integer> rows : ranked) {
				first.addAll(rows.subList(0, Math.min(rows.size(), LISTED - first.size())));
			}
			return new Matches(first, count);
		}
	}

	/** The first {@link #LISTED} rows that match, and how many do. */
	static final class Matches {
		final List<Integer> rows;
		final int count;

		private Matches(List<Integer> rows, int count) {
			this.rows = rows;
			this.count = count;
		}
	}

	/** The learned columns as {@code Table.Column}, in the order of the tables. */
	final List<String> columns = new ArrayList<String>();
	private final Map<String, Table> tableOf = new HashMap<String, Table>();
	/** Below this many rows a line of the model has few cases. */
	final int minSupport;
	/** The columns of years, whose numbers have no separator. */
	private final Set<String> years = new HashSet<String>();
	private final File leftOut;

	/** Reads files that can be large: not on the Swing thread. */
	AskTables(RunFolder folder) throws IOException {
		JSONObject theory = read(folder.theory()), keys = read(new File(folder.data(), "keys.json"));
		File groups = new File(folder.data(), "groups.json");
		JSONObject families = theory.getJSONObject("families");
		Map<String, Table> tables = new HashMap<String, Table>();
		for (Object a : theory.getJSONObject("schema").getJSONArray("attrs")) {
			String column = ((JSONObject) a).getString("name"), table = ((JSONObject) a).getString("etype");
			if (!tables.containsKey(table)) {
				tables.put(table, new Table(table, keys.getJSONObject(table)));
			}
			tableOf.put(column, tables.get(table));
			if (families.has(column)) {
				columns.add(column);
			}
		}
		minSupport = theory.optInt("min_support", 20);
		if (groups.isFile()) {
			JSONObject cuts = read(groups);
			for (String column : cuts.keySet()) {
				if (cuts.getJSONObject(column).optBoolean("years")) {
					years.add(column);
				}
			}
		}
		leftOut = folder.leftOut();
	}

	Table tableOf(String column) {
		return tableOf.get(column);
	}

	boolean isYears(String column) {
		return years.contains(column);
	}

	/**
	 * @return why check-data left the row with this key out, in the program's words, or null when it didn't. It reads the file each time: it is asked for
	 *         only when no row has the key
	 */
	String whyLeftOut(Table table, List<String> key) {
		StringBuilder joined = new StringBuilder();
		for (String part : key) {
			joined.append(joined.length() == 0 ? "" : " + ").append(part.trim());
		}
		try {
			for (List<String> line : csv(new String(Files.readAllBytes(leftOut.toPath()), StandardCharsets.UTF_8))) {
				if (line.size() == 4 && line.get(0).equals(table.name) && line.get(2).equals(joined.toString())) {
					return line.get(3);
				}
			}
		} catch (IOException e) {
			// then the page says only that there is no such row
		}
		return null;
	}

	/** The cells of a CSV file as Python writes it: a cell in quotes can have commas, line ends and doubled quotes. */
	static List<List<String>> csv(String text) {
		List<List<String>> lines = new ArrayList<List<String>>();
		List<String> line = new ArrayList<String>();
		StringBuilder cell = new StringBuilder();
		boolean quoted = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (quoted) {
				if (c != '"') {
					cell.append(c);
				} else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
					cell.append('"');
					i++;
				} else {
					quoted = false;
				}
			} else if (c == '"') {
				quoted = true;
			} else if (c == ',' || c == '\n') {
				line.add(cell.toString());
				cell.setLength(0);
				if (c == '\n') {
					lines.add(line);
					line = new ArrayList<String>();
				}
			} else if (c != '\r') {
				cell.append(c);
			}
		}
		if (cell.length() > 0 || !line.isEmpty()) {
			line.add(cell.toString());
			lines.add(line);
		}
		return lines;
	}

	static JSONObject read(File file) throws IOException {
		return new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
	}

	static List<String> strings(JSONArray array) {
		List<String> all = new ArrayList<String>();
		for (Object o : array) {
			all.add(String.valueOf(o));
		}
		return all;
	}
}
