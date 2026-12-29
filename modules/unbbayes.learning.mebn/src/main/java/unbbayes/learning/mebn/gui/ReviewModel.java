package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * What a run learned, for the <i>Review</i> page (#3022): the arcs with what supports each one, from {@code report.json}, and each column's table with its
 * cases, from {@code learned/theory.json}. It only reads and joins the two; every number is the program's.
 */
final class ReviewModel {

	/** One path from a child to its parent: an arc of the report, and its place in the child's table. */
	static final class Way {
		final HeldOutResults.Arc facts;
		/** Whether the arc looks at many rows, and asks if at least one has the value {@link #state}. */
		final boolean atLeastOne;
		/** Whether it looks at many rows, and takes their most common value (#3684). With neither, it reads the one row at its end. */
		final boolean mostCommon;
		final int state;
		/** Which of the parents of the child's table it is. */
		final int place;

		private Way(HeldOutResults.Arc facts, JSONObject feature, int place) {
			this.facts = facts;
			this.place = place;
			JSONArray how = feature.getJSONArray("agg");
			atLeastOne = "ANY".equals(how.getString(0));
			mostCommon = "MODE".equals(how.getString(0));
			if (!atLeastOne && !mostCommon && !"VALUE".equals(how.getString(0))) {
				throw new JSONException("an arc that this version doesn't know: " + how);
			}
			state = atLeastOne ? how.getInt(1) : -1;
		}
	}

	/** What the picture has one arc for: a parent and a child, joined by one path of links or by several. */
	static final class Joined {
		final String parent, child;
		final List<Way> ways = new ArrayList<Way>();

		private Joined(String parent, String child) {
			this.parent = parent;
			this.child = child;
		}

		/** @return the lowest support of its paths, or null when the run doesn't have it */
		Double support() {
			Double least = null;
			for (Way w : ways) {
				if (w.facts.support == null) {
					return null;
				}
				least = least == null ? w.facts.support : Double.valueOf(Math.min(least, w.facts.support));
			}
			return least;
		}

		boolean helps() {
			for (Way w : ways) {
				if (!w.facts.helps) {
					return false;
				}
			}
			return true;
		}

		boolean isTested() {
			for (Way w : ways) {
				if (!w.facts.tested) {
					return false;
				}
			}
			return true;
		}

		boolean atLeastOne() {
			for (Way w : ways) {
				if (w.atLeastOne) {
					return true;
				}
			}
			return false;
		}

		boolean mostCommon() {
			for (Way w : ways) {
				if (w.mostCommon) {
					return true;
				}
			}
			return false;
		}
	}

	/** One line of a column's table. */
	static final class Row {
		/** For each parent, which of its values: a state, which can be the most common one of many rows, with one more for <i>no row</i>; or 0 for <i>none</i>
		 * and 1 for <i>at least one</i>. */
		final int[] of;
		final long cases;
		/** Fewer cases than the program's limit. */
		final boolean low;
		final double[] parts;

		private Row(int[] of, JSONObject row) {
			this.of = of;
			cases = row.getLong("cases");
			low = row.getBoolean("low");
			JSONArray p = row.getJSONArray("probabilities");
			parts = new double[p.length()];
			for (int i = 0; i < parts.length; i++) {
				parts[i] = p.getDouble(i);
			}
		}
	}

	/** A column's table: a line for each combination of its parents' values. */
	static final class Table {
		/** In the order of {@link Way#place}. */
		final List<Way> parents = new ArrayList<Way>();
		final List<Row> rows = new ArrayList<Row>();
		int low;

		/**
		 * @param chosen for each parent the value it is shown for; the one at {@code of} doesn't count
		 * @return the lines for every value of one parent
		 */
		List<Row> rowsOf(int of, int[] chosen) {
			List<Row> some = new ArrayList<Row>();
			for (Row r : rows) {
				boolean fits = true;
				for (int i = 0; i < chosen.length; i++) {
					fits &= i == of || r.of[i] == chosen[i];
				}
				if (fits) {
					some.add(r);
				}
			}
			return some;
		}

		/** @return the values of the other parents with the most cases, over all values of the one at {@code of} */
		int[] mostCases(int of) {
			Map<List<Integer>, Long> sums = new LinkedHashMap<List<Integer>, Long>();
			for (Row r : rows) {
				List<Integer> others = new ArrayList<Integer>();
				for (int i = 0; i < r.of.length; i++) {
					others.add(i == of ? 0 : r.of[i]);
				}
				Long sum = sums.get(others);
				sums.put(others, (sum == null ? 0 : sum) + r.cases);
			}
			int[] best = new int[parents.size()];
			long most = -1;
			for (Map.Entry<List<Integer>, Long> e : sums.entrySet()) {
				if (e.getValue() > most) {
					most = e.getValue();
					for (int i = 0; i < best.length; i++) {
						best[i] = e.getKey().get(i);
					}
				}
			}
			return best;
		}
	}

	/** What a column's values are called. */
	static final class States {
		final List<String> names;
		/** The limits of its groups of numbers, which come first; null for a column of categories. */
		final List<Double> limits;
		final boolean years;
		/** The smallest and the largest number that it was learned from, for a column that is a number in the model; else null. */
		final Double smallest, largest;
		/** The second node that this number has in the MEBN editor, with its groups; null when the model has no number for the column. */
		final String groupNode;

		private States(List<String> names, JSONObject cuts, JSONObject written) {
			this.names = names;
			List<Double> read = cuts == null ? null : new ArrayList<Double>();
			JSONArray shown = cuts == null ? new JSONArray() : cuts.getJSONArray(cuts.has("limits") ? "limits" : "cuts"); // an older program has the cuts only
			for (int i = 0; i < shown.length(); i++) {
				read.add(shown.getDouble(i));
			}
			limits = read;
			years = cuts != null && cuts.optBoolean("years");
			JSONObject number = written == null ? null : written.optJSONObject("number");
			groupNode = number == null ? null : number.getString("group");
			boolean known = groupNode != null && cuts != null && cuts.has("smallest") && cuts.has("largest");
			smallest = known ? cuts.getDouble("smallest") : null;
			largest = known ? cuts.getDouble("largest") : null;
		}

		boolean isGroup(int state) {
			return limits != null && state <= limits.size();
		}
	}

	final HeldOutResults results;
	/** The learned columns in the user's order. */
	final List<String> columns;
	final List<Joined> arcs = new ArrayList<Joined>();
	/** Below this many cases, a line of a table is marked. */
	final int minSupport;
	private final Map<String, Table> tables = new HashMap<String, Table>();
	private final Map<String, States> states = new HashMap<String, States>();

	/**
	 * @throws IOException when a file can't be read
	 * @throws JSONException when the files aren't those of one run
	 */
	ReviewModel(RunFolder folder) throws IOException {
		results = HeldOutResults.read(folder.report());
		JSONObject theory = AskTables.read(folder.theory()), labels = AskTables.read(new File(folder.data(), "labels.json"));
		File cuts = new File(folder.data(), "groups.json");
		File names = new File(folder.theory().getParentFile(), "mapping.json"); // what the model has for each column (docs/export-mtheory.md)
		JSONObject mapping = names.isFile() ? AskTables.read(names).optJSONObject("attributes") : null;
		JSONObject groups = cuts.isFile() ? AskTables.read(cuts) : new JSONObject(), families = theory.getJSONObject("families");
		minSupport = theory.optInt("min_support", 20);
		List<String> all = new ArrayList<String>();
		for (Object name : theory.getJSONObject("schema").getJSONArray("order")) {
			if (families.has((String) name)) {
				all.add((String) name);
			}
		}
		columns = Collections.unmodifiableList(all);
		for (String c : columns) {
			states.put(c, new States(AskTables.strings(labels.getJSONArray(c)), groups.optJSONObject(c), mapping == null ? null : mapping.optJSONObject(c)));
		}
		Map<String, Joined> joined = new LinkedHashMap<String, Joined>();
		int found = 0;
		for (String c : columns) {
			Table table = table(c, families.getJSONObject(c).getJSONObject("map"));
			tables.put(c, table);
			found += table.parents.size();
		}
		for (HeldOutResults.Arc a : results.arcs) {
			String key = a.parent + '\n' + a.child;
			if (!joined.containsKey(key)) {
				joined.put(key, new Joined(a.parent, a.child));
			}
			for (Way w : tableOf(a.child).parents) {
				if (w.facts == a) {
					joined.get(key).ways.add(w);
				}
			}
		}
		if (found != results.arcs.size()) {
			throw new JSONException("report.json and theory.json have other arcs");
		}
		arcs.addAll(joined.values());
	}

	private Table table(String column, JSONObject map) {
		Table table = new Table();
		JSONArray features = map.getJSONArray("features"), rows = map.getJSONArray("rows");
		int size = 1;
		int[] sizes = new int[features.length()];
		for (int i = 0; i < sizes.length; i++) {
			JSONObject f = features.getJSONObject(i);
			Way way = new Way(arc(f.getString("attr"), links(f.getJSONArray("path")), column), f, i);
			table.parents.add(way);
			size *= sizes[i] = way.atLeastOne ? 2 : states(way.facts.parent).names.size() + (way.mostCommon ? 1 : 0);
		}
		if (size != rows.length()) {
			throw new JSONException("the table of " + column + " has " + rows.length() + " lines, not " + size);
		}
		for (int r = 0; r < size; r++) { // the last parent changes from line to line
			int[] of = new int[sizes.length];
			for (int i = sizes.length - 1, rest = r; i >= 0; i--) {
				of[i] = rest % sizes[i];
				rest /= sizes[i];
			}
			Row row = new Row(of, rows.getJSONObject(r));
			table.rows.add(row);
			table.low += row.low ? 1 : 0;
		}
		return table;
	}

	private static List<String> links(JSONArray path) {
		List<String> links = new ArrayList<String>();
		for (Object step : path) {
			links.add((((JSONObject) step).getBoolean("fwd") ? "" : "~") + ((JSONObject) step).getString("fk"));
		}
		return links;
	}

	private HeldOutResults.Arc arc(String parent, List<String> links, String child) {
		for (HeldOutResults.Arc a : results.arcs) {
			if (a.parent.equals(parent) && a.child.equals(child) && a.links.equals(links)) {
				return a;
			}
		}
		throw new JSONException("report.json has no arc from " + parent + " to " + child);
	}

	Table tableOf(String column) {
		return tables.get(column);
	}

	States states(String column) {
		return states.get(column);
	}

	/** @return the test of a column, or null */
	HeldOutResults.Column tested(String column) {
		for (HeldOutResults.Column c : results.columns) {
			if (c.name.equals(column)) {
				return c;
			}
		}
		return null;
	}
}
