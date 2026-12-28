package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The {@code report.json} of a check of the learner (#3024), as python/mebn-learning/docs/comparison-report.md describes it: how the learned model
 * differs from the original. It only reads and counts; every distance is the program's.
 */
final class CompareResults {

	static final String FORMAT = "mebn-learning/comparison-report/1";

	/** What became of an arc, in the order in which the page lists them. */
	enum Result {
		RECOVERED("in_both", ""), OTHER_PATH("other_path", "≈"), MISSED("missing", "–"), REVERSED("reversed", "⇄"), ADDED("added", "+");

		private final String status;
		/** The sign beside the word and on the arc in the picture, so that no result is told by its colour alone. */
		final String mark;

		Result(String status, String mark) {
			this.status = status;
			this.mark = mark;
		}

		static Result of(String status) {
			for (Result r : values()) {
				if (r.status.equals(status)) {
					return r;
				}
			}
			throw new JSONException("unknown status " + status);
		}
	}

	/** An arc of the original, or one that only the learned model has. */
	static final class Arc {
		final String parent, child;
		final Result result;
		/** How many links lead from the child to the parent in the original and in the learned model, or -1 when the report doesn't count them. */
		final int links, learnedLinks;

		private Arc(JSONObject a) {
			parent = a.getString("parent");
			child = a.getString("child");
			result = Result.of(a.getString("status"));
			links = links(a.getString("path"));
			learnedLinks = links(a.optString("learned_path"));
		}

		private static int links(String path) {
			return path.matches("steps:[0-9]{1,6}") ? Integer.parseInt(path.substring(6)) : -1;
		}
	}

	/** An arc of the original that the learner can't express. */
	static final class NotLearnable {
		/** Null when the original's arc has none that can be named; {@link #arc} then says which one it is. */
		final String parent;
		final String child, arc, code, reason;

		private NotLearnable(JSONObject a) {
			parent = a.isNull("parent") ? null : a.getString("parent");
			child = a.optString("child");
			arc = a.optString("arc");
			code = a.optString("code");
			reason = a.optString("reason");
		}
	}

	/** An average that the program worked out, over some attributes or questions. */
	static final class Average {
		final int over, notCompared;
		/** Null when there was nothing to average. */
		final Double mean, worst;

		private Average(JSONObject a, String over) {
			this.over = a.getInt(over);
			notCompared = a.getInt("not_compared");
			mean = number(a, "tv_mean");
			worst = number(a, "tv_worst");
		}
	}

	/** How far an attribute's learned probabilities are from the original's. */
	static final class Attribute {
		final String name;
		/** Null when they weren't compared. */
		final Double mean, worst;
		/** How many values were drawn, and how many of them were compared. */
		final int drawn, values;
		final boolean notLearned, ofSeveral, neverForPossible;

		private Attribute(String name, JSONObject a) {
			this.name = name;
			mean = number(a, "tv_mean");
			worst = number(a, "tv_max");
			values = a.optInt("ground_nodes");
			notLearned = a.optBoolean("no_learned_node");
			ofSeveral = a.optInt("skipped_multi_argument") > 0;
			drawn = values + a.optInt("skipped_multi_argument");
			neverForPossible = a.optInt("kl_infinite") > 0;
		}
	}

	/** A question that both models were asked. */
	static final class Question {
		final String node;
		final List<String> of = new ArrayList<String>();
		/** Null when one of the two gave no answer that can be compared. */
		final Double apart;
		/** The program's code for why a model gave no answer, or null. */
		final String originalError, learnedError;

		private Question(JSONObject q) {
			JSONObject asked = q.getJSONObject("question");
			node = asked.getString("node");
			for (Object o : asked.getJSONArray("arguments")) {
				of.add(String.valueOf(o));
			}
			apart = number(q, "tv");
			originalError = error(q, "original");
			learnedError = error(q, "learned");
		}

		private static String error(JSONObject q, String model) {
			JSONObject answer = q.optJSONObject(model);
			JSONObject error = answer == null ? null : answer.optJSONObject("error");
			return error == null ? null : error.optString("code", "?");
		}
	}

	/** Null when the record of the run didn't say. */
	final Long seed;
	final List<Arc> arcs = new ArrayList<Arc>();
	/** The attributes whose condition only the original or only the learned model has. */
	final List<String> conditionsMissed, conditionsAdded;
	/** Those whose condition both models have. */
	final List<String> conditionsKept;
	/** The arcs that the learner can't express. A report of mebn-learning 0.2.0 only has their number, {@link #notLearnableCount}. */
	final List<NotLearnable> notLearnable = new ArrayList<NotLearnable>();
	final int notLearnableCount;
	/** Relations that the population didn't give. */
	final List<String> notGiven;
	/** Changes that make the learned model the original, and those that build the original from nothing. */
	final int changes, fromNothing;
	/** Null in a report of mebn-learning 0.2.0, which didn't work them out. */
	final Average probabilities, answers;
	/** The farthest first; those that weren't compared last. */
	final List<Attribute> attributes = new ArrayList<Attribute>();
	/** The farthest apart first; those without an answer last. */
	final List<Question> questions = new ArrayList<Question>();
	/** Why no question was asked, in the program's words, or null. */
	final String notAsked;
	final List<String> onlyLearned, onlyOriginal;

	CompareResults(JSONObject report) {
		if (!FORMAT.equals(report.optString("schema"))) {
			throw new JSONException("not a " + FORMAT + " file: " + report.optString("schema"));
		}
		JSONObject run = report.getJSONObject("run");
		seed = run.isNull("seed") ? null : run.getLong("seed");
		JSONObject structure = report.getJSONObject("structure"), gates = structure.getJSONObject("gates"), effort = structure.getJSONObject("repair_effort");
		for (JSONObject a : TablesCheck.objects(structure.getJSONArray("arcs"))) {
			arcs.add(new Arc(a));
		}
		Collections.sort(arcs, new Comparator<Arc>() { // the program's order within each result
			public int compare(Arc a, Arc b) {
				return a.result.compareTo(b.result);
			}
		});
		conditionsMissed = strings(gates.getJSONArray("missing"));
		conditionsAdded = strings(gates.getJSONArray("added"));
		conditionsKept = strings(gates.optJSONArray("in_both"));
		if (structure.has("unstated_arcs")) {
			for (JSONObject a : TablesCheck.objects(structure.getJSONArray("unstated_arcs"))) {
				notLearnable.add(new NotLearnable(a));
			}
		}
		notLearnableCount = Math.max(notLearnable.size(), effort.optInt("unstated_arcs"));
		notGiven = strings(structure.optJSONArray("not_given"));
		changes = effort.getInt("distance");
		fromNothing = effort.getInt("reference_size");
		JSONObject summary = report.optJSONObject("summary");
		probabilities = summary == null ? null : new Average(summary.getJSONObject("parameters"), "attributes");
		answers = summary == null ? null : new Average(summary.getJSONObject("queries"), "questions");
		JSONObject parameters = report.getJSONObject("parameters"), queries = report.getJSONObject("queries");
		for (String name : new TreeSet<String>(parameters.keySet())) {
			attributes.add(new Attribute(name, parameters.getJSONObject(name)));
		}
		Collections.sort(attributes, new Comparator<Attribute>() {
			public int compare(Attribute a, Attribute b) {
				return Double.compare(b.mean == null ? -1 : b.mean, a.mean == null ? -1 : a.mean);
			}
		});
		for (String id : new TreeSet<String>(queries.keySet())) {
			questions.add(new Question(queries.getJSONObject(id)));
		}
		Collections.sort(questions, new Comparator<Question>() {
			public int compare(Question a, Question b) {
				return Double.compare(b.apart == null ? -1 : b.apart, a.apart == null ? -1 : a.apart);
			}
		});
		notAsked = report.optString("queries_not_run", null);
		JSONObject unmapped = report.getJSONObject("unmapped");
		onlyLearned = strings(unmapped.getJSONArray("learned"));
		onlyOriginal = strings(unmapped.getJSONArray("original"));
	}

	static CompareResults read(File reportJson) throws IOException {
		return new CompareResults(new JSONObject(new String(Files.readAllBytes(reportJson.toPath()), StandardCharsets.UTF_8)));
	}

	int count(Result result) {
		int n = 0;
		for (Arc a : arcs) {
			n += a.result == result ? 1 : 0;
		}
		return n;
	}

	/** @return how many arcs of the original the learner could have recovered */
	int toRecover() {
		return arcs.size() - count(Result.ADDED);
	}

	/** @return everything that isn't as in the original, among what the learner can express */
	int differences() {
		return arcs.size() - count(Result.RECOVERED) + conditionsMissed.size() + conditionsAdded.size();
	}

	/** @return the parents that an attribute has in the original, also those that the learner can't express */
	List<String> parentsInOriginal(String child) {
		TreeSet<String> parents = new TreeSet<String>();
		for (Arc a : arcs) {
			if (a.result != Result.ADDED && a.child.equals(child)) {
				parents.add(a.parent);
			}
		}
		for (NotLearnable a : notLearnable) {
			if (a.child.equals(child) && a.parent != null) {
				parents.add(a.parent);
			}
		}
		return new ArrayList<String>(parents);
	}

	/** @return whether an attribute has a condition in the original: then it depends on something, even without a parent */
	boolean hasConditionInOriginal(String child) {
		return conditionsMissed.contains(child) || conditionsKept.contains(child);
	}

	/** @return whether the report names every arc of the original, so that one that isn't in it isn't in the original */
	boolean isWhole() {
		if (notLearnable.size() != notLearnableCount) {
			return false;
		}
		for (NotLearnable a : notLearnable) {
			if (a.parent == null) {
				return false;
			}
		}
		return true;
	}

	private static Double number(JSONObject in, String key) {
		return in.isNull(key) ? null : in.getDouble(key);
	}

	private static List<String> strings(JSONArray all) {
		List<String> texts = new ArrayList<String>();
		for (int i = 0; all != null && i < all.length(); i++) {
			texts.add(all.getString(i));
		}
		return texts;
	}
}
