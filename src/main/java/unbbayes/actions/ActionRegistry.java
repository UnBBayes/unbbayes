package unbbayes.actions;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The actions a client can call, by name, and the one way to run them (issue #486).
 * <p>
 * {@link #standard()} has every core action, and the learning actions when the Learning
 * plug-in is on the class path ({@link LearningActions}, #1088). Plug-ins and clients can {@link #register} more
 * (the plan's section 3: plug-ins bring their own actions). {@link #run} never throws: it
 * returns a failed {@link ActionResult} instead, so a client (the MCP server, the assistant)
 * can hand any outcome straight back to a model.
 * <p>
 * Example:
 * <pre>
 * ActionRegistry actions = ActionRegistry.standard();
 * NetworkSession session = new NetworkSession();
 * actions.run(session, "new_network", new JSONObject().put("name", "Flu"));
 * actions.run(session, "add_node", new JSONObject().put("name", "Flu").put("states", new JSONArray().put("yes").put("no")));
 * ActionResult r = actions.run(session, "query", null);
 * </pre>
 */
public class ActionRegistry {

	private final Map<String, Action> actions = new LinkedHashMap<String, Action>();

	/** An empty registry. */
	public ActionRegistry() {
	}

	/** A registry with every core action, and {@code batch}. */
	public static ActionRegistry standard() {
		ActionRegistry ret = new ActionRegistry();
		for (Action action : NetworkActions.all()) {
			ret.register(action);
		}
		for (Action action : StructureActions.all()) {
			ret.register(action);
		}
		for (Action action : TableActions.all()) {
			ret.register(action);
		}
		for (Action action : InferenceActions.all()) {
			ret.register(action);
		}
		for (Action action : AnalysisActions.all()) {
			ret.register(action);
		}
		for (Action action : CheckActions.all()) {
			ret.register(action);
		}
		for (Action action : HistoryActions.all()) {
			ret.register(action);
		}
		// load_data, learn_network and fit_cpts, only when a learner is on the class path (#1088, D2)
		DataLearner learner = LearningActions.findLearner();
		if (learner != null) {
			for (Action action : LearningActions.all(learner)) {
				ret.register(action);
			}
		}
		ret.register(new Batch(ret));
		return ret;
	}

	/**
	 * A registry with every core action except {@code removed}, and a {@code batch} bound to it,
	 * so no call, not even one inside a batch, can reach a removed action (#749). The web
	 * service removes the file and undo actions this way. Names that are not core actions are
	 * ignored; {@code batch} itself cannot be removed.
	 *
	 * @param removed the names of the actions to leave out
	 */
	public static ActionRegistry standardWithout(Set<String> removed) {
		return without(standard(), removed);
	}

	/**
	 * A registry with every action of {@code full} except {@code removed}, and a {@code batch} bound to it, so no
	 * call, not even one inside a batch, can reach a removed action (#749). {@link #standardWithout(Set)} is this
	 * applied to {@link #standard()}; a program that adds actions of its own (a learner, #2188) filters its own
	 * registry the same way. {@code full} is not changed.
	 *
	 * @param full    the registry to start from
	 * @param removed the names of the actions to leave out; {@code batch} itself cannot be removed
	 */
	public static ActionRegistry without(ActionRegistry full, Set<String> removed) {
		ActionRegistry ret = new ActionRegistry();
		for (Action action : full.getActions()) {
			if (!"batch".equals(action.getName()) && !removed.contains(action.getName())) {
				ret.register(action);
			}
		}
		ret.register(new Batch(ret));
		return ret;
	}

	/**
	 * Adds an action.
	 *
	 * @throws IllegalArgumentException if an action with the same name is already registered
	 */
	public void register(Action action) {
		if (actions.containsKey(action.getName())) {
			throw new IllegalArgumentException("already registered: " + action.getName());
		}
		actions.put(action.getName(), action);
	}

	/** The action named {@code name}, or null. */
	public Action get(String name) {
		return actions.get(name);
	}

	/** Every action, in registration order. */
	public Collection<Action> getActions() {
		return Collections.unmodifiableCollection(actions.values());
	}

	/**
	 * Tool definitions for every action, as MCP's {@code tools/list} lists them:
	 * {@code [{"name", "description", "inputSchema"}, ...]}.
	 */
	public JSONArray toolDefinitions() {
		JSONArray ret = new JSONArray();
		for (Action action : actions.values()) {
			ret.put(new JSONObject().put("name", action.getName()).put("description", action.getDescription())
					.put("inputSchema", action.getInputSchema()));
		}
		return ret;
	}

	/**
	 * Runs an action on a session. Never throws: invalid arguments, failures and bugs come
	 * back as a failed result ({@link ActionException#INTERNAL} for unexpected exceptions).
	 *
	 * @param session the session; the call synchronises on it
	 * @param name    the action's name
	 * @param args    the arguments; null for none
	 */
	public ActionResult run(NetworkSession session, String name, JSONObject args) {
		Action action = actions.get(name);
		if (action == null) {
			return ActionResult.failed(name, new ActionException(ActionException.UNKNOWN_ACTION,
					"no action named " + name, "The actions are " + actions.keySet() + "."));
		}
		synchronized (session) {
			// the session gives back its flags and evidence if the call fails, and ties what a
			// successful call did to them to its undo step (#810)
			ActionResult ret = null;
			session.beginCall();
			try {
				session.takeNotes(); // none left over from a call that failed
				ret = action.execute(session, new Args(name, args)).withNotes(session.takeNotes());
			} catch (ActionException e) {
				ret = ActionResult.failed(name, e);
			} catch (RuntimeException e) {
				// a bug, or a core method that failed in a way the checks did not foresee
				ret = ActionResult.failed(name, new ActionException(ActionException.INTERNAL,
						e.getClass().getSimpleName() + ": " + NetworkSession.describe(e), null, e));
			} finally {
				session.endCall(ret != null && ret.isOk());
			}
			return ret;
		}
	}

	/**
	 * {@code batch}: several actions as one undo step, all or nothing. The assistant applies a
	 * group of accepted proposals this way (section 4.4 of the plan).
	 */
	static final class Batch extends AbstractAction {
		private final ActionRegistry registry;

		Batch(ActionRegistry registry) {
			super("batch",
					"Runs several actions in order as one step: if one fails, the edits made by the "
							+ "earlier ones are taken back and nothing changes; if all succeed, one undo "
							+ "takes them all back. Use it to build a small network in one call. Evidence "
							+ "set inside a batch is kept only if the batch succeeds.",
					Schema.object()
							.required("actions", Schema.list("The calls, in order",
									new JSONObject().put("type", "object")
											.put("properties", new JSONObject()
													.put("action", Schema.string("An action's name"))
													.put("args", Schema.anyObject("Its arguments")))
											.put("required", new JSONArray().put("action"))))
							.optional("name", Schema.string("The undo step's name, e.g. \"Build the flu model\"")),
					false);
			this.registry = registry;
		}

		/**
		 * The arguments of the batch that takes a batch back (#1210): the inner inverses in
		 * reverse order, so the last change is undone first. A batch cannot hold a batch, so an
		 * inner inverse that is itself a batch (remove_node's, for one) contributes its own calls,
		 * in its own order.
		 *
		 * @param inverses each inner action's inverse, in the order the actions ran; none null
		 * @param stepName the batch's name, or null
		 */
		static JSONObject invertBatch(List<JSONObject> inverses, String stepName) {
			JSONArray calls = new JSONArray();
			for (int i = inverses.size() - 1; i >= 0; i--) {
				JSONObject inverse = inverses.get(i);
				if ("batch".equals(inverse.getString("action"))) {
					JSONArray inner = inverse.getJSONObject("args").getJSONArray("actions");
					for (int c = 0; c < inner.length(); c++) {
						calls.put(inner.get(c));
					}
				} else {
					calls.put(inverse);
				}
			}
			JSONObject ret = new JSONObject().put("actions", calls);
			return stepName == null ? ret : ret.put("name", "Undo: " + stepName);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			JSONArray calls = args.optArray("actions");
			if (calls == null || calls.length() == 0) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "batch needs a non-empty 'actions' list");
			}
			if (session.isGroupOpen()) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "a batch cannot run inside another batch");
			}
			// check the shape of every call before running any
			List<String> names = new ArrayList<String>();
			List<JSONObject> callArgs = new ArrayList<JSONObject>();
			for (int i = 0; i < calls.length(); i++) {
				JSONObject call = calls.optJSONObject(i);
				String name = call == null ? null : call.optString("action", null);
				if (name == null || registry.get(name) == null || "batch".equals(name)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							"actions[" + i + "] must name an action other than batch",
							"The actions are " + registry.actions.keySet() + ".");
				}
				if ("new_network".equals(name) || "open_network".equals(name) || "undo".equals(name)
						|| "redo".equals(name)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							name + " cannot run inside a batch", "Call it on its own, before the batch.");
				}
				names.add(name);
				callArgs.add(call.optJSONObject("args"));
			}
			String stepName = args.optString("name");
			Map<String, Finding> evidenceBefore = new LinkedHashMap<String, Finding>(session.getEvidence());
			session.beginGroup(stepName == null ? StructureActions.RESOURCES.getString("batchEdit") : stepName);
			JSONArray results = new JSONArray();
			boolean undoable = false;
			// each inner result's inverse, in the order the calls ran; null once one has none (#1210)
			List<JSONObject> inverses = new ArrayList<JSONObject>();
			boolean invertible = true;
			for (int i = 0; i < names.size(); i++) {
				ActionResult result = registry.run(session, names.get(i), callArgs.get(i));
				if (!result.isOk()) {
					session.cancelGroup();
					session.clearEvidence();
					for (Map.Entry<String, Finding> entry : evidenceBefore.entrySet()) {
						session.putEvidence(entry.getKey(), entry.getValue());
					}
					ActionException cause = result.getError();
					throw new ActionException(cause.getCode(), "actions[" + i + "] (" + names.get(i)
							+ ") failed, so nothing was changed: " + cause.getMessage(), cause.getHint(), cause);
				}
				undoable |= result.isUndoable();
				results.put(result.toJSON());
				invertible &= result.getInverse() != null;
				inverses.add(result.getInverse());
			}
			session.endGroup();
			ActionResult ran = ok("Ran " + names.size() + " actions as one step.",
					new JSONObject().put("results", results), undoable);
			return invertible ? ran.withInverse("batch", invertBatch(inverses, stepName)) : ran;
		}
	}
}
