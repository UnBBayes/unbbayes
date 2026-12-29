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
import org.json.JSONException;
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
		/** The keys in lower case, for every letter that the user types. */
		private final List<String[]> lower = new ArrayList<String[]>();

		private Table(String name, JSONObject json) {
			this.name = name;
			keyColumns = Collections.unmodifiableList(strings(json.getJSONArray("columns")));
			for (Object key : json.getJSONArray("keys")) {
				String[] own = strings((JSONArray) key).toArray(new String[0]), small = new String[own.length];
				for (int k = 0; k < own.length; k++) {
					small[k] = own[k].toLowerCase(Locale.ROOT);
				}
				keys.add(own);
				lower.add(small);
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
						String mine = lower.get(i)[k];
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
	/** The smallest and the largest number that each column of numbers was learned from. A run made with an older program doesn't have them. */
	private final Map<String, double[]> ranges = new HashMap<String, double[]>();
	/** The learned columns that are part of a key or a link: the links stay as they are in the tables when such a value changes (#3315). */
	private final Set<String> parts = new HashSet<String>();
	/** The rows that check-data left out, by their table and their key. */
	private final Map<String, Map<String, LeftOut>> leftOut = new HashMap<String, Map<String, LeftOut>>();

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
				JSONObject of = cuts.getJSONObject(column);
				if (of.has("smallest") && of.has("largest")) {
					ranges.put(column, new double[] { of.getDouble("smallest"), of.getDouble("largest") });
				}
			}
		}
		File check = new File(folder.data().getParentFile(), "check.json");
		if (check.isFile()) {
			try {
				for (JSONObject c : TablesCheck.objects(read(check).optJSONArray("columns"))) {
					if (TablesCheck.isPart(c)) {
						parts.add(TablesCheck.nameOf(c));
					}
				}
			} catch (JSONException e) {
				parts.clear(); // damaged: only a note is lost
			}
		}
		readLeftOut(folder.leftOut());
	}

	Table tableOf(String column) {
		return tableOf.get(column);
	}

	boolean isYears(String column) {
		return years.contains(column);
	}

	/** @return the smallest and the largest number that the model learned from, or null when the run doesn't say */
	double[] rangeOf(String column) {
		return ranges.get(column);
	}

	/** @return whether a column is part of a key or a link */
	boolean isPart(String column) {
		return parts.contains(column);
	}

	/** @return why check-data left the row with this key out, or null when it didn't */
	LeftOut leftOut(Table table, List<String> key) {
		StringBuilder joined = new StringBuilder();
		for (String part : key) {
			joined.append(joined.length() == 0 ? "" : " + ").append(part.trim());
		}
		Map<String, LeftOut> rows = leftOut.get(table.name);
		return rows == null ? null : rows.get(joined.toString());
	}

	/** Why a row was left out: in the program's English words, and as a code with its values, which runs from before #3633 don't have. */
	static final class LeftOut {
		final String reason;
		/** Or null. */
		final JSONObject why;

		private LeftOut(String reason, String why) {
			this.reason = reason;
			JSONObject read = null;
			try {
				read = why.isEmpty() ? null : new JSONObject(why);
			} catch (JSONException e) {
				// then the words have to do
			}
			this.why = read;
		}
	}

	/** Finds the columns by their names, so a file with more of them can be read too. */
	private void readLeftOut(File file) {
		try {
			List<List<String>> lines = csv(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
			if (lines.isEmpty()) {
				return;
			}
			List<String> head = lines.get(0);
			int table = head.indexOf("table"), key = head.indexOf("key"), reason = head.indexOf("reason"), why = head.indexOf("why");
			for (List<String> line : lines.subList(1, lines.size())) {
				if (Math.min(table, Math.min(key, reason)) < 0 || line.size() <= Math.max(table, Math.max(key, reason))) {
					continue;
				}
				Map<String, LeftOut> rows = leftOut.get(line.get(table));
				if (rows == null) {
					leftOut.put(line.get(table), rows = new HashMap<String, LeftOut>());
				}
				if (!rows.containsKey(line.get(key))) {
					rows.put(line.get(key), new LeftOut(line.get(reason), why >= 0 && why < line.size() ? line.get(why) : ""));
				}
			}
		} catch (IOException e) {
			// then the page says only that there is no such row
		}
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
