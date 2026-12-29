package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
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
 * Actions on conditional probability tables (issue #486): {@code get_cpt},
 * {@code set_cpt}, {@code set_cpt_noisy_or} (issue #721), {@code suggest_cpt} (issue #919) and
 * {@code set_cpt_from_counts} (issue #735). A table is read and written as rows, one per configuration of the parents,
 * in the order {@link CptLayout} defines: the last listed parent varies fastest.
 * <p>
 * Tables carry {@link Provenance} (issue #735): where their numbers came from, for the whole
 * table and per row. {@code set_cpt} takes it as optional arguments, {@code set_cpt_from_counts}
 * records the counts behind each row, and {@code get_cpt} reports it. New numbers without a
 * source (set_cpt without one, set_cpt_noisy_or) drop the source of the rows they replace.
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
		ret.add(new SetCptFromCounts());
		ret.add(new SetDistribution());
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
		Provenance provenance = session.provenance(layout);
		if (provenance != null && provenance.table() != null) {
			ret.put("provenance", provenance.table());
		}
		JSONArray rows = new JSONArray();
		for (int r = 0; r < layout.getRowCount(); r++) {
			JSONArray values = new JSONArray();
			for (int s = 0; s < layout.getStateCount(); s++) {
				values.put(suggested == null ? NetworkSession.decimal(layout.get(r, s))
						: NetworkSession.decimal((float) suggested[r][s]));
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
		NumericNodes.describe(node, ret);
		if (layout.isUtility()) {
			ret.put("utility", true); // one number per row, the utility
		}
		return ret;
	}

	/**
	 * Writes a whole table, row by row, as one undoable edit, and clears the node's default flag.
	 * The table gets no provenance: new numbers without a source drop the old source, which
	 * described other numbers. Used by set_cpt_noisy_or.
	 *
	 * @param values one array per row, in {@link CptLayout}'s order, one value per state
	 * @return true if an undo step was recorded; false if the table already held these values and
	 *         was not a default (then undo must not be offered, or it would take back the edit
	 *         before, #861)
	 */
	static boolean write(NetworkSession session, CptLayout layout, double[][] values) throws ActionException {
		return write(session, layout, values, null);
	}

	/**
	 * Writes a whole table, row by row, and sets its provenance (#735), as one undo step: undo
	 * gives back the numbers, the default flag and the provenance together. Shared by set_cpt,
	 * set_cpt_noisy_or and set_cpt_from_counts.
	 *
	 * @param values     one array per row, in {@link CptLayout}'s order, one value per state
	 * @param provenance the table's provenance after the write; null for none
	 * @return true if an undo step was recorded; false if the table already held these values,
	 *         was not a default and kept its provenance (then undo must not be offered, or it
	 *         would take back the edit before, #861)
	 */
	static boolean write(NetworkSession session, CptLayout layout, double[][] values, Provenance provenance)
			throws ActionException {
		Node node = layout.getNode();
		NumericNodes.requireTableByHand(node);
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
		// a default table set to the values it already had changes only the flag: still a
		// step, so undo (of it, or of a batch around it) flags the table again (#810)
		return record(session, node, edit == null && !wasDefault ? null : new DefaultFlagEdit(edit, session, node, wasDefault),
				session.getProvenance(node), provenance);
	}

	/**
	 * Records a table edit and the provenance change that goes with it as one undo step.
	 *
	 * @param tableEdit the edit of the numbers; null if they did not change
	 * @param before    the node's provenance before (as kept, fitting or not)
	 * @param after     its provenance after; null for none
	 * @return true if an undo step was recorded
	 */
	static boolean record(NetworkSession session, Node node, UndoableEdit tableEdit, Provenance before,
			Provenance after) throws ActionException {
		if (before == after) {
			session.record(tableEdit);
			return tableEdit != null;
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
		return true;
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

	/**
	 * A table edit whose undo also gives back the node's "default table" flag, and whose redo
	 * takes it away again (or keeps it, after a partial set_cpt that left rows nobody gave), so
	 * describe_network and check_network still ask for a table put back by Undo. The table edit
	 * is null when only the flag changed (the values written were the ones already there).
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
			if (table != null) {
				table.undo();
			}
			flag(defaultBefore);
		}

		@Override
		public void redo() {
			super.redo();
			if (table != null) {
				table.redo();
			}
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
			return table != null ? table.getPresentationName()
					: StructureActions.RESOURCES.getString("setTableEdit");
		}
	}

	/** {@code get_cpt}. */
	static final class GetCpt extends AbstractAction {
		GetCpt() {
			super("get_cpt",
					"Reads the conditional probability table of a chance node: one row per combination "
							+ "of its parents' states (the last listed parent varies fastest), each with one "
							+ "probability per state of the node. For a utility node, the utility table: the "
							+ "same rows, each with one number, the utility ('utility': true). Says whether it is still a default table, and "
							+ "where the numbers came from ('provenance': source, reference, range, and the counts "
							+ "behind each row), for the table and for rows that differ from it. A table that is calculated has "
							+ "'distribution', and a node that is a number has 'number'; its states are intervals of values.",
					Schema.object().required("node", Schema.string("The chance or utility node")), true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			Node node = StructureActions.nodeOf(session, args.string("node"), "get_cpt", "chance", "utility");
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
		return cptSchema(partial, false);
	}

	/**
	 * The arguments of set_cpt, shared with suggest_cpt.
	 *
	 * @param partial    whether to offer 'partial' (set_cpt only: a suggestion is a whole table)
	 * @param provenance whether to offer 'source', 'reference' and 'range', for the table and
	 *                   in each row (set_cpt only, #735: a suggestion is not written)
	 */
	static Schema cptSchema(boolean partial, boolean provenance) {
		JSONObject rowProperties = new JSONObject()
				.put("given", Schema.anyObject("Parent name to state name"))
				.put("probabilities", Schema.list("One number per state", new JSONObject().put("type", "number")));
		if (provenance) {
			rowProperties.put("source", sourceSchema()).put("reference", referenceSchema()).put("range", rangeSchema());
		}
		Schema ret = Schema.object().required("node", Schema.string("The chance node (or, for set_cpt, utility node)"))
				.optional("probabilities", Schema.list(
						"One list of numbers per row, in get_cpt's order, for example [[0.9, 0.1], [0.3, 0.7]] "
								+ "for two rows of two states; or one flat list of every number, row after row "
								+ "(for a node without parents, just one number per state)",
						probabilityItem()))
				.optional("rows", Schema.list("Rows keyed by the parents' states",
						new JSONObject().put("type", "object").put("properties", rowProperties)
								.put("required", new JSONArray().put("given").put("probabilities"))))
				.optional("normalize", Schema.bool("Divide each row by its sum instead of refusing rows that do not sum to 1"));
		if (partial) {
			ret.optional("partial", Schema.bool("With 'rows': change only the rows given, keep the others"));
		}
		if (provenance) {
			ret.optional("source", sourceSchema()).optional("reference", referenceSchema()).optional("range", rangeSchema());
		}
		return ret;
	}

	/**
	 * The schema of one item of 'probabilities' (#1457): a number (the flat form) or a list of
	 * numbers (one row). An empty item schema left models guessing, and they sent a flat list
	 * for a node with parents, which was refused.
	 */
	static JSONObject probabilityItem() {
		return new JSONObject().put("anyOf", new JSONArray()
				.put(new JSONObject().put("type", "number"))
				.put(new JSONObject().put("type", "array").put("items", new JSONObject().put("type", "number"))));
	}

	/**
	 * A worked example of the nested 'probabilities' shape for this node (#1457), put in the
	 * hint when a table has the wrong shape: one list per row, each row named by its parents'
	 * states, with a placeholder per state rather than numbers (an example number could be
	 * copied into a table the user never gave).
	 */
	static String nestedExample(CptLayout layout) {
		StringBuilder ret = new StringBuilder("For example 'probabilities': [");
		int rows = layout.getRowCount();
		int shown = Math.min(rows, 2);
		for (int r = 0; r < shown; r++) {
			ret.append(r > 0 ? ", [" : "[");
			for (int s = 0; s < layout.getStateCount(); s++) {
				ret.append(s > 0 ? ", " : "").append("p").append(s + 1);
			}
			ret.append("]");
		}
		if (rows > shown) {
			ret.append(", ...");
		}
		ret.append("], ").append(rows).append(" lists of ").append(layout.getStateCount())
				.append(" numbers; the first is ").append(layout.describeRow(0));
		if (rows > 1) {
			ret.append(", the second ").append(layout.describeRow(1));
		}
		return ret.append(". See get_cpt for the order.").toString();
	}

	/** Most rows that a refusal names; the others are in get_cpt. */
	private static final int MAX_NAMED_ROWS = 8;

	/** The refusal of a table whose rows have no names, with the names to give (#4387). */
	private static ActionException unnamedRows(CptLayout layout) {
		StringBuilder names = new StringBuilder();
		for (int r = 0; r < Math.min(layout.getRowCount(), MAX_NAMED_ROWS); r++) {
			names.append(r > 0 ? ", " : "").append(layout.configuration(r));
		}
		return new ActionException(ActionException.INVALID_TABLE,
				"'probabilities' doesn't say which row of " + layout.getNode().getName() + " is which, so the numbers could land in the "
						+ "wrong rows",
				"Give 'rows' instead, each with 'given' and 'probabilities'. The table has " + layout.getRowCount()
						+ " rows; their 'given': " + names + (layout.getRowCount() > MAX_NAMED_ROWS ? ", ... (get_cpt lists all)" : "") + ".");
	}

	/** {@code set_cpt}. */
	static final class SetCpt extends AbstractAction {
		SetCpt() {
			super("set_cpt",
					"Sets the whole conditional probability table of a chance node, or the utility table "
							+ "of a utility node (one number per row, the utility, any finite value: no sum, "
							+ "and 'normalize' and 'range' are refused). Give either "
							+ "'probabilities' (for a node without parents, one number per state; otherwise "
							+ "one list per row in get_cpt's row order, such as [[0.9, 0.1], [0.3, 0.7]], or "
							+ "all the numbers in one flat list, row after row) or 'rows' (each with 'given', the "
							+ "parents' states, and 'probabilities'; every combination exactly once). Each row "
							+ "must sum to 1 unless 'normalize' is true. With 'rows' and 'partial': true, only the "
							+ "rows given change and the others keep their values: use it to write one row at a "
							+ "time as the user answers. Say where the numbers come from with 'source' (data, "
							+ "literature, llm or user), and optionally 'reference' and 'range', for the whole table "
							+ "or per row; rows override the table. Use only numbers the user gave or agreed to: to "
							+ "offer your own, run them through suggest_cpt first and ask.",
					cptSchema(true, true),
					false);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ContinuousNodes.requireEditable(session.node(args.string("node")), "set_cpt");
			Node node = StructureActions.nodeOf(session, args.string("node"), "set_cpt", "chance", "utility");
			NumericNodes.requireTableByHand(node);
			CptLayout layout = new CptLayout(node);
			boolean normalize = args.optBoolean("normalize", false);
			if (layout.isUtility() && normalize) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						node.getName() + " is a utility node: its values are utilities, which are not normalised",
						"Leave out 'normalize'.");
			}
			JSONArray probabilities = args.optArray("probabilities");
			JSONArray rows = args.optArray("rows");
			if ((probabilities == null) == (rows == null)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"set_cpt needs exactly one of 'probabilities' and 'rows'",
						"Give the table once: 'probabilities', one list of numbers per row in get_cpt's order, "
								+ "or 'rows', each with 'given' and 'probabilities'; not both.");
			}
			boolean partial = args.optBoolean("partial", false);
			if (partial && rows == null) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "'partial' works with 'rows' only",
						"Give the rows to change as 'rows', each with 'given' and 'probabilities'.");
			}
			JSONObject[] objects = new JSONObject[layout.getRowCount()];
			double[][] values = probabilities != null ? fromProbabilities(session, layout, probabilities)
					: fromRows(layout, rows, partial, objects);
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
			if (layout.isUtility()) {
				checkUtilities(layout, args.json(), rows, values);
			} else {
				checkAndNormalize(layout, values, normalize);
			}
			Provenance after = provenance(session, layout, args, objects, given, values);
			JSONObject inverse = Inverses.forSetCpt(node); // the table as it is now (#1209)

			boolean recorded = write(session, layout, values, after);
			if (partial && wasDefault && someRowStillUniform(layout, given)) {
				session.markDefaultTable(node); // rows nobody gave yet: still ask for them
			}
			int count = 0;
			for (boolean g : given) {
				count += g ? 1 : 0;
			}
			ActionResult result = ok((partial ? "Set " + count + " of the " + layout.getRowCount() + " rows of " : "Set the table of ")
					+ node.getName() + (partial ? "." : " (" + layout.getRowCount() + " row"
							+ (layout.getRowCount() == 1 ? "" : "s") + ")."),
					tableJSON(session, layout), recorded);
			return inverse == null ? result : result.withInverse("set_cpt", inverse);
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
				if (layout.isUtility()) { // a utility table's default is 0
					if (layout.get(r, 0) == 0f) {
						return true;
					}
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

		/**
		 * Checks a utility table (#908): no 'range', since a range bounds a probability, and only
		 * numbers a float can hold (Args already refuses what isn't a finite number).
		 */
		private static void checkUtilities(CptLayout layout, JSONObject json, JSONArray rows, double[][] values)
				throws ActionException {
			boolean range = json.has("range");
			for (int i = 0; rows != null && i < rows.length() && !range; i++) {
				Object row = rows.get(i);
				range = row instanceof JSONObject && ((JSONObject) row).has("range");
			}
			if (range) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						layout.getNode().getName() + " is a utility node: 'range' bounds a probability",
						"Leave out 'range'; 'source' and 'reference' still apply.");
			}
			// the table stores floats: a finite double such as 1e300 would become Infinity
			for (int r = 0; r < values.length; r++) {
				if (Float.isInfinite((float) values[r][0])) {
					throw new ActionException(ActionException.INVALID_TABLE,
							"the utility in " + layout.describeRow(r) + " is too large to store",
							"Utilities must lie within about ±3.4e38.");
				}
			}
		}

		/** Reads the 'probabilities' form into one array per row. */
		/** The table given as 'probabilities'; refused if its rows need names (#4387), unless all of them are the same. */
		private static double[][] fromProbabilities(NetworkSession session, CptLayout layout, JSONArray probabilities)
				throws ActionException {
			if (!session.isNamedRowsOnly() || layout.getRowCount() == 1) {
				return fromProbabilities(layout, probabilities);
			}
			double[][] values;
			try {
				values = fromProbabilities(layout, probabilities);
			} catch (ActionException e) {
				throw unnamedRows(layout); // the usual hint asks for lists again
			}
			for (double[] row : values) {
				if (!java.util.Arrays.equals(row, values[0])) {
					throw unnamedRows(layout);
				}
			}
			return values;
		}

		private static double[][] fromProbabilities(CptLayout layout, JSONArray probabilities) throws ActionException {
			int rows = layout.getRowCount();
			// a utility table may be one flat list, one utility per row
			if (layout.isUtility() && rows > 1 && probabilities.length() == rows
					&& !(probabilities.get(0) instanceof JSONArray)) {
				double[][] ret = new double[rows][];
				for (int r = 0; r < rows; r++) {
					ret[r] = new double[] { Args.number(probabilities.get(r), "probabilities[" + r + "]") };
				}
				return ret;
			}
			// a flat list is accepted for a node without parents
			if (rows == 1 && probabilities.length() > 0 && !(probabilities.get(0) instanceof JSONArray)) {
				return new double[][] { row(layout, probabilities, "probabilities") };
			}
			// a flat list of every number, row after row in get_cpt's order (#1457): models send it
			int states = layout.getStateCount();
			if (rows > 1 && isFlat(probabilities)) {
				if (probabilities.length() != rows * states) {
					throw new ActionException(ActionException.INVALID_TABLE,
							layout.getNode().getName() + " needs " + rows + " rows of " + states + " numbers ("
									+ rows * states + " in a flat list); 'probabilities' has " + probabilities.length()
									+ " numbers",
							nestedExample(layout));
				}
				double[][] ret = new double[rows][states];
				for (int r = 0; r < rows; r++) {
					for (int s = 0; s < states; s++) {
						int index = r * states + s;
						ret[r][s] = Args.number(probabilities.get(index), "probabilities[" + index + "]");
					}
				}
				return ret;
			}
			if (probabilities.length() != rows) {
				throw new ActionException(ActionException.INVALID_TABLE,
						layout.getNode().getName() + " needs " + rows + " rows; 'probabilities' has " + probabilities.length(),
						rows == 1 ? "Give one number per state." : "Give one list per combination of "
								+ NetworkSession.names(layout.getParents()) + ". " + nestedExample(layout));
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

		/** Whether every item is a number, not a list: the flat form of 'probabilities' (#1457). */
		private static boolean isFlat(JSONArray probabilities) {
			if (probabilities.length() == 0) {
				return false;
			}
			for (int i = 0; i < probabilities.length(); i++) {
				if (probabilities.get(i) instanceof JSONArray) {
					return false;
				}
			}
			return true;
		}

		/**
		 * The provenance of the table after set_cpt (#735); null if none.
		 * <p>
		 * A whole table gets the table-level entry given (if any) and each row's own entry. In a
		 * partial set, the rows given get theirs (the table-level arguments are their base) and
		 * the other rows keep the entry they had, since they keep their numbers; every row then
		 * has its own entry and the table none.
		 *
		 * @param objects each given row's object, by row index; null for rows not given and for
		 *                the 'probabilities' form
		 * @param given   which rows this call gives
		 * @param values  the numbers, after normalising, to check against ranges
		 */
		private static Provenance provenance(NetworkSession session, CptLayout layout, Args args,
				JSONObject[] objects, boolean[] given, double[][] values) throws ActionException {
			JSONObject json = args.json();
			JSONObject table = Provenance.entry("set_cpt", json.opt("source"), json.opt("reference"),
					json.opt("range"), null, layout);
			boolean whole = true;
			for (boolean g : given) {
				whole &= g;
			}
			Provenance current = whole ? null : session.provenance(layout);
			JSONObject[] rows = new JSONObject[layout.getRowCount()];
			boolean any = whole && table != null;
			for (int r = 0; r < rows.length; r++) {
				if (!given[r]) {
					JSONObject kept = current == null ? null : current.effective(r);
					rows[r] = kept == null ? Provenance.unsourced() : kept;
					any |= kept != null;
					continue;
				}
				JSONObject row = objects[r];
				JSONObject entry = row == null ? table
						: Provenance.entry(layout.describeRow(r), row.opt("source"), row.opt("reference"),
								row.opt("range"), table, layout);
				Provenance.checkInRange(entry, layout, r, values[r]);
				if (whole) {
					if (entry != table) {
						rows[r] = entry;
						any = true;
					}
				} else {
					rows[r] = entry == null ? Provenance.unsourced() : entry;
					any |= entry != null;
				}
			}
			return any ? new Provenance(layout, whole ? table : null, rows) : null;
		}

		/**
		 * Reads the 'rows' form, checking no configuration appears twice and, unless
		 * {@code partial}, that every one appears; a row not given is null.
		 */
		static double[][] fromRows(CptLayout layout, JSONArray rows, boolean partial) throws ActionException {
			return fromRows(layout, rows, partial, new JSONObject[layout.getRowCount()]);
		}

		/**
		 * Reads the 'rows' form, as {@link #fromRows(CptLayout, JSONArray, boolean)}, and keeps
		 * each row's object for its provenance.
		 *
		 * @param objects filled with each row's object, by row index
		 */
		static double[][] fromRows(CptLayout layout, JSONArray rows, boolean partial, JSONObject[] objects)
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

		/**
		 * Refuses negative values and rows not summing to 1, or normalises them. A value within
		 * {@link CptLayout#NEGATIVE_TOLERANCE} below zero is float noise (the web table panel sends exact
		 * values such as -1.1920929E-7, #844): it is stored as 0, as compile does, not refused.
		 */
		private static void checkAndNormalize(CptLayout layout, double[][] values, boolean normalize)
				throws ActionException {
			for (int r = 0; r < values.length; r++) {
				double sum = 0;
				for (int s = 0; s < values[r].length; s++) {
					if (values[r][s] < -CptLayout.NEGATIVE_TOLERANCE) {
						throw new ActionException(ActionException.INVALID_TABLE,
								"a probability in " + layout.describeRow(r) + " is negative");
					}
					if (values[r][s] < 0) {
						values[r][s] = 0;
					}
					sum += values[r][s];
				}
				if (normalize) {
					if (!(sum > 0)) {
						throw new ActionException(ActionException.INVALID_TABLE,
								layout.describeRow(r) + " is all zeros and cannot be normalised");
					}
					for (int s = 0; s < values[r].length; s++) {
						values[r][s] /= sum;
					}
				} else if (!layout.addsUpTo1(sum)) {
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
							+ "network. Give 'node' and the whole table as either 'probabilities' or 'rows' "
							+ "(each with 'given' and 'probabilities'), as in set_cpt, and optionally 'normalize'. "
							+ "It takes nothing else: 'source', 'reference', 'range' and 'partial' belong to "
							+ "set_cpt only, because a suggestion is not written. Use it to offer numbers "
							+ "before asking the user to accept or change them; then write the agreed numbers "
							+ "with set_cpt.",
					cptSchema(false), true);
		}

		/**
		 * The set_cpt-only arguments, which models pass to suggest_cpt because the two tools
		 * look alike (#1457). They are refused, never ignored: a provenance the user never sees
		 * would be misleading.
		 */
		static final List<String> SET_CPT_ONLY = Arrays.asList("source", "reference", "range",
				"partial");

		/**
		 * Explains a set_cpt-only argument and points to set_cpt (#1457), so a model recovers on
		 * its next call; any other unknown name gets the usual error.
		 */
		@Override
		protected void checkArgumentNames(Args args) throws ActionException {
			for (String key : SET_CPT_ONLY) {
				if (args.json().has(key)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS,
							"suggest_cpt has no argument '" + key + "': a suggestion is not written, so it has no "
									+ ("partial".equals(key) ? "partial form" : "provenance"),
							"Call suggest_cpt again without '" + key + "'; give '" + key
									+ "' to set_cpt when you write the numbers the user agreed to.");
				}
			}
			super.checkArgumentNames(args);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			ProbabilisticNode node = StructureActions.editableChanceNode(session, args.string("node"), "suggest_cpt");
			NumericNodes.requireTableByHand(node);
			CptLayout layout = new CptLayout(node);
			boolean normalize = args.optBoolean("normalize", false);
			JSONArray probabilities = args.optArray("probabilities");
			JSONArray rows = args.optArray("rows");
			if ((probabilities == null) == (rows == null)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"suggest_cpt needs exactly one of 'probabilities' and 'rows'",
						"Give the table once: 'probabilities', one list of numbers per row in get_cpt's order, "
								+ "or 'rows', each with 'given' and 'probabilities'; not both.");
			}
			double[][] values = probabilities != null ? SetCpt.fromProbabilities(session, layout, probabilities)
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
			ProbabilisticNode node = StructureActions.editableChanceNode(session, args.string("node"), "set_cpt_noisy_or");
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
			boolean recorded = write(session, layout, values);
			return ok("Set the table of " + node.getName() + " (" + values.length + " rows) with noisy-OR from "
					+ args.optArray("causes").length() + " cause" + (args.optArray("causes").length() == 1 ? "" : "s")
					+ (leak > 0 ? " and a leak" : "") + ".", tableJSON(session, layout), recorded);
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
			ProbabilisticNode node = StructureActions.editableChanceNode(session, args.string("node"), "set_cpt_from_counts");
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
			write(session, layout, values, after);
			// a default table keeps its flag while some of its rows are still the default's
			if (wasDefault && withoutCounts.length() > 0) {
				session.markDefaultTable(node);
			}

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
