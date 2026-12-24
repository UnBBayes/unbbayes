package unbbayes.actions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.undo.UndoableEdit;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/**
 * {@code set_distribution}: makes a node a number, or calculates the table of a node with states from the numbers above it (#2803).
 * The text of the distribution is in the language of {@code docs/design/lpd2.md}.
 */
final class SetDistribution extends AbstractAction {

	SetDistribution() {
		super("set_distribution",
				"Gives a chance node a distribution, from which its table is calculated. With 'type' the node becomes a number, such as "
						+ "a temperature or a price: its states are then intervals of values (bins) that UnBBayes chooses. Without "
						+ "'type' a node with states gets its table from a formula over its parents. Add the arcs from its parents "
						+ "first. For a number: normal(mean, sd), uniform(low, high), truncate(normal(85, 10), 0, 200), or "
						+ "bins { 0..10: 0.3, 10..50: 0.7 }. For a node with states: case { Temp >= 80 -> yes; else -> no }, "
						+ "bernoulli(logistic(0.2 * Temp - 18)) for the states true and false, or categorical([0.2, 0.8]), one number "
						+ "per state. A case can also choose by a parent's state: case { Faulty = yes -> normal(85, 10); else -> "
						+ "normal(60 + 0.5 * Load, 5) }. A name that is not a simple word goes in back-quotes. Then set_evidence and query "
						+ "take a value or a range of the number. Use only numbers the user gave or agreed to.",
				Schema.object().required("node", Schema.string("The chance node"))
						.required("distribution", Schema.string("The distribution, e.g. normal(60, 5)"))
						.optional("type", Schema.string("Makes the node a number: Real or Int, with a range if there is one, e.g. "
								+ "Real[0..200]. A node that is a number already keeps its type without it"))
						.optional("unit", Schema.string("The number's unit, e.g. °C; an empty text removes it"))
						.optional("bins", Schema.number("How many intervals to calculate with (default "
								+ NumericPart.DEFAULT_BINS + "). More take longer and usually bring an approximate answer closer"))
						.optional("edges", Schema.list("Values where an interval must end; an empty list removes them",
								new JSONObject().put("type", "number"))),
				false);
	}

	@Override
	protected ActionResult run(NetworkSession session, Args args) throws ActionException {
		ProbabilisticNode node = StructureActions.editableChanceNode(session, args.string("node"), "set_distribution");
		NumericPart before = node.getNumericPart();
		NumericPart part;
		try {
			part = part(session, node, args);
		} catch (NumericModelException e) {
			throw new ActionException(ActionException.INVALID_TABLE, node.getName() + ": " + e.getMessage(), "Nothing was changed.", e);
		}
		if (before != null && isSame(before, part)) {
			return result(node, false);
		}
		// the numbers that were there had this source, and the calculated ones don't
		Provenance source = session.getProvenance(node);
		UndoableEdit edit = new TableActions.DefaultFlagEdit(null, session, node, session.hasDefaultTable(node));
		if (source != null) {
			session.putProvenance(node, null);
			edit = NumericNodes.together(edit.getPresentationName(),
					Arrays.asList(new Provenance.Edit(session, node, source, null, edit.getPresentationName()), edit));
		}
		// calculates this table and those that follow from it, or takes the edit back and refuses
		session.record(edit, Collections.singletonMap(node, part));
		return result(node, true);
	}

	private ActionResult result(ProbabilisticNode node, boolean recorded) {
		JSONObject data = new JSONObject().put("node", node.getName()).put("states", new JSONArray(NetworkSession.states(node)))
				.put("parents", new JSONArray(NetworkSession.names(node.getParents())));
		NumericNodes.describe(node, data);
		NumericPart part = node.getNumericPart();
		return ok(part.isNumeric()
				? node.getName() + " is a number, " + part.getType() + ", calculated with " + part.getEdges().getBinCount() + " bins."
				: "The table of " + node.getName() + " is calculated from its distribution.", data, recorded);
	}

	/** @return what the arguments ask for; what they leave out stays as it is */
	private static NumericPart part(NetworkSession session, ProbabilisticNode node, Args args) throws ActionException {
		NumericPart before = node.getNumericPart() != null && node.getNumericPart().isNumeric() ? node.getNumericPart() : null;
		String text = args.string("distribution");
		String typeText = args.optString("type");
		if (typeText == null && before == null) {
			for (String only : new String[] { "unit", "bins", "edges" }) {
				if (args.has(only)) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS, "'" + only + "' is for a number, and "
							+ node.getName() + " has states", "Give 'type' too, e.g. Real, to make it a number.");
				}
			}
			return NumericPart.discrete(NumericParser.discrete(text, NetworkSession.states(node), parents(node)));
		}
		NumericType type = typeText == null ? before.getType() : NumericType.parse(typeText);
		String unit = args.optString("unit");
		if (unit == null && before != null) {
			unit = before.getType().getUnit();
		}
		type = type.withUnit(unit == null || unit.trim().isEmpty() ? null : unit.trim());
		// a file can have more bins than the session would make; they stay
		int bins = before != null && !args.has("bins") ? before.getWantedBins() : bins(session, node, args);
		List<Double> edges = before == null ? Collections.<Double>emptyList() : before.getUserEdges();
		JSONArray wanted = args.optArray("edges");
		if (wanted != null) {
			edges = new ArrayList<Double>();
			for (int i = 0; i < wanted.length(); i++) {
				edges.add(Args.number(wanted.get(i), "edges[" + i + "]"));
			}
		}
		if (wanted != null && edges.size() >= session.getMaxStates()) {
			throw tooMany(session, node, edges.size() + 1);
		}
		return NumericPart.numeric(type, NumericParser.numeric(text, type, parents(node)), edges, bins);
	}

	private static int bins(NetworkSession session, Node node, Args args) throws ActionException {
		double bins = args.optNumber("bins", Math.min(NumericPart.DEFAULT_BINS, session.getMaxStates()));
		if (bins != Math.rint(bins) || bins < 1) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "'bins' must be a whole number of at least 1, not "
					+ NetworkSession.round(bins));
		}
		if (bins > session.getMaxStates()) {
			throw tooMany(session, node, bins);
		}
		return (int) bins;
	}

	private static ActionException tooMany(NetworkSession session, Node node, double bins) {
		return new ActionException(ActionException.TOO_LARGE, node.getName() + " would have "
				+ String.format(Locale.ROOT, "%.0f", bins) + " bins; the limit here is " + session.getMaxStates());
	}

	/** What the text can use: the numbers and the nodes with states among the parents. */
	private static ParentTypes parents(Node node) {
		Map<String, NumericType> numbers = new HashMap<String, NumericType>();
		Map<String, List<String>> states = new HashMap<String, List<String>>();
		for (Node parent : node.getParents()) {
			if (NumericNodes.isNumber(parent)) {
				numbers.put(parent.getName(), NumericNodes.part(parent).getType());
			} else {
				states.put(parent.getName(), NetworkSession.states(parent));
			}
		}
		return ParentTypes.of(numbers, states);
	}

	/** Whether both ask for the same, whatever bins they have now. */
	private static boolean isSame(NumericPart one, NumericPart other) {
		return one.isNumeric() == other.isNumeric() && one.getDistribution().equals(other.getDistribution())
				&& (!one.isNumeric() || one.getType().equals(other.getType()) && one.getWantedBins() == other.getWantedBins()
						&& one.getUserEdges().equals(other.getUserEdges()));
	}
}
