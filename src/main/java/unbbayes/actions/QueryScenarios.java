package unbbayes.actions;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * {@code query_scenarios} (issue #962): the desktop's multi-evidence scenarios
 * ({@code CSVMultiEvidenceIO}), one query per scenario with only that scenario's findings, in one
 * call. The session's own evidence is left out and not changed, so each row stands alone, as a
 * row of the desktop's CSV does. A scenario whose evidence is impossible gets an error entry
 * instead of failing the others.
 */
final class QueryScenarios extends AbstractAction {

	/** The most scenarios in one call, so one answer stays a few hundred KB at most. */
	static final int MAX_SCENARIOS = 1000;

	QueryScenarios() {
		super("query_scenarios",
				"Runs one query per scenario, each with only that scenario's findings (the session's "
						+ "evidence is left out and not changed), like the desktop's CSV evidence "
						+ "scenarios. Returns, per scenario, the posteriors of the targets and the "
						+ "probability of the evidence, or an error for a scenario whose evidence is "
						+ "impossible. At most " + MAX_SCENARIOS + " scenarios.",
				Schema.object()
						.required("scenarios",
								Schema.list("Each scenario's findings, as in set_evidence", Schema.anyObject("Findings")))
						.optional("targets", Schema.strings("The chance nodes to report; all when omitted")),
				true);
	}

	@Override
	protected ActionResult run(final NetworkSession session, Args args) throws ActionException {
		ProbabilisticNetwork net = session.requireNetwork();
		JSONArray scenarios = args.optArray("scenarios");
		if (scenarios == null) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "query_scenarios needs scenarios",
					"Give scenarios as a list of findings objects, e.g. [{\"Smoker\": \"yes\"}, {}].");
		}
		if (scenarios.length() > MAX_SCENARIOS) {
			throw new ActionException(ActionException.TOO_LARGE,
					scenarios.length() + " scenarios is more than the " + MAX_SCENARIOS + " one call takes",
					"Send them in parts of " + MAX_SCENARIOS + " or fewer.");
		}
		// read every scenario before running any, so a typo fails the call at once
		List<Map<String, Finding>> rows = new ArrayList<Map<String, Finding>>();
		for (int i = 0; i < scenarios.length(); i++) {
			Object row = scenarios.get(i);
			if (!(row instanceof JSONObject)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"scenario " + (i + 1) + " is not an object of findings");
			}
			rows.add(InferenceActions.parseEvidence(session, (JSONObject) row));
		}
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
		final JSONArray results = new JSONArray();
		final List<String> tinyNotes = new ArrayList<String>();	// P(evidence) too small for a number (#2916)
		final List<String> precisionNotes = new ArrayList<String>();	// P(evidence) is approximate (#2803)
		int impossible = 0;
		for (Map<String, Finding> row : rows) {
			try {
				results.put(session.withFindings(row, new NetworkSession.Work<JSONObject>() {
					public JSONObject call() throws ActionException {
						JSONArray posteriors = new JSONArray();
						for (TreeVariable node : targets) {
							posteriors.put(InferenceActions.posterior(session, node));
						}
						String tinyNote = session.tinyEvidenceNote();
						if (tinyNote != null) {
							tinyNotes.add("Scenario " + (results.length() + 1) + ": " + tinyNote);
						}
						JSONObject answer = session.putProbabilityOfEvidence(new JSONObject().put("posteriors", posteriors));
						String approximate = NetworkSession.approximateEvidenceNote(answer);
						if (approximate != null) {
							precisionNotes.add("Scenario " + (results.length() + 1) + ": " + approximate);
						}
						return answer;
					}
				}));
			} catch (ActionException e) {
				if (!ActionException.IMPOSSIBLE_EVIDENCE.equals(e.getCode())) {
					throw e;
				}
				impossible++;
				results.put(new JSONObject().put("error", e.getMessage()));
			}
		}
		JSONArray states = new JSONArray();
		for (TreeVariable node : targets) {
			states.put(new JSONObject().put("node", node.getName())
					.put("states", new JSONArray(NetworkSession.states(node))));
		}
		JSONObject data = new JSONObject().put("targets", states).put("scenarios", results);
		// an influence diagram: say what P(evidence) assumes in the scenarios that leave a decision
		// undecided (each scenario uses exactly its own findings); one note per distinct wording (#936)
		JSONArray notes = new JSONArray();
		List<String> noteTexts = new ArrayList<String>();
		for (Map<String, Finding> row : rows) {
			String note = session.probabilityOfEvidenceNote(row);
			if (note != null && !noteTexts.contains(note)) {
				noteTexts.add(note);
				notes.put(note);
			}
		}
		tinyNotes.addAll(precisionNotes);
		for (String note : tinyNotes) {
			noteTexts.add(note);
			notes.put(note);
		}
		data.put("notes", notes);
		return ok("Ran " + rows.size() + " scenario" + (rows.size() == 1 ? "" : "s")
				+ (impossible == 0 ? "." : "; " + impossible + " had impossible evidence.")
				+ (noteTexts.isEmpty() ? "" : " " + String.join(" ", noteTexts)), data, false);
	}
}
