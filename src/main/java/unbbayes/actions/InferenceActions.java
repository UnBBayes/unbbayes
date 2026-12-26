package unbbayes.actions;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericSummary;

/**
 * Inference actions (issue #486): {@code compile}, {@code set_evidence},
 * {@code clear_evidence}, {@code query}, {@code evidence_impact} ({@link EvidenceImpact},
 * issue #722), {@code query_scenarios} and {@code bounds} ({@link Bounds}, issue #2589). Every number they return comes from the junction
 * tree algorithm (principle 1 of the LLM plan). Evidence is not an undoable edit, as in the
 * editor.
 */
public final class InferenceActions {

	private InferenceActions() {
	}

	/** The algorithm named in results. */
	static final String ALGORITHM = "junction tree";

	/** Every action of this class, in the order a reference page lists them. */
	public static List<Action> all() {
		List<Action> ret = new ArrayList<Action>();
		ret.add(new Compile());
		ret.add(new JunctionTreeView());
		ret.add(new SetEvidence());
		ret.add(new ClearEvidence());
		ret.add(new Query());
		ret.add(new Bounds());
		ret.add(new EvidenceImpact());
		ret.add(new QueryScenarios());
		return ret;
	}

	/** The session's evidence: {@code {"Node": finding, ...}}. */
	static JSONObject evidenceJSON(NetworkSession session) {
		return evidenceJSON(session.getEvidence());
	}

	/** Findings as JSON: {@code {"Node": finding, ...}}. */
	static JSONObject evidenceJSON(Map<String, Finding> evidence) {
		JSONObject ret = new JSONObject();
		for (Map.Entry<String, Finding> entry : evidence.entrySet()) {
			ret.put(entry.getKey(), entry.getValue().toJSON());
		}
		return ret;
	}

	/** "Flu = yes, Cough = not no", or "no evidence". */
	static String describeEvidence(Map<String, Finding> evidence) {
		if (evidence.isEmpty()) {
			return "no evidence";
		}
		StringBuilder ret = new StringBuilder();
		for (Map.Entry<String, Finding> entry : evidence.entrySet()) {
			if (ret.length() > 0) {
				ret.append(", ");
			}
			ret.append(entry.getKey()).append(" = ").append(entry.getValue().describe());
		}
		return ret.toString();
	}

	/** Reads and checks an evidence object; null gives an empty map. */
	static Map<String, Finding> parseEvidence(NetworkSession session, JSONObject json) throws ActionException {
		Map<String, Finding> ret = new LinkedHashMap<String, Finding>();
		if (json == null) {
			return ret;
		}
		for (Iterator<String> keys = json.keys(); keys.hasNext();) {
			String name = keys.next();
			Node node = session.node(name);
			Finding finding = Finding.parse(name, json.get(name));
			finding.check(node);
			ret.put(node.getName(), finding);
		}
		return ret;
	}

	/**
	 * What is believed about a node while an answer is read: its probabilities. In a network with a number (#2803) also whether they
	 * are exact, and for a number its average and <i>9 of 10</i>, whose ends have a label each.
	 */
	static JSONObject posterior(NetworkSession session, TreeVariable node) throws ActionException {
		JSONObject ret = new JSONObject().put("node", node.getName()).put("probabilities", new JSONArray(session.beliefs(node)));
		NumericEvidence answer = session.numericAnswer();
		if (answer == null) {
			return ret;
		}
		putPrecision(ret, answer.precision(node));
		if (!NumericNodes.isNumber(node)) {
			return ret;
		}
		NumericSummary summary = answer.summary((ProbabilisticNode) node);
		if (summary.isKnownInside()) {
			double average = summary.average();
			if (!Double.isNaN(average) && !Double.isInfinite(average)) {
				ret.put("average", significant(average));
			}
			JSONArray ends = new JSONArray();
			for (NumericSummary.End end : summary.between(0.9)) {
				ends.put(new JSONObject().put("value", significant(end.getValue())).put("precision", label(end.isExact())));
			}
			ret.put("nineOfTen", ends);
		}
		double[] wide = summary.getWideStep();
		if (wide != null) {
			ret.put("wideBin", new JSONArray().put(Finding.end(wide[0])).put(Finding.end(wide[1])));
		}
		return ret;
	}

	/** Adds "precision", and for an approximate answer "approximateBecause". */
	static void putPrecision(JSONObject to, AnswerPrecision precision) {
		putPrecision(to, "precision", "approximateBecause", precision);
	}

	/** As {@link #putPrecision(JSONObject, AnswerPrecision)}, with other names for the two fields. */
	static void putPrecision(JSONObject to, String label, String because, AnswerPrecision precision) {
		to.put(label, label(precision.isExact()));
		if (!precision.isExact()) {
			to.put(because, precision.getChild().getName() + " uses the value of " + precision.getParent().getName());
		}
	}

	private static String label(boolean isExact) {
		return isExact ? "exact" : "approximate";
	}

	/** The tables are floats, so a number that is calculated from them has about 7 digits. */
	private static double significant(double value) {
		return new BigDecimal(value).round(new MathContext(7)).doubleValue();
	}

	/** {@code compile}. */
	static final class Compile extends AbstractAction {
		Compile() {
			super("compile",
					"Checks the network and compiles it into a junction tree, the structure inference "
							+ "runs on. query compiles by itself when needed, so call this to check a "
							+ "network you just built: it reports cycles, tables that are not distributions, "
							+ "and tables still at their defaults.",
					Schema.object(), true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			session.compile();
			List<String> notes = session.takeCompileNotes();
			List<String> defaults = session.nodesWithDefaultTables();
			JSONObject data = new JSONObject().put("notes", new JSONArray(notes)).put("nodes", net.getNodeCount()).put("cliques", session.getCliqueCount())
					.put("cliqueTableEntries", session.getCliqueEntries()).put("defaultTables", new JSONArray(defaults));
			return ok("Compiled " + net.getName() + ": " + net.getNodeCount() + " nodes in " + session.getCliqueCount()
					+ " cliques." + (notes.isEmpty() ? "" : " " + String.join(" ", notes)) + (defaults.isEmpty() ? ""
							: " Warning: the tables of " + defaults + " are still defaults; ask for the real numbers."),
					data, false);
		}
	}

	/** {@code set_evidence}. */
	static final class SetEvidence extends AbstractAction {
		SetEvidence() {
			super("set_evidence",
					"Enters evidence (findings) that stays in this session for later queries: for each "
							+ "node, a state that was observed (\"yes\"), a state ruled out ({\"not\": "
							+ "\"yes\"}), or likelihood (virtual) evidence ({\"likelihood\": [0.8, 0.2]}, one "
							+ "weight per state), or soft evidence by Jeffrey's rule ({\"soft\": [0.7, 0.3]}: the "
							+ "probability the node should end up with, given the other findings; normalised, and "
							+ "refused where the other findings make a state impossible), or a conditional likelihood that depends on other nodes ({\"conditional\": "
							+ "[{\"given\": {\"Disease\": \"yes\"}, \"weights\": [0.9, 0.1]}, {\"given\": "
							+ "{\"Disease\": \"no\"}, \"weights\": [0.2, 0.8]}]}: one row per combination of the "
							+ "given nodes' states, which must share a clique with the node). For a node that is a number: its "
							+ "value ({\"value\": 75}) or a range ({\"range\": [70, 80]}; null for an open end). Replaces earlier "
							+ "evidence on the same nodes. Refuses evidence that is "
							+ "impossible in the network.",
					Schema.object().required("evidence", Schema.anyObject(
							"Node name to finding, e.g. {\"Test\": \"positive\", \"Age\": {\"not\": \"young\"}}")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			session.requireNetwork();
			JSONObject json = args.optObject("evidence");
			if (json == null || json.length() == 0) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "set_evidence needs at least one finding",
						"To remove evidence, use clear_evidence.");
			}
			final Map<String, Finding> findings = parseEvidence(session, json);
			// propagate once with the new findings, so impossible evidence is refused here
			final String[] tinyNote = new String[1];
			JSONObject data = session.withEvidence(findings, new NetworkSession.Work<JSONObject>() {
				public JSONObject call() {
					tinyNote[0] = session.evidenceNote();
					return session.putProbabilityOfEvidence(new JSONObject());
				}
			});
			for (Map.Entry<String, Finding> entry : findings.entrySet()) {
				session.putEvidence(entry.getKey(), entry.getValue());
			}
			data.put("evidence", evidenceJSON(session));
			List<String> notes = session.takeCompileNotes();
			// an influence diagram with an undecided decision: say what P(evidence) assumes (#936)
			String note = session.probabilityOfEvidenceNote(session.getEvidence());
			if (tinyNote[0] != null) {
				note = note == null ? tinyNote[0] : note + " " + tinyNote[0];
			}
			String approximate = NetworkSession.approximateEvidenceNote(data);
			if (approximate != null) {
				note = note == null ? approximate : note + " " + approximate;
			}
			if (note != null) {
				notes.add(note);
			}
			data.put("notes", new JSONArray(notes));
			return ok("Evidence now: " + describeEvidence(session.getEvidence()) + "."
					+ (notes.isEmpty() ? "" : " " + String.join(" ", notes)), data, false);
		}
	}

	/** {@code clear_evidence}. */
	static final class ClearEvidence extends AbstractAction {
		ClearEvidence() {
			super("clear_evidence",
					"Removes evidence: from the listed nodes, or from every node when 'nodes' is omitted.",
					Schema.object().optional("nodes", Schema.strings("The nodes to clear; all when omitted")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			session.requireNetwork();
			List<String> nodes = args.optStrings("nodes");
			List<String> cleared = new ArrayList<String>();
			if (nodes == null) {
				cleared.addAll(session.getEvidence().keySet());
				session.clearEvidence();
			} else {
				// resolve labels to names first, so a bad name changes nothing
				List<String> names = new ArrayList<String>();
				for (String name : nodes) {
					names.add(session.node(name).getName());
				}
				for (String name : names) {
					if (session.removeEvidence(name)) {
						cleared.add(name);
					}
				}
			}
			JSONObject data = new JSONObject().put("cleared", new JSONArray(cleared)).put("evidence",
					evidenceJSON(session));
			return ok(cleared.isEmpty() ? "There was no evidence to clear."
					: "Cleared the evidence on " + cleared + ". Evidence now: "
							+ describeEvidence(session.getEvidence()) + ".", data, false);
		}
	}

	/** {@code query}. */
	static final class Query extends AbstractAction {
		Query() {
			super("query",
					"Computes posterior probabilities with exact inference (junction tree), given the "
							+ "session's evidence plus any 'evidence' passed here for this query only (a "
							+ "what-if that is not kept). Returns, for each target chance node, one "
							+ "probability per state, and the probability of the evidence. Always use these "
							+ "numbers; never estimate probabilities yourself.",
					Schema.object()
							.optional("targets", Schema.strings("The chance nodes to report; all when omitted"))
							.optional("evidence", Schema.anyObject("Extra findings for this query only, as in set_evidence")),
					true);
		}

		@Override
		protected ActionResult run(final NetworkSession session, Args args) throws ActionException {
			ProbabilisticNetwork net = session.requireNetwork();
			final Map<String, Finding> extra = parseEvidence(session, args.optObject("evidence"));
			List<String> targetNames = args.optStrings("targets");
			final List<TreeVariable> targets = new ArrayList<TreeVariable>();
			if (targetNames == null) {
				for (Node node : net.getNodes()) {
					if ("chance".equals(NetworkSession.typeOf(node))) {
						targets.add((TreeVariable) node);
					}
				}
			} else {
				for (String name : targetNames) {
					targets.add(StructureActions.chanceNode(session, name));
				}
			}
			final boolean compiledNow = !session.isCompiled();
			// compile first: it may drop conditional findings that no longer fit (#992)
			session.ensureCompiled();
			final List<String> notes = new ArrayList<String>(session.takeCompileNotes());
			final Map<String, Finding> used = new LinkedHashMap<String, Finding>(session.getEvidence());
			used.putAll(extra);
			JSONObject data = session.withEvidence(extra, new NetworkSession.Work<JSONObject>() {
				public JSONObject call() throws ActionException {
					JSONArray posteriors = new JSONArray();
					for (TreeVariable node : targets) {
						posteriors.put(posterior(session, node).put("states", new JSONArray(NetworkSession.states(node))));
					}
					// in an influence diagram this is P(evidence) with the decisions that have a finding
					// fixed and the others weighted uniformly, like the chance marginals (#935, #936)
					String tinyNote = session.evidenceNote();
					if (tinyNote != null) {
						notes.add(tinyNote);
					}
					return session.putProbabilityOfEvidence(new JSONObject().put("posteriors", posteriors));
				}
			});
			data.put("evidence", evidenceJSON(used));
			data.put("algorithm", ALGORITHM);
			data.put("compiledNow", compiledNow);
			List<String> defaults = session.nodesWithDefaultTables();
			data.put("defaultTables", new JSONArray(defaults));
			// an influence diagram with an undecided decision: say what P(evidence) assumes (#936)
			String pNote = session.probabilityOfEvidenceNote(used);
			if (pNote != null) {
				notes.add(pNote);
			}
			String approximate = NetworkSession.approximateEvidenceNote(data);
			if (approximate != null) {
				notes.add(approximate);
			}
			data.put("notes", new JSONArray(notes));
			return ok(summary(data, used) + (notes.isEmpty() ? "" : " " + String.join(" ", notes)) + (defaults.isEmpty() ? ""
					: " Warning: the tables of " + defaults + " are still defaults, so these numbers are not "
							+ "the model's yet."), data, false);
		}

		private static String end(JSONArray ends, int i) {
			JSONObject end = ends.getJSONObject(i);
			return end.getDouble("value") + ("exact".equals(end.getString("precision")) ? "" : " (approximate)");
		}

		/** "P(Flu = yes | Test = positive) = 0.161; ..." for up to three targets. */
		private static String summary(JSONObject data, Map<String, Finding> used) {
			JSONArray posteriors = data.getJSONArray("posteriors");
			String given = used.isEmpty() ? "" : " | " + describeEvidence(used);
			StringBuilder ret = new StringBuilder();
			for (int i = 0; i < Math.min(3, posteriors.length()); i++) {
				JSONObject posterior = posteriors.getJSONObject(i);
				if (ret.length() > 0) {
					ret.append("; ");
				}
				String approximate = "approximate".equals(posterior.optString("precision")) ? " (approximate)" : "";
				if (posterior.has("average")) {
					JSONArray ends = posterior.getJSONArray("nineOfTen"); // a number's bins would fill the summary
					ret.append(posterior.getString("node")).append(given).append(": average ").append(posterior.getDouble("average"))
							.append(approximate).append(", 9 of 10 from ").append(end(ends, 0)).append(" to ").append(end(ends, 1));
					continue;
				}
				ret.append("P(").append(posterior.getString("node")).append(given).append(") = ");
				JSONArray states = posterior.getJSONArray("states");
				JSONArray values = posterior.getJSONArray("probabilities");
				for (int s = 0; s < states.length(); s++) {
					ret.append(s == 0 ? "" : ", ").append(states.getString(s)).append(' ')
							.append(NetworkSession.round(values.getDouble(s)));
				}
				ret.append(approximate);
			}
			if (posteriors.length() > 3) {
				ret.append("; and ").append(posteriors.length() - 3).append(" more nodes");
			}
			return ret.length() == 0 ? "No chance nodes to report." : ret.append('.').toString();
		}
	}
}
