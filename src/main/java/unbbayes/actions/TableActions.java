package unbbayes.actions;

import java.util.ArrayList;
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
 * Actions on conditional probability tables (issue #486): {@code get_cpt} and
 * {@code set_cpt}. A table is read and written as rows, one per configuration of the parents,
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
		return ret;
	}

	/** The table of a chance node as JSON; shared by get_cpt and set_cpt's result. */
	static JSONObject tableJSON(NetworkSession session, CptLayout layout) {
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
				values.put(NetworkSession.decimal(layout.get(r, s)));
			}
			rows.put(new JSONObject().put("given", layout.configuration(r)).put("probabilities", values));
		}
		ret.put("rows", rows);
		ret.put("defaultTable", session.hasDefaultTable(node));
		return ret;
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

	/** {@code set_cpt}. */
	static final class SetCpt extends AbstractAction {
		SetCpt() {
			super("set_cpt",
					"Sets the whole conditional probability table of a chance node. Give either "
							+ "'probabilities' (for a node without parents, one number per state; otherwise "
							+ "one list per row in get_cpt's row order) or 'rows' (each with 'given', the "
							+ "parents' states, and 'probabilities'; every combination exactly once). Each row "
							+ "must sum to 1 unless 'normalize' is true. For the user's own model, use only numbers "
							+ "the user gave or agreed to; for an example network the user asked you to build, "
							+ "realistic values are fine if you say they are illustrative.",
					Schema.object().required("node", Schema.string("The chance node"))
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
							.optional("normalize", Schema.bool("Divide each row by its sum instead of refusing rows that do not sum to 1")),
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
			double[][] values = probabilities != null ? fromProbabilities(layout, probabilities)
					: fromRows(layout, rows);
			checkAndNormalize(layout, values, normalize);

			NodeEdit.State before = NodeEdit.capture(session.requireNetwork(), node);
			for (int r = 0; r < values.length; r++) {
				for (int s = 0; s < values[r].length; s++) {
					layout.set(r, s, (float) values[r][s]);
				}
			}
			session.markTableSet(node);
			session.record(NodeEdit.between(before, StructureActions.RESOURCES.getString("setTableEdit"), null,
					session.refreshHook()));
			return ok("Set the table of " + node.getName() + " (" + layout.getRowCount() + " row"
					+ (layout.getRowCount() == 1 ? "" : "s") + ").", tableJSON(session, layout), true);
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

		/** Reads the 'rows' form, checking every configuration appears exactly once. */
		private static double[][] fromRows(CptLayout layout, JSONArray rows) throws ActionException {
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
			for (int r = 0; r < ret.length; r++) {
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
}
