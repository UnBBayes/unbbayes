package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.undo.NodeEdit;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Actions on conditional probability tables (issue #486): {@code get_cpt},
 * {@code set_cpt}, {@code set_cpt_noisy_or} (issue #721) and {@code suggest_cpt} (issue #919). A table is read and written as rows, one per configuration of the parents,
 * in the order {@link CptLayout} defines: the last listed parent varies fastest.
 */
public final class TableActions {

	private TableActions() {
	}

	/** Every action of this class, in the order a reference page lists them. */
	public static List<Action> all() {
		List<Action> ret = new ArrayList<Action>();
		ret.add(new GetCpt());
		ret.add(new SetCpt());
		ret.add(new SetCptNoisyOr());
		ret.add(new SuggestCpt());
		return ret;
	}

	/** The table of a chance node as JSON; shared by get_cpt and set_cpt's result. */
	static JSONObject tableJSON(NetworkSession session, CptLayout layout) {
		return tableJSON(session, layout, null);
	}

	/**
	 * The table of a chance node as JSON, with the given values instead of the stored ones when
	 * {@code suggested} is not null (suggest_cpt's result: a table that was not written).
	 *
	 * @param suggested one array per row in {@link CptLayout}'s order, or null for the stored table
	 */
	static JSONObject tableJSON(NetworkSession session, CptLayout layout, double[][] suggested) {
		Node node = layout.getNode();
		JSONObject ret = new JSONObject();
		ret.put("node", node.getName());
		ret.put("states", new JSONArray(NetworkSession.states(node)));
		ret.put("parents", new JSONArray(NetworkSession.names(layout.getParents())));
		JSONObject parentStates = new JSONObject();
		for (Node parent : layout.getParents()) {
			parentStates.put(parent.getName(), new JSONArray(NetworkSession.states(parent)));
		}
		ret.put("parentStates", parentStates);
		JSONArray rows = new JSONArray();
		for (int r = 0; r < layout.getRowCount(); r++) {
			JSONArray values = new JSONArray();
			for (int s = 0; s < layout.getStateCount(); s++) {
				values.put(suggested == null ? NetworkSession.decimal(layout.get(r, s))
						: NetworkSession.decimal((float) suggested[r][s]));
			}
			rows.put(new JSONObject().put("given", layout.configuration(r)).put("probabilities", values));
		}
		ret.put("rows", rows);
		ret.put("defaultTable", session.hasDefaultTable(node));
		return ret;
	}

	/**
	 * Writes a whole table, row by row, as one undoable edit, and clears the node's default flag.
	 * Shared by set_cpt and set_cpt_noisy_or.
	 *
	 * @param values one array per row, in {@link CptLayout}'s order, one value per state
	 */
	static void write(NetworkSession session, CptLayout layout, double[][] values) throws ActionException {
		Node node = layout.getNode();
		NodeEdit.State before = NodeEdit.capture(session.requireNetwork(), node);
		for (int r = 0; r < values.length; r++) {
			for (int s = 0; s < values[r].length; s++) {
				layout.set(r, s, (float) values[r][s]);
			}
		}
		boolean wasDefault = session.hasDefaultTable(node);
		session.markTableSet(node);
		javax.swing.undo.UndoableEdit edit = NodeEdit.between(before,
				StructureActions.RESOURCES.getString("setTableEdit"), null, session.refreshHook());
		session.record(edit == null ? null : new DefaultFlagEdit(edit, session, node, wasDefault));
	}

	/**
	 * A table edit whose undo also gives back the node's "default table" flag, and whose redo
	 * takes it away again (or keeps it, after a partial set_cpt that left rows nobody gave), so
	 * describe_network and check_network still ask for a table put back by Undo.
	 */
	static final class DefaultFlagEdit extends javax.swing.undo.AbstractUndoableEdit {
		private static final long serialVersionUID = 1L;
		private final javax.swing.undo.UndoableEdit table;
		private final transient NetworkSession session;
		private final transient Node node;
		private final boolean defaultBefore;
		private boolean defaultAfter;

		DefaultFlagEdit(javax.swing.undo.UndoableEdit table, NetworkSession session, Node node, boolean defaultBefore) {
			this.table = table;
			this.session = session;
			this.node = node;
			this.defaultBefore = defaultBefore;
		}

		@Override
		public void undo() {
			super.undo();
			defaultAfter = session.hasDefaultTable(node); // read now: a partial set_cpt may have kept it
			table.undo();
			flag(defaultBefore);
		}

		@Override
		public void redo() {
			super.redo();
			table.redo();
			flag(defaultAfter);
		}

		private void flag(boolean isDefault) {
			if (isDefault) {
				session.markDefaultTable(node);
			} else {
				session.markTableSet(node);
			}
		}

		@Override
		public String getPresentationName() {
			return table.getPresentationName();
		}
	}

	/** {@code get_cpt}. */
	static final class GetCpt extends AbstractAction {
		GetCpt() {
			super("get_cpt",
					"Reads the conditional probability table of a chance node: one row per combination "
							+ "of its parents' states (the last listed parent varies fastest), each with one "
							+ "probability per state of the node. Says whether it is still a default table.",
					Schema.object().required("node", Schema.string("The chance node")), true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNode node = StructureActions.chanceNode(session, args.string("node"));
			CptLayout layout = new CptLayout(node);
			return ok("The table of " + node.getName() + " has " + layout.getRowCount() + " row"
					+ (layout.getRowCount() == 1 ? "" : "s") + ".", tableJSON(session, layout), false);
		}
	}

	/**
	 * The arguments of set_cpt, shared with suggest_cpt.
	 *
	 * @param partial whether to offer 'partial' (set_cpt only: a suggestion is a whole table)
	 */
	static Schema cptSchema(boolean partial) {
		Schema ret = Schema.object().required("node", Schema.string("The chance node"))
				.optional("probabilities", Schema.list(
						"Numbers (no parents) or one list of numbers per row, in get_cpt's order",
						new JSONObject()))
				.optional("rows", Schema.list("Rows keyed by the parents' states",
						new JSONObject().put("type", "object")
								.put("properties", new JSONObject()
										.put("given", Schema.anyObject("Parent name to state name"))
										.put("probabilities", Schema.list("One number per state",
												new JSONObject().put("type", "number"))))
								.put("required", new JSONArray().put("given").put("probabilities"))))
				.optional("normalize", Schema.bool("Divide each row by its sum instead of refusing rows that do not sum to 1"));
		return partial ? ret.optional("partial", Schema.bool("With 'rows': change only the rows given, keep the others")) : ret;
	}

	/** {@code set_cpt}. */
	static final class SetCpt extends AbstractAction {
		SetCpt() {
			super("set_cpt",
					"Sets the whole conditional probability table of a chance node. Give either "
							+ "'probabilities' (for a node without parents, one number per state; otherwise "
							+ "one list per row in get_cpt's row order) or 'rows' (each with 'given', the "
							+ "parents' states, and 'probabilities'; every combination exactly once). Each row "
							+ "must sum to 1 unless 'normalize' is true. With 'rows' and 'partial': true, only the "
							+ "rows given change and the others keep their values: use it to write one row at a "
							+ "time as the user answers. Use only numbers the user gave or agreed to: to "
							+ "offer your own, run them through suggest_cpt first and ask.",
					cptSchema(true),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNode node = StructureActions.chanceNode(session, args.string("node"));
			CptLayout layout = new CptLayout(node);
			boolean normalize = args.optBoolean("normalize", false);
			JSONArray probabilities = args.optArray("probabilities");
			JSONArray rows = args.optArray("rows");
			if ((probabilities == null) == (rows == null)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"set_cpt needs exactly one of 'probabilities' and 'rows'");
			}
			boolean partial = args.optBoolean("partial", false);
			if (partial && rows == null) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "'partial' works with 'rows' only",
						"Give the rows to change as 'rows', each with 'given' and 'probabilities'.");
			}
			double[][] values = probabilities != null ? fromProbabilities(layout, probabilities)
					: fromRows(layout, rows, partial);
			boolean wasDefault = session.hasDefaultTable(node);
			boolean[] given = new boolean[values.length];
			for (int r = 0; r < values.length; r++) {
				given[r] = values[r] != null;
				if (values[r] == null) { // partial: this row keeps its values
					values[r] = new double[layout.getStateCount()];
					for (int s = 0; s < values[r].length; s++) {
						values[r][s] = layout.get(r, s);
					}
				}
			}
			checkAndNormalize(layout, values, normalize);

			write(session, layout, values);
			if (partial && wasDefault && someRowStillUniform(layout, given)) {
				session.markDefaultTable(node); // rows nobody gave yet: still ask for them
			}
			int count = 0;
			for (boolean g : given) {
				count += g ? 1 : 0;
			}
			return ok((partial ? "Set " + count + " of the " + layout.getRowCount() + " rows of " : "Set the table of ")
					+ node.getName() + (partial ? "." : " (" + layout.getRowCount() + " row"
							+ (layout.getRowCount() == 1 ? "" : "s") + ")."),
					tableJSON(session, layout), true);
		}

		/**
		 * True if a row not given in this call still holds the uniform default, so a table filled
		 * one row at a time stays flagged as a default until every row has been answered (a row the
		 * user really wants uniform keeps the flag: a harmless warning).
		 */
		private static boolean someRowStillUniform(CptLayout layout, boolean[] given) {
			for (int r = 0; r < given.length; r++) {
				if (given[r]) {
					continue;
				}
				boolean uniform = true;
				for (int s = 1; s < layout.getStateCount(); s++) {
					uniform &= Math.abs(layout.get(r, s) - layout.get(r, 0)) < 1e-6;
				}
				if (uniform) {
					return true;
				}
			}
			return false;
		}

		/** Reads the 'probabilities' form into one array per row. */
		private static double[][] fromProbabilities(CptLayout layout, JSONArray probabilities) throws ActionException {
			int rows = layout.getRowCount();
			// a flat list is accepted for a node without parents
			if (rows == 1 && probabilities.length() > 0 && !(probabilities.get(0) instanceof JSONArray)) {
				return new double[][] { row(layout, probabilities, "probabilities") };
			}
			if (probabilities.length() != rows) {
				throw new ActionException(ActionException.INVALID_TABLE,
						layout.getNode().getName() + " needs " + rows + " rows; 'probabilities' has " + probabilities.length(),
						rows == 1 ? "Give one number per state." : "Give one list per combination of "
								+ NetworkSession.names(layout.getParents()) + "; see get_cpt for the order.");
			}
			double[][] ret = new double[rows][];
			for (int r = 0; r < rows; r++) {
				Object item = probabilities.get(r);
				if (!(item instanceof JSONArray)) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"probabilities[" + r + "] must be a list of numbers, one per state");
				}
				ret[r] = row(layout, (JSONArray) item, "probabilities[" + r + "]");
			}
			return ret;
		}

		/**
		 * Reads the 'rows' form, checking no configuration appears twice and, unless
		 * {@code partial}, that every one appears; a row not given is null.
		 */
		private static double[][] fromRows(CptLayout layout, JSONArray rows, boolean partial) throws ActionException {
			double[][] ret = new double[layout.getRowCount()][];
			for (int i = 0; i < rows.length(); i++) {
				Object item = rows.get(i);
				if (!(item instanceof JSONObject) || !(((JSONObject) item).opt("probabilities") instanceof JSONArray)) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"rows[" + i + "] must be an object with 'given' and 'probabilities'");
				}
				JSONObject row = (JSONObject) item;
				JSONObject given = row.optJSONObject("given");
				Map<String, String> configuration = new HashMap<String, String>();
				if (given != null) {
					for (Iterator<String> keys = given.keys(); keys.hasNext();) {
						String parent = keys.next();
						configuration.put(parent, String.valueOf(given.get(parent)));
					}
				}
				int index = layout.rowOf(configuration);
				if (ret[index] != null) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"rows[" + i + "] repeats " + layout.describeRow(index));
				}
				ret[index] = row(layout, row.getJSONArray("probabilities"), "rows[" + i + "].probabilities");
			}
			for (int r = 0; r < ret.length && !partial; r++) {
				if (ret[r] == null) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"no row given for " + layout.describeRow(r), "Give every combination of the parents' states.");
				}
			}
			return ret;
		}

		/** One row of numbers, one per state. */
		private static double[] row(CptLayout layout, JSONArray numbers, String where) throws ActionException {
			if (numbers.length() != layout.getStateCount()) {
				throw new ActionException(ActionException.INVALID_TABLE,
						where + " has " + numbers.length() + " numbers; " + layout.getNode().getName() + " has "
								+ layout.getStateCount() + " states",
						"Give one number per state, in this order: " + NetworkSession.states(layout.getNode()) + ".");
			}
			double[] ret = new double[numbers.length()];
			for (int s = 0; s < ret.length; s++) {
				ret[s] = Args.number(numbers.get(s), where + "[" + s + "]");
			}
			return ret;
		}

		/** Refuses negative values and rows not summing to 1, or normalises them. */
		private static void checkAndNormalize(CptLayout layout, double[][] values, boolean normalize)
				throws ActionException {
			for (int r = 0; r < values.length; r++) {
				double sum = 0;
				for (double value : values[r]) {
					if (value < 0) {
						throw new ActionException(ActionException.INVALID_TABLE,
								"a probability in " + layout.describeRow(r) + " is negative");
					}
					sum += value;
				}
				if (normalize) {
					if (!(sum > 0)) {
						throw new ActionException(ActionException.INVALID_TABLE,
								layout.describeRow(r) + " is all zeros and cannot be normalised");
					}
					for (int s = 0; s < values[r].length; s++) {
						values[r][s] /= sum;
					}
				} else if (Math.abs(sum - 1) > CptLayout.SUM_TOLERANCE) {
					throw new ActionException(ActionException.INVALID_TABLE,
							layout.describeRow(r) + " sums to " + NetworkSession.round(sum) + ", not 1",
							"Fix the numbers, or pass normalize: true to divide each row by its sum.");
				}
			}
		}
	}

	/**
	 * {@code suggest_cpt} (issue #919): checks a whole table the assistant wants to suggest and
	 * returns it, without writing anything. When it builds a network for the user, the assistant
	 * asks for the table numbers but offers its own suggestion; running the suggestion through
	 * this action checks it against the node (rows, states, sums) and makes its numbers tool
	 * output, so the number check doesn't flag them. The user then accepts or changes them, and
	 * the agreed numbers are written with set_cpt.
	 */
	static final class SuggestCpt extends AbstractAction {
		SuggestCpt() {
			super("suggest_cpt",
					"Checks a table you want to suggest to the user and returns it, without changing the "
							+ "network. Same arguments as set_cpt (the whole table). Use it to offer numbers "
							+ "before asking the user to accept or change them; then write the agreed numbers "
							+ "with set_cpt.",
					cptSchema(false), true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNode node = StructureActions.chanceNode(session, args.string("node"));
			CptLayout layout = new CptLayout(node);
			boolean normalize = args.optBoolean("normalize", false);
			JSONArray probabilities = args.optArray("probabilities");
			JSONArray rows = args.optArray("rows");
			if ((probabilities == null) == (rows == null)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"suggest_cpt needs exactly one of 'probabilities' and 'rows'");
			}
			double[][] values = probabilities != null ? SetCpt.fromProbabilities(layout, probabilities)
					: SetCpt.fromRows(layout, rows, false);
			SetCpt.checkAndNormalize(layout, values, normalize);
			JSONObject table = tableJSON(session, layout, values);
			table.put("suggested", true);
			return ok("A suggestion for the table of " + node.getName() + ", not set: show it to the user, ask "
					+ "them to accept or change it, then call set_cpt with the numbers they agree to.", table, false);
		}
	}

	/**
	 * {@code set_cpt_noisy_or} (issue #721): fills a whole table from one number per cause and a
	 * leak, so a node with many parents needs a handful of answers instead of one per row.
	 * <p>
	 * The node has two states; {@code state} is the one that means "the effect is present". Each
	 * cause is a parent in one of its states, with the probability of the effect when that cause
	 * is the only one present (every other parent in a state no cause lists). That is the number a
	 * person can answer ("out of 100 patients with only flu, how many have a fever?"), and it
	 * includes the leak: the parametrisation of Henrion (1989). The leak is the probability of the
	 * effect when no cause is present. Each cause then fails to produce the effect on its own with
	 * {@code q = (1 - p) / (1 - leak)}, and in a row where the causes {@code C} are present
	 * <pre>
	 * P(state | row) = 1 - (1 - leak) * product of q over C
	 * </pre>
	 * so the row where only one cause is present gets exactly that cause's number, and the row
	 * with no cause gets the leak. Every parent must be listed at least once and keep at least one
	 * state no cause lists (its "absent" state); a parent may list several states, each its own
	 * cause (the generalised noisy-OR of a parent with more than two states). The core's
	 * Noisy-MAX plug-in ({@code SimpleICICPTConverter}) does the same for many-state effects in
	 * the editor; this action needs no plug-in and is undone like set_cpt.
	 */
	static final class SetCptNoisyOr extends AbstractAction {
		SetCptNoisyOr() {
			super("set_cpt_noisy_or",
					"Fills the whole table of a two-state chance node with noisy-OR, from one number per cause "
							+ "and a leak, instead of one row at a time: use it for a node with many parents. "
							+ "'state' is the node's state that means the effect is present (e.g. 'yes'). Each "
							+ "cause is a parent in one state with 'probability': the chance of the effect when "
							+ "that cause is the only one present (\"out of 100 cases with only this cause, on "
							+ "how many is the effect present?\"). 'leak' is the chance of the effect when no "
							+ "cause is present (default 0). Every parent needs a cause. Use only numbers the "
							+ "user gave or agreed to.",
					Schema.object().required("node", Schema.string("The chance node, with two states"))
							.required("state", Schema.string("The node's state that means the effect is present"))
							.required("causes", Schema.list("One per cause: a parent in one state",
									new JSONObject().put("type", "object")
											.put("properties", new JSONObject()
													.put("parent", Schema.string("The parent"))
													.put("state", Schema.string("The parent's state that is the cause, e.g. 'yes'"))
													.put("probability", Schema.number(
															"Chance of the effect when this is the only cause present")))
											.put("required", new JSONArray().put("parent").put("state").put("probability"))))
							.optional("leak", Schema.number("Chance of the effect when no cause is present (default 0)")),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNode node = StructureActions.chanceNode(session, args.string("node"));
			CptLayout layout = new CptLayout(node);
			if (layout.getStateCount() != 2) {
				throw new ActionException(ActionException.INVALID_TABLE,
						node.getName() + " has " + layout.getStateCount() + " states; noisy-OR needs two",
						"Use set_cpt for this node.");
			}
			if (layout.getParents().isEmpty()) {
				throw new ActionException(ActionException.INVALID_TABLE, node.getName() + " has no parents",
						"Use set_cpt with one number per state.");
			}
			int present = NetworkSession.stateIndex(node, args.string("state"));
			double leak = args.optNumber("leak", 0);
			if (leak < 0 || leak >= 1) {
				throw new ActionException(ActionException.INVALID_TABLE,
						"leak must be at least 0 and below 1, not " + NetworkSession.round(leak));
			}
			double[][] fails = causes(session, layout, args, leak); // [parent][state]: 1 when not a cause

			int parents = layout.getParents().size();
			double[][] values = new double[layout.getRowCount()][2];
			for (int r = 0; r < values.length; r++) {
				double none = 1 - leak;
				for (int i = parents - 1, rest = r; i >= 0; i--) { // the last parent varies fastest
					int states = layout.getParents().get(i).getStatesSize();
					none *= fails[i][rest % states];
					rest /= states;
				}
				values[r][present] = 1 - none;
				values[r][1 - present] = none;
			}
			write(session, layout, values);
			return ok("Set the table of " + node.getName() + " (" + values.length + " rows) with noisy-OR from "
					+ args.optArray("causes").length() + " cause" + (args.optArray("causes").length() == 1 ? "" : "s")
					+ (leak > 0 ? " and a leak" : "") + ".", tableJSON(session, layout), true);
		}

		/**
		 * Reads 'causes' into, for each parent in the layout's order and each of its states, the
		 * probability that the cause alone does not produce the effect: 1 for a state no cause lists.
		 */
		private static double[][] causes(NetworkSession session, CptLayout layout, Args args, double leak) throws ActionException {
			JSONArray causes = args.optArray("causes");
			if (causes == null || causes.length() == 0) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "set_cpt_noisy_or needs 'causes'",
						"Give one cause per parent: {\"parent\": ..., \"state\": ..., \"probability\": ...}.");
			}
			List<Node> parents = layout.getParents();
			double[][] ret = new double[parents.size()][];
			int[] listed = new int[parents.size()];
			boolean[][] seen = new boolean[parents.size()][]; // a repeat can't be told by value
			for (int i = 0; i < parents.size(); i++) {
				ret[i] = new double[parents.get(i).getStatesSize()];
				Arrays.fill(ret[i], 1);
				seen[i] = new boolean[ret[i].length];
			}
			for (int c = 0; c < causes.length(); c++) {
				Object item = causes.get(c);
				if (!(item instanceof JSONObject)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							"causes[" + c + "] must be an object with 'parent', 'state' and 'probability'");
				}
				JSONObject cause = (JSONObject) item;
				String where = "causes[" + c + "]";
				String name = cause.optString("parent", "");
				int p = name.isEmpty() ? -1 : parents.indexOf(session.node(name));
				if (p < 0) {
					throw new ActionException(ActionException.INVALID_TABLE,
							where + ": " + cause.optString("parent", "(none)") + " is not a parent of "
									+ layout.getNode().getName(),
							"The parents are " + NetworkSession.names(parents) + ".");
				}
				int s = NetworkSession.stateIndex(parents.get(p), cause.optString("state", ""));
				if (seen[p][s]) {
					throw new ActionException(ActionException.INVALID_TABLE,
							where + " repeats " + parents.get(p).getName() + "=" + cause.optString("state"));
				}
				seen[p][s] = true;
				double probability = Args.number(cause.opt("probability"), where + ".probability");
				if (probability < leak || probability > 1) {
					throw new ActionException(ActionException.INVALID_TABLE,
							where + ".probability is " + NetworkSession.round(probability)
									+ (probability > 1 ? ", above 1" : ", below the leak " + NetworkSession.round(leak)),
							"A cause's number includes the leak: it is the chance of the effect when that cause "
									+ "is the only one present, so it is between the leak and 1.");
				}
				ret[p][s] = (1 - probability) / (1 - leak);
				listed[p]++;
			}
			for (int p = 0; p < parents.size(); p++) {
				if (listed[p] == 0) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"no cause given for " + parents.get(p).getName(),
							"Give every parent a cause, with the probability of the effect when it is the only one present.");
				}
				if (listed[p] == parents.get(p).getStatesSize()) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"every state of " + parents.get(p).getName() + " is a cause",
							"Leave out the state in which " + parents.get(p).getName() + " is absent (e.g. 'no').");
				}
			}
			return ret;
		}
	}
}
