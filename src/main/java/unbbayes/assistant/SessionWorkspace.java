package unbbayes.assistant;

import java.util.Collections;

import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericPart;

/**
 * A {@link Workspace} on a {@link NetworkSession} (issue #488): reads and edits run on the
 * session directly, edits through the core's {@code batch} action.
 */
public class SessionWorkspace implements Workspace {

	private final NetworkSession session;
	private final ActionRegistry registry;
	private UndoableEdit lastApplied;

	/**
	 * @param session  the session, with a network
	 * @param registry the actions, usually {@link ActionRegistry#standard()}
	 */
	public SessionWorkspace(NetworkSession session, ActionRegistry registry) {
		this.session = session;
		this.registry = registry;
	}

	public NetworkSession getSession() {
		return session;
	}

	/** The session's network as .net text (#1724), or null if it has none. */
	@Override
	public String networkText() {
		return ConversationExport.netText(session.getNetwork());
	}

	/** Runs an action that a language model wrote: its tables must name their rows (#4387). */
	private ActionResult run(String action, JSONObject args) {
		boolean before = session.isNamedRowsOnly();
		session.setNamedRowsOnly(true);
		try {
			return registry.run(session, action, args);
		} finally {
			session.setNamedRowsOnly(before);
		}
	}

	public ActionResult read(String action, JSONObject args) {
		return run(action, args);
	}

	public ActionResult apply(JSONArray calls, String stepName) {
		JSONObject args = new JSONObject().put("actions", calls);
		if (stepName != null) {
			args.put("name", stepName);
		}
		ActionResult result = run("batch", args);
		lastApplied = result.isOk() ? session.getLastStep() : null;
		return result;
	}

	/**
	 * Runs {@link Workspace#show} with the core's actions on the session: clear_evidence,
	 * set_evidence, then query. The session keeps the evidence, as a window would.
	 */
	public ActionResult show(JSONObject args) {
		if (args.optBoolean("clear_all")) {
			ActionResult r = registry.run(session, "clear_evidence", new JSONObject());
			if (!r.isOk()) {
				return relabel(r);
			}
		} else if (args.optJSONArray("clear") != null && args.optJSONArray("clear").length() > 0) {
			ActionResult r = registry.run(session, "clear_evidence", new JSONObject().put("nodes", args.getJSONArray("clear")));
			if (!r.isOk()) {
				return relabel(r);
			}
		}
		JSONObject evidence = args.optJSONObject("evidence");
		if (evidence != null && evidence.length() > 0) {
			ActionResult r = registry.run(session, "set_evidence", new JSONObject().put("evidence", stateCase(evidence)));
			if (!r.isOk()) {
				return relabel(r);
			}
		}
		JSONObject query = new JSONObject();
		if (args.optJSONArray("targets") != null && args.getJSONArray("targets").length() > 0) {
			query.put("targets", args.getJSONArray("targets"));
		}
		ActionResult r = registry.run(session, "query", query);
		if (!r.isOk()) {
			return relabel(r);
		}
		JSONObject data = r.getData();
		return ActionResult.ok(Workspace.SHOW, "Shown: " + r.getSummary(), new JSONObject()
				.putOpt("units", units(session.getNetwork(), data.optJSONObject("evidence")))
				.put("evidence", data.optJSONObject("evidence")).put("posteriors", data.optJSONArray("posteriors"))
				.put("compiledNow", data.optBoolean("compiledNow")), false);
	}

	/** @return the units of the numbers with evidence: {@code {"Heat": "°C"}}; null if there are none (#3775) */
	public static JSONObject units(Network network, JSONObject evidence) {
		JSONObject ret = new JSONObject();
		for (String name : evidence == null ? Collections.<String>emptySet() : evidence.keySet()) {
			Node node = network.getNode(name);
			NumericPart part = node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getNumericPart() : null;
			if (part != null && part.getType() != null) { // a node with states can have a formula too, and no type
				ret.putOpt(name, part.getType().getUnit());
			}
		}
		return ret.length() == 0 ? null : ret;
	}

	/**
	 * The evidence with each state written as the node names it, so "YES" finds "yes", as the
	 * editor's show does (#719: the evaluation and the editor gave different results for the
	 * same call). Unknown nodes and states are left as they are, for set_evidence to report.
	 */
	JSONObject stateCase(JSONObject evidence) {
		JSONObject ret = new JSONObject();
		for (String name : evidence.keySet()) {
			Object value = evidence.get(name);
			unbbayes.prs.Node node = session.getNetwork() == null ? null : session.getNetwork().getNode(name);
			boolean not = value instanceof JSONObject && ((JSONObject) value).length() == 1 && ((JSONObject) value).opt("not") instanceof String;
			Object state = not ? ((JSONObject) value).get("not") : value; // "not this state" (#3775)
			if (node != null && state instanceof String) {
				for (int i = 0; i < node.getStatesSize(); i++) {
					if (node.getStateAt(i).equalsIgnoreCase((String) state)) {
						value = not ? new JSONObject().put("not", node.getStateAt(i)) : node.getStateAt(i);
						break;
					}
				}
			}
			ret.put(name, value instanceof Number ? new JSONObject().put("value", value) : value); // as in the editor
		}
		return ret;
	}

	/** A failed core action, reported as the show step's failure. */
	private static ActionResult relabel(ActionResult failed) {
		return ActionResult.failed(Workspace.SHOW, failed.getError());
	}

	public UndoableEdit lastApplied() {
		return lastApplied;
	}

	public boolean undo(UndoableEdit step) {
		return session.undoStep(step);
	}

	public boolean redo(UndoableEdit step) {
		return session.redoStep(step);
	}
}
