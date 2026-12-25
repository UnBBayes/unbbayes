package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.learning.mebn.gui.CompareResults.Arc;
import unbbayes.learning.mebn.gui.CompareResults.Attribute;
import unbbayes.learning.mebn.gui.CompareResults.NotLearnable;
import unbbayes.learning.mebn.gui.CompareResults.Result;

/**
 * The learned model of a check, with what became of each arc, for the page <i>Review</i> (#3024): the attributes by table, from {@code mapping.json}, and the
 * arcs of {@link CompareResults}. The attributes are written as {@code Table.Attribute}, as {@link ModelPicture} needs them.
 */
final class CheckReview {

	/** An arc of the picture, in the direction in which it is drawn: a reversed one goes as in the learned model. */
	static final class Drawn {
		final String from, to;
		/** Null for an arc that the learner can't express. */
		final Arc arc;

		private Drawn(String from, String to, Arc arc) {
			this.from = from;
			this.to = to;
			this.arc = arc;
		}
	}

	final CompareResults results;
	/** In an order in which most arcs lead to a later one. */
	final List<String> attributes = new ArrayList<String>();
	final List<Drawn> arcs = new ArrayList<Drawn>();
	/** The arcs that can't be learned and can't be drawn either: one end isn't an attribute to learn, or has no name. */
	final List<NotLearnable> notDrawn = new ArrayList<NotLearnable>();
	private final Map<String, String> keys = new TreeMap<String, String>();

	/** @param tables the table of each attribute; @param other what to call the table of the attributes that aren't in it */
	CheckReview(CompareResults results, Map<String, String> tables, String other) {
		this.results = results;
		TreeSet<String> names = new TreeSet<String>(tables.keySet());
		for (Attribute a : results.attributes) {
			names.add(a.name);
		}
		for (Arc a : results.arcs) {
			names.add(a.parent);
			names.add(a.child);
		}
		for (String name : names) {
			keys.put(name, (tables.containsKey(name) ? tables.get(name) : other) + "." + name);
		}
		for (Arc a : results.arcs) {
			boolean turned = a.result == Result.REVERSED;
			arcs.add(new Drawn(keys.get(turned ? a.child : a.parent), keys.get(turned ? a.parent : a.child), a));
		}
		for (NotLearnable a : results.notLearnable) {
			if (a.parent != null && keys.containsKey(a.parent) && keys.containsKey(a.child)) {
				arcs.add(new Drawn(keys.get(a.parent), keys.get(a.child), null));
			} else {
				notDrawn.add(a);
			}
		}
		sort();
	}

	/** @return the table of each attribute, or nothing when the file can't be read: then the picture only lacks its groups */
	static Map<String, String> tables(File mappingJson) {
		Map<String, String> tables = new HashMap<String, String>();
		try {
			JSONObject all = new JSONObject(new String(Files.readAllBytes(mappingJson.toPath()), StandardCharsets.UTF_8)).getJSONObject("attributes");
			for (String column : all.keySet()) {
				tables.put(all.getJSONObject(column).getString("resident"), HeldOutResults.tableOf(column));
			}
		} catch (IOException e) {
			return new HashMap<String, String>();
		} catch (JSONException e) {
			return new HashMap<String, String>();
		}
		return tables;
	}

	/** Puts the tables that arcs come from before those that they lead to, and does the same within each table. */
	private void sort() {
		Map<String, List<String>> of = new TreeMap<String, List<String>>();
		for (String key : keys.values()) {
			String table = HeldOutResults.tableOf(key);
			if (!of.containsKey(table)) {
				of.put(table, new ArrayList<String>());
			}
			of.get(table).add(key);
		}
		Map<String, TreeSet<String>> tablesBefore = new HashMap<String, TreeSet<String>>(), before = new HashMap<String, TreeSet<String>>();
		for (Drawn a : arcs) {
			before(tablesBefore, HeldOutResults.tableOf(a.from), HeldOutResults.tableOf(a.to));
			before(before, a.from, a.to);
		}
		for (String table : sorted(new ArrayList<String>(of.keySet()), tablesBefore)) {
			attributes.addAll(sorted(of.get(table), before));
		}
	}

	private static void before(Map<String, TreeSet<String>> all, String first, String then) {
		if (!all.containsKey(then)) {
			all.put(then, new TreeSet<String>());
		}
		if (!first.equals(then)) {
			all.get(then).add(first);
		}
	}

	/** Always takes the one that waits for the fewest others, so that a circle doesn't stop it. */
	private static List<String> sorted(List<String> all, Map<String, TreeSet<String>> before) {
		List<String> left = new ArrayList<String>(all), sorted = new ArrayList<String>();
		while (!left.isEmpty()) {
			String next = null;
			int least = Integer.MAX_VALUE;
			for (String one : left) {
				TreeSet<String> waits = new TreeSet<String>(before.containsKey(one) ? before.get(one) : Collections.<String>emptySet());
				waits.retainAll(left);
				if (waits.size() < least) {
					least = waits.size();
					next = one;
				}
			}
			left.remove(next);
			sorted.add(next);
		}
		return sorted;
	}

	static String name(String key) {
		return key.substring(key.indexOf('.') + 1);
	}

	/** @return what became of the arcs of an attribute: those that lead to it here or in the original, by result. {@code null} is for those that can't be learned */
	Map<Result, List<Drawn>> arcsOf(String key) {
		Map<Result, List<Drawn>> of = new LinkedHashMap<Result, List<Drawn>>();
		for (Drawn a : arcs) { // in the order of the results
			Result result = a.arc == null ? null : a.arc.result;
			if (a.to.equals(key) || result == Result.REVERSED && a.from.equals(key)) {
				if (!of.containsKey(result)) {
					of.put(result, new ArrayList<Drawn>());
				}
				of.get(result).add(a);
			}
		}
		return of;
	}

	/** @return how much of an attribute isn't as in the original */
	int differences(String key) {
		int n = (results.conditionsMissed.contains(name(key)) ? 1 : 0) + (results.conditionsAdded.contains(name(key)) ? 1 : 0);
		for (Map.Entry<Result, List<Drawn>> of : arcsOf(key).entrySet()) {
			n += of.getKey() == null || of.getKey() == Result.RECOVERED ? 0 : of.getValue().size();
		}
		return n;
	}

	/** @return the attribute that the page opens with: the first one with the most differences */
	String first() {
		String first = attributes.isEmpty() ? null : attributes.get(0);
		for (String a : attributes) {
			first = differences(a) > differences(first) ? a : first;
		}
		return first;
	}
}
