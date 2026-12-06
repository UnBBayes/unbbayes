package unbbayes.actions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.undo.NodeEdit;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Actions on conditional probability tables (issue #486): {@code get_cpt}, {@code set_cpt}
 * and {@code set_cpt_from_counts}. A table is read and written as rows, one per configuration
 * of the parents, in the order {@link CptLayout} defines: the last listed parent varies fastest.
 * <p>
 * Tables carry {@link Provenance} (issue #735): where their numbers came from, for the whole
 * table and per row. {@code set_cpt} takes it as optional arguments, {@code set_cpt_from_counts}
 * records the counts behind each row, and {@code get_cpt} reports it.
 */
public final class TableActions {

	private TableActions() {
	}

	/** Every action of this class, in the order a reference page lists them. */
	public static List<Action> all() {
		List<Action> ret = new ArrayList<Action>();
		ret.add(new GetCpt());
		ret.add(new SetCpt());
		ret.add(new SetCptFromCounts());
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
		Provenance provenance = session.provenance(layout);
		if (provenance != null && provenance.table() != null) {
			ret.put("provenance", provenance.table());
		}
		JSONArray rows = new JSONArray();
		for (int r = 0; r < layout.getRowCount(); r++) {
			JSONArray values = new JSONArray();
			for (int s = 0; s < layout.getStateCount(); s++) {
				values.put(NetworkSession.decimal(layout.get(r, s)));
			}
			JSONObject row = new JSONObject().put("given", layout.configuration(r)).put("probabilities", values);
			if (provenance != null && provenance.hasOwn(r)) {
				JSONObject own = provenance.own(r);
				row.put("provenance", own == null ? JSONObject.NULL : own);
			}
			rows.put(row);
		}
		ret.put("rows", rows);
		ret.put("defaultTable", session.hasDefaultTable(node));
		return ret;
	}

	/**
	 * Records a table edit and the provenance change that goes with it as one undo step.
	 *
	 * @param tableEdit the edit of the numbers; null if they did not change
	 * @param before    the node's provenance before (as kept, fitting or not)
	 * @param after     its provenance after; null for none
	 */
	static void record(NetworkSession session, Node node, UndoableEdit tableEdit, Provenance before,
			Provenance after) {
		if (before == after) {
			session.record(tableEdit);
			return;
		}
		final String name = StructureActions.RESOURCES.getString("setTableEdit");
		session.putProvenance(node, after);
		CompoundEdit both = new CompoundEdit() {
			private static final long serialVersionUID = 1L;

			@Override
			public String getPresentationName() {
				return name;
			}
		};
		both.addEdit(new Provenance.Edit(session, node, before, after, name));
		if (tableEdit != null) {
			both.addEdit(tableEdit);
		}
		both.end();
		session.record(both);
	}

	/** The schema of a provenance {@code source}. */
	static JSONObject sourceSchema() {
		return Schema.choice("Where the numbers come from: data (counts or rates from the user's data), literature "
				+ "(published research), llm (your own judgement) or user (numbers the user gave)",
				Provenance.SOURCES.toArray(new String[0]));
	}

	/** The schema of a provenance {@code reference}. */
	static JSONObject referenceSchema() {
		return Schema.string("What backs the numbers: the query, the citation or the URL");
	}

	/** The schema of a provenance {@code range}. */
	static JSONObject rangeSchema() {
		return Schema.list("[low, high] for the probability of the node's first state, or one [low, high] per state",
				new JSONObject());
	}

	/** {@code get_cpt}. */
	static final class GetCpt extends AbstractAction {
		GetCpt() {
			super("get_cpt",
					"Reads the conditional probability table of a chance node: one row per combination "
							+ "of its parents' states (the last listed parent varies fastest), each with one "
							+ "probability per state of the node. Says whether it is still a default table, and "
							+ "where the numbers came from ('provenance': source, reference, range, and the counts "
							+ "behind each row), for the table and for rows that differ from it.",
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
							+ "must sum to 1 unless 'normalize' is true. Say where the numbers come from with "
							+ "'source' (data, literature, llm or user), and optionally 'reference' and 'range', for "
							+ "the whole table or per row; rows override the table. Use only numbers the user gave "
							+ "or agreed to, or mark your own with source llm.",
					Schema.object().required("node", Schema.string("The chance node"))
							.optional("probabilities", Schema.list(
									"Numbers (no parents) or one list of numbers per row, in get_cpt's order",
									new JSONObject()))
							.optional("rows", Schema.list("Rows keyed by the parents' states",
									new JSONObject().put("type", "object")
											.put("properties", new JSONObject()
													.put("given", Schema.anyObject("Parent name to state name"))
													.put("probabilities", Schema.list("One number per state",
															new JSONObject().put("type", "number")))
													.put("source", sourceSchema())
													.put("reference", referenceSchema())
													.put("range", rangeSchema()))
											.put("required", new JSONArray().put("given").put("probabilities"))))
							.optional("normalize", Schema.bool("Divide each row by its sum instead of refusing rows that do not sum to 1"))
							.optional("source", sourceSchema())
							.optional("reference", referenceSchema())
							.optional("range", rangeSchema()),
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
			JSONObject[] given = new JSONObject[layout.getRowCount()];
			double[][] values = probabilities != null ? fromProbabilities(layout, probabilities)
					: fromRows(layout, rows, given);
			checkAndNormalize(layout, values, normalize);
			Provenance after = provenance(layout, args, given, values);

			NodeEdit.State before = NodeEdit.capture(session.requireNetwork(), node);
			for (int r = 0; r < values.length; r++) {
				for (int s = 0; s < values[r].length; s++) {
					layout.set(r, s, (float) values[r][s]);
				}
			}
			session.markTableSet(node);
			// new numbers without a source replace the old source too: it described other numbers
			record(session, node, NodeEdit.between(before, StructureActions.RESOURCES.getString("setTableEdit"), null,
					session.refreshHook()), session.getProvenance(node), after);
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

		/**
		 * The provenance set_cpt was given, for the table and per row; null if none.
		 *
		 * @param given  the row objects of the 'rows' form by row index, or all null
		 * @param values the numbers, after normalising, to check against ranges
		 */
		private static Provenance provenance(CptLayout layout, Args args, JSONObject[] given, double[][] values)
				throws ActionException {
			JSONObject json = args.json();
			JSONObject table = Provenance.entry("set_cpt", json.opt("source"), json.opt("reference"),
					json.opt("range"), null, layout);
			JSONObject[] rows = new JSONObject[layout.getRowCount()];
			boolean any = table != null;
			for (int r = 0; r < rows.length; r++) {
				JSONObject row = given[r];
				JSONObject entry = row == null ? table
						: Provenance.entry(layout.describeRow(r), row.opt("source"), row.opt("reference"),
								row.opt("range"), table, layout);
				if (entry != table) {
					rows[r] = entry;
					any = true;
				}
				Provenance.checkInRange(entry, layout, r, values[r]);
			}
			return any ? new Provenance(layout, table, rows) : null;
		}

		/**
		 * Reads the 'rows' form, checking every configuration appears exactly once.
		 *
		 * @param objects filled with each row's object, by row index, for its provenance
		 */
		private static double[][] fromRows(CptLayout layout, JSONArray rows, JSONObject[] objects)
				throws ActionException {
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
				objects[index] = row;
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
		static double[] row(CptLayout layout, JSONArray numbers, String where) throws ActionException {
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
	 * {@code set_cpt_from_counts} (issue #735): a table from counts, e.g. the rows of a SQL
	 * {@code GROUP BY} over the parents and the node. Each row becomes the counts' relative
	 * frequencies; with {@code prior_weight} w, the current row counts as w pseudo-cases spread
	 * as its probabilities: p(s) = (count(s) + w * current(s)) / (total + w). Rows without counts
	 * keep their numbers and are reported.
	 */
	static final class SetCptFromCounts extends AbstractAction {
		SetCptFromCounts() {
			super("set_cpt_from_counts",
					"Sets a chance node's table from counts, such as the rows of a SQL GROUP BY over the "
							+ "node and its parents: each count is {given: the parents' states, state: the node's "
							+ "state, count}. Each row becomes the relative frequencies. 'prior_weight' adds that "
							+ "many pseudo-cases per row, spread as the current table (your or the user's "
							+ "estimate), so few counts move it less and unseen states keep a chance. Records "
							+ "source data with the counts behind each row; rows with no counts keep their "
							+ "numbers and are listed in 'rowsWithoutCounts'.",
					Schema.object().required("node", Schema.string("The chance node"))
							.required("counts", Schema.list("One entry per (parents' states, node state) pair; "
									+ "repeated pairs are added up",
									new JSONObject().put("type", "object")
											.put("properties", new JSONObject()
													.put("given", Schema.anyObject("Parent name to state name; "
															+ "omit for a node without parents"))
													.put("state", Schema.string("The node's state"))
													.put("count", Schema.number("How many cases, at least 0")))
											.put("required", new JSONArray().put("state").put("count"))))
							.optional("prior_weight", Schema.number(
									"Pseudo-cases per row from the current table; 0 (the default) uses the counts only"))
							.optional("reference", referenceSchema()),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNode node = StructureActions.chanceNode(session, args.string("node"));
			CptLayout layout = new CptLayout(node);
			JSONArray counts = args.optArray("counts");
			if (counts == null) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "set_cpt_from_counts needs 'counts'",
						"Give a list of {given, state, count}.");
			}
			double weight = args.optNumber("prior_weight", 0);
			if (!(weight >= 0) || Double.isInfinite(weight)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"'prior_weight' must be a number of at least 0, not " + weight);
			}
			JSONObject table = Provenance.entry("set_cpt_from_counts", Provenance.DATA, args.optString("reference"),
					null, null, layout);
			double[][] tally = tally(layout, counts);

			Provenance before = session.getProvenance(node);
			Provenance current = session.provenance(layout);
			int rowCount = layout.getRowCount();
			JSONObject[] rows = new JSONObject[rowCount];
			double[][] values = new double[rowCount][];
			JSONArray withoutCounts = new JSONArray();
			int zeros = 0;
			double grand = 0;
			for (int r = 0; r < rowCount; r++) {
				double total = 0;
				for (double c : tally[r]) {
					total += c;
				}
				grand += total;
				double[] old = new double[layout.getStateCount()];
				for (int s = 0; s < old.length; s++) {
					old[s] = layout.get(r, s);
				}
				if (total == 0) {
					// nothing to learn from: keep the numbers, and what was known of their source
					values[r] = old;
					withoutCounts.put(layout.configuration(r));
					JSONObject previous = current == null ? null : current.effective(r);
					rows[r] = previous == null ? Provenance.unsourced() : previous;
					continue;
				}
				values[r] = new double[old.length];
				JSONObject entry = new JSONObject(table.toString());
				JSONObject byState = new JSONObject();
				for (int s = 0; s < old.length; s++) {
					values[r][s] = (tally[r][s] + weight * old[s]) / (total + weight);
					zeros += values[r][s] == 0 ? 1 : 0;
					byState.put(node.getStateAt(s), tally[r][s]);
				}
				entry.put("counts", byState).put("total", total);
				if (weight > 0) {
					entry.put("priorWeight", weight);
					String priorSource = current == null ? null : current.sourceOf(r);
					if (priorSource != null) {
						entry.put("priorSource", priorSource);
					}
				}
				rows[r] = entry;
			}
			Provenance after = new Provenance(layout, table, rows);

			boolean wasDefault = session.hasDefaultTable(node);
			NodeEdit.State edit = NodeEdit.capture(session.requireNetwork(), node);
			for (int r = 0; r < rowCount; r++) {
				for (int s = 0; s < values[r].length; s++) {
					layout.set(r, s, (float) values[r][s]);
				}
			}
			// a default table keeps its flag while some of its rows are still the default's
			if (!wasDefault || withoutCounts.length() == 0) {
				session.markTableSet(node);
			}
			record(session, node, NodeEdit.between(edit, StructureActions.RESOURCES.getString("setTableEdit"), null,
					session.refreshHook()), before, after);

			JSONObject data = tableJSON(session, layout);
			data.put("countTotal", grand);
			data.put("rowsWithoutCounts", withoutCounts);
			data.put("zeroProbabilities", zeros);
			StringBuilder summary = new StringBuilder("Set the table of " + node.getName() + " from "
					+ NetworkSession.round(grand) + " cases (" + (rowCount - withoutCounts.length()) + " of " + rowCount
					+ " row" + (rowCount == 1 ? "" : "s") + ")"
					+ (weight > 0 ? " with " + NetworkSession.round(weight) + " pseudo-cases per row from the current table"
							: "")
					+ ".");
			if (withoutCounts.length() > 0) {
				summary.append(" ").append(withoutCounts.length()).append(" row")
						.append(withoutCounts.length() == 1 ? " has" : "s have")
						.append(" no counts and kept ").append(withoutCounts.length() == 1 ? "its" : "their")
						.append(" numbers: ").append(withoutCounts).append(". Set them with set_cpt.");
			}
			if (zeros > 0 && weight == 0) {
				summary.append(" ").append(zeros).append(" probabilit").append(zeros == 1 ? "y is" : "ies are")
						.append(" 0 because no case had that state; evidence against them will be impossible. "
								+ "Pass prior_weight to keep a small chance.");
			}
			return ok(summary.toString(), data, true);
		}

		/** Adds the counts up into one array per row, one count per state. */
		private static double[][] tally(CptLayout layout, JSONArray counts) throws ActionException {
			double[][] ret = new double[layout.getRowCount()][layout.getStateCount()];
			for (int i = 0; i < counts.length(); i++) {
				Object item = counts.get(i);
				if (!(item instanceof JSONObject)) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"counts[" + i + "] must be an object with 'given', 'state' and 'count'");
				}
				JSONObject entry = (JSONObject) item;
				Map<String, String> configuration = new HashMap<String, String>();
				JSONObject given = entry.optJSONObject("given");
				if (given != null) {
					for (Iterator<String> keys = given.keys(); keys.hasNext();) {
						String parent = keys.next();
						configuration.put(parent, String.valueOf(given.get(parent)));
					}
				}
				int row = layout.rowOf(configuration);
				Object state = entry.opt("state");
				if (state == null || state == JSONObject.NULL) {
					throw new ActionException(ActionException.INVALID_TABLE, "counts[" + i + "] has no 'state'",
							"Give the node's state, one of " + NetworkSession.states(layout.getNode()) + ".");
				}
				int index = NetworkSession.stateIndex(layout.getNode(), String.valueOf(state));
				double count = Args.number(entry.opt("count"), "counts[" + i + "].count");
				if (!(count >= 0) || Double.isInfinite(count)) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"counts[" + i + "].count is " + count + "; a count must be at least 0");
				}
				ret[row][index] += count;
			}
			return ret;
		}
	}
}
