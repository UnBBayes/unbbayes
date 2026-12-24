package unbbayes.actions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * One piece of evidence on one node (issue #486): a state that was observed, a state that
 * was ruled out, a likelihood ("virtual" evidence) with one weight per state, or soft evidence
 * by Jeffrey's rule with the probability each state should end up with.
 * <p>
 * The JSON forms, the same as the MCP prototype's (#139):
 * <pre>
 * "yes"                        the node is in state yes
 * {"state": "yes"}             the same
 * {"not": "yes"}               the node is not in state yes
 * {"likelihood": [0.8, 0.2]}   one weight &gt;= 0 per state, in the node's state order
 * {"conditional": [            conditional likelihood (issue #966): weights per state for
 *   {"given": {"B": "b1"}, "weights": [0.9, 0.1]},   each combination of states of other
 *   {"given": {"B": "b2"}, "weights": [0.2, 0.8]}]}   nodes, as the desktop's dialog enters
 * {"soft": [0.7, 0.3]}         soft evidence by Jeffrey's rule (issue #967): the probability
 *                              each state should end up with, given the other findings
 * {"value": 85}                a number has this value (issue #2803)
 * {"range": [80, 92]}          a number is from 80 to 92, both included; null for an end that is open
 * </pre>
 * A finding is kept by state name, not index, so it still means the same after the node's
 * states are reordered; {@link #check(Node)} tells whether it still fits the node.
 */
public final class Finding {

	/** The kinds of finding. */
	public enum Kind {
		/** The node is in {@link Finding#getState()}. */
		STATE,
		/** The node is not in {@link Finding#getState()}. */
		NOT_STATE,
		/** Likelihood (virtual) evidence: {@link Finding#getLikelihood()}. */
		LIKELIHOOD,
		/**
		 * Soft evidence by Jeffrey's rule, the desktop's "use soft evidence instead of likelihood
		 * evidence" option: {@link Finding#getLikelihood()} holds the target probabilities.
		 */
		SOFT,
		/**
		 * Conditional likelihood: weights per state of the node for each combination of states
		 * of {@link Finding#getGiven()}, the desktop's conditional likelihood evidence.
		 */
		CONDITIONAL,
		/** A number has this value: {@link Finding#getNumeric()}. */
		VALUE,
		/** A number is in this range: {@link Finding#getNumeric()}. */
		RANGE
	}

	private final Kind kind;
	private final String state;
	private final double[] likelihood;
	/** For CONDITIONAL: the condition nodes, in the order first given. */
	private final List<String> given;
	/** For CONDITIONAL: the rows, each a combination of the given nodes' states and its weights. */
	private final List<Row> rows;
	/** For one weight per bin of a number: the bins they were given for, see {@link #on(Node)}; null otherwise. */
	private final List<String> bins;
	/** For VALUE and RANGE. */
	private final NumericFinding numeric;

	/** One row of a conditional likelihood. */
	static final class Row {
		final Map<String, String> given;
		final double[] weights;

		Row(Map<String, String> given, double[] weights) {
			this.given = Collections.unmodifiableMap(new LinkedHashMap<String, String>(given));
			this.weights = weights.clone();
		}
	}

	private Finding(Kind kind, String state, double[] likelihood) {
		this(kind, state, likelihood, null, null, null);
	}

	private Finding(Kind kind, String state, double[] likelihood, List<String> given, List<Row> rows, List<String> bins) {
		this.bins = bins;
		this.kind = kind;
		this.state = state;
		this.likelihood = likelihood;
		this.given = given == null ? null : Collections.unmodifiableList(new ArrayList<String>(given));
		this.rows = rows == null ? null : Collections.unmodifiableList(new ArrayList<Row>(rows));
		this.numeric = null;
	}

	private Finding(NumericFinding numeric) {
		this.numeric = numeric;
		this.kind = numeric.isValue() ? Kind.VALUE : Kind.RANGE;
		this.bins = null;
		this.state = null;
		this.likelihood = null;
		this.given = null;
		this.rows = null;
	}

	/** What was observed of a number: its value, or a range that it is in. It stays true when the node's bins move. */
	public static Finding numeric(NumericFinding finding) {
		return new Finding(finding);
	}

	/** The value or the range of a number; null for the other kinds. */
	public NumericFinding getNumeric() {
		return numeric;
	}

	/**
	 * Weights are kept by position. A number's bins can move while their number stays the same, and then the weights would
	 * count for other values (#2803). So such a finding remembers its bins, and {@link #check(Node)} refuses it on others.
	 * @return this finding as entered on the node now
	 */
	Finding on(Node node) {
		boolean weights = kind == Kind.LIKELIHOOD || kind == Kind.SOFT || kind == Kind.CONDITIONAL;
		return weights && NumericNodes.isNumber(node) ? new Finding(kind, state, likelihood, given, rows, NetworkSession.states(node))
				: this;
	}

	/** The node is in {@code state}. */
	public static Finding state(String state) {
		return new Finding(Kind.STATE, state, null);
	}

	/** The node is not in {@code state}. */
	public static Finding notState(String state) {
		return new Finding(Kind.NOT_STATE, state, null);
	}

	/** Soft evidence: one weight per state, in the node's state order. */
	public static Finding likelihood(double... weights) {
		return new Finding(Kind.LIKELIHOOD, null, weights.clone());
	}

	/** The condition nodes of a conditional likelihood; null for other kinds. */
	public List<String> getGiven() {
		return given;
	}

	/** The same finding with a condition node renamed (after rename_node). */
	Finding renameGiven(String from, String to) {
		if (kind != Kind.CONDITIONAL || !given.contains(from)) {
			return this;
		}
		List<String> names = new ArrayList<String>();
		for (String name : given) {
			names.add(name.equals(from) ? to : name);
		}
		List<Row> renamed = new ArrayList<Row>();
		for (Row row : rows) {
			Map<String, String> states = new LinkedHashMap<String, String>();
			for (Map.Entry<String, String> e : row.given.entrySet()) {
				states.put(e.getKey().equals(from) ? to : e.getKey(), e.getValue());
			}
			renamed.add(new Row(states, row.weights));
		}
		return new Finding(Kind.CONDITIONAL, null, null, names, renamed, bins);
	}

	/**
	 * Soft evidence by Jeffrey's rule: the probability each state should have once the other
	 * findings are in, in the node's state order. Normalised when entered.
	 */
	public static Finding soft(double... probabilities) {
		return new Finding(Kind.SOFT, null, probabilities.clone());
	}

	/** The kind of finding. */
	public Kind getKind() {
		return kind;
	}

	/** The state observed or ruled out; null for a likelihood. */
	public String getState() {
		return state;
	}

	/** The weights of a likelihood, or the target probabilities of soft evidence (a copy); null otherwise. */
	public double[] getLikelihood() {
		return likelihood == null ? null : likelihood.clone();
	}

	/**
	 * Reads a finding from its JSON form (see the class comment).
	 *
	 * @param node  the node's name, for error messages
	 * @param value a string or an object
	 * @throws ActionException {@link ActionException#INVALID_EVIDENCE} if the form is wrong
	 */
	public static Finding parse(String node, Object value) throws ActionException {
		if (value instanceof String) {
			return state((String) value);
		}
		if (value instanceof JSONObject) {
			JSONObject object = (JSONObject) value;
			if (object.length() == 1 && object.opt("state") instanceof String) {
				return state(object.getString("state"));
			}
			if (object.length() == 1 && object.opt("not") instanceof String) {
				return notState(object.getString("not"));
			}
			if (object.length() == 1 && object.opt("conditional") instanceof JSONArray) {
				return parseConditional(node, object.getJSONArray("conditional"));
			}
			if (object.length() == 1 && (object.has("value") || object.opt("range") instanceof JSONArray)) {
				return parseNumeric(node, object);
			}
			for (String key : new String[] { "likelihood", "soft" }) {
				if (object.length() == 1 && object.opt(key) instanceof JSONArray) {
					JSONArray array = object.getJSONArray(key);
					double[] values = new double[array.length()];
					for (int i = 0; i < values.length; i++) {
						values[i] = Args.number(array.get(i), "the " + key + " of " + node + "[" + i + "]");
					}
					return "soft".equals(key) ? soft(values) : likelihood(values);
				}
			}
		}
		throw new ActionException(ActionException.INVALID_EVIDENCE,
				"the finding for " + node + " is not one of the accepted forms",
				"Give a state name (\"yes\"), {\"not\": \"yes\"}, {\"likelihood\": [w1, w2, ...]} "
						+ "with one weight per state, {\"soft\": [p1, p2, ...]} with the probability "
						+ "each state should end up with, or {\"conditional\": [{\"given\": {\"B\": \"b1\"}, "
						+ "\"weights\": [w1, w2, ...]}, ...]} with a row per combination of the given nodes' states.");
	}

	private static Finding parseNumeric(String node, JSONObject object) throws ActionException {
		try {
			if (object.has("value")) {
				return numeric(NumericFinding.value(Args.number(object.get("value"), "the value of " + node)));
			}
			JSONArray ends = object.getJSONArray("range");
			if (ends.length() != 2) {
				throw new ActionException(ActionException.INVALID_EVIDENCE, "the range of " + node + " has " + ends.length() + " numbers",
						"Give its two ends, both included: {\"range\": [80, 92]}. An end that is open is null.");
			}
			return numeric(NumericFinding.range(
					ends.isNull(0) ? Double.NEGATIVE_INFINITY : Args.number(ends.get(0), "the start of the range of " + node),
					ends.isNull(1) ? Double.POSITIVE_INFINITY : Args.number(ends.get(1), "the end of the range of " + node)));
		} catch (NumericModelException e) {
			throw new ActionException(ActionException.INVALID_EVIDENCE, node + ": " + e.getMessage(), null, e);
		}
	}

	private static Finding parseConditional(String node, JSONArray array) throws ActionException {
		if (array.length() == 0) {
			throw new ActionException(ActionException.INVALID_EVIDENCE,
					"the conditional likelihood of " + node + " has no rows");
		}
		List<String> names = null;
		List<Row> rows = new ArrayList<Row>();
		Set<Map<String, String>> seen = new HashSet<Map<String, String>>();
		for (int r = 0; r < array.length(); r++) {
			Object value = array.get(r);
			JSONObject row = value instanceof JSONObject ? (JSONObject) value : null;
			if (row == null || !(row.opt("given") instanceof JSONObject) || !(row.opt("weights") instanceof JSONArray)
					|| row.length() != 2) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						"row " + (r + 1) + " of the conditional likelihood of " + node + " is not {given, weights}");
			}
			JSONObject givenStates = row.getJSONObject("given");
			Map<String, String> states = new LinkedHashMap<String, String>();
			for (Iterator<String> keys = givenStates.keys(); keys.hasNext();) {
				String key = keys.next();
				if (!(givenStates.get(key) instanceof String)) {
					throw new ActionException(ActionException.INVALID_EVIDENCE,
							"row " + (r + 1) + " of the conditional likelihood of " + node + " gives " + key
									+ " a state that is not a string");
				}
				states.put(key, givenStates.getString(key));
			}
			if (names == null) {
				names = new ArrayList<String>(states.keySet());
				if (names.isEmpty()) {
					throw new ActionException(ActionException.INVALID_EVIDENCE,
							"the conditional likelihood of " + node + " is given no node",
							"Use {\"likelihood\": [...]} for a likelihood that depends on no other node.");
				}
			} else if (!new HashSet<String>(names).equals(states.keySet())) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						"row " + (r + 1) + " of the conditional likelihood of " + node + " is given "
								+ states.keySet() + "; the first row is given " + names);
			}
			if (!seen.add(states)) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						"the conditional likelihood of " + node + " has two rows for " + states);
			}
			JSONArray weights = row.getJSONArray("weights");
			double[] values = new double[weights.length()];
			for (int i = 0; i < values.length; i++) {
				values[i] = Args.number(weights.get(i), "the conditional likelihood of " + node);
			}
			rows.add(new Row(states, values));
		}
		return new Finding(Kind.CONDITIONAL, null, null, names, rows, null);
	}

	/**
	 * The conditional likelihood as the desktop's flat table: the node's states fastest, then
	 * each given node in {@code givenNodes} order, as {@code JunctionTreeAlgorithm.addVirtualNode}
	 * reads it. Every combination of the given nodes' states needs a row. Like the desktop's
	 * dialog, the weights are divided by their sum when any is above 1, so the virtual node's
	 * table stays in [0, 1].
	 *
	 * @param givenNodes the nodes of {@link #getGiven()}, in that order
	 * @throws ActionException if a row names a state the node lacks, or a combination is missing
	 */
	float[] conditionalTable(Node node, List<Node> givenNodes) throws ActionException {
		int combinations = 1;
		for (Node g : givenNodes) {
			combinations *= g.getStatesSize();
		}
		int states = node.getStatesSize();
		float[] table = new float[states * combinations];
		boolean[] filled = new boolean[combinations];
		boolean above = false;
		double sum = 0;
		for (Row row : rows) {
			int index = 0;
			int stride = 1;
			for (Node g : givenNodes) {
				index += stride * NetworkSession.stateIndex(g, row.given.get(g.getName()));
				stride *= g.getStatesSize();
			}
			filled[index] = true;
			for (int s = 0; s < states; s++) {
				table[index * states + s] = (float) row.weights[s];
				above |= row.weights[s] > 1;
				sum += row.weights[s];
			}
		}
		for (int c = 0; c < combinations; c++) {
			if (!filled[c]) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						"the conditional likelihood of " + node.getName() + " has " + rows.size() + " rows; it needs one for each of the "
								+ combinations + " combinations of " + given + "'s states");
			}
		}
		if (above) {
			for (int i = 0; i < table.length; i++) {
				table[i] = (float) (table[i] / sum);
			}
		}
		return table;
	}

	/**
	 * Checks that the finding fits {@code node}: a node that takes evidence, a state it has, a
	 * likelihood of the right length with weights &gt;= 0, not all zero.
	 *
	 * @throws ActionException if it does not fit
	 */
	public void check(Node node) throws ActionException {
		ContinuousNodes.requireEditable(node, "evidence"); // #1208
		if (!(node instanceof TreeVariable) || node instanceof UtilityNode) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE,
					node.getName() + " cannot take evidence (it is not a chance or decision node)");
		}
		if (bins != null && !bins.equals(NetworkSession.states(node))) {
			throw new ActionException(ActionException.INVALID_EVIDENCE, "it was entered for other bins of " + node.getName());
		}
		if (node instanceof DecisionNode && numeric == null && kind != Kind.STATE && kind != Kind.NOT_STATE) {
			throw new ActionException(ActionException.INVALID_EVIDENCE,
					"the decision " + node.getName() + " can't have a likelihood or soft evidence",
					"Choose one of its options, or rule one out with {\"not\": option}: " + NetworkSession.states(node) + ".");
		}
		if (numeric != null) {
			if (!NumericNodes.isNumber(node)) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						node.getName() + " isn't a number, so it can't be " + numeric, "Give one of its states: " + NetworkSession.states(node) + ".");
			}
			try {
				NumericEvidence.check((ProbabilisticNode) node, numeric);
			} catch (NumericModelException e) {
				throw new ActionException(ActionException.INVALID_EVIDENCE, e.getMessage(), null, e);
			}
		} else if (kind == Kind.CONDITIONAL) {
			if (given.contains(node.getName())) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						"the conditional likelihood of " + node.getName() + " is given the node itself");
			}
			boolean positive = false;
			for (Row row : rows) {
				if (row.weights.length != node.getStatesSize()) {
					throw new ActionException(ActionException.INVALID_EVIDENCE,
							"a row of the conditional likelihood of " + node.getName() + " has " + row.weights.length
									+ " weights; it needs " + node.getStatesSize(),
							"Give one weight per state, in this order: " + NetworkSession.states(node) + ".");
				}
				for (double weight : row.weights) {
					if (weight < 0 || Double.isNaN(weight) || Double.isInfinite(weight)) {
						throw new ActionException(ActionException.INVALID_EVIDENCE,
								"the conditional likelihood of " + node.getName() + " has a negative or non-finite weight");
					}
					positive |= weight > 0;
				}
			}
			if (!positive) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						"the conditional likelihood of " + node.getName() + " is all zeros");
			}
		} else if (kind == Kind.LIKELIHOOD || kind == Kind.SOFT) {
			String what = kind == Kind.SOFT ? "the soft evidence" : "the likelihood";
			if (likelihood.length != node.getStatesSize()) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						what + " of " + node.getName() + " has " + likelihood.length
								+ " values; it needs " + node.getStatesSize(),
						"Give one value per state, in this order: " + NetworkSession.states(node) + ".");
			}
			boolean positive = false;
			for (double weight : likelihood) {
				if (weight < 0 || Double.isNaN(weight) || Double.isInfinite(weight)) {
					throw new ActionException(ActionException.INVALID_EVIDENCE,
							what + " of " + node.getName() + " has a negative or non-finite value");
				}
				positive |= weight > 0;
			}
			if (!positive) {
				throw new ActionException(ActionException.INVALID_EVIDENCE,
						what + " of " + node.getName() + " is all zeros");
			}
		} else {
			NetworkSession.stateIndex(node, state);
		}
	}

	/**
	 * Enters the finding into the node, ready for propagation. {@link #check(Node)} must have
	 * passed.
	 */
	void apply(Node node) throws ActionException {
		TreeVariable variable = (TreeVariable) node;
		switch (kind) {
		case STATE:
			variable.addFinding(NetworkSession.stateIndex(node, state));
			break;
		case NOT_STATE:
			variable.addFinding(NetworkSession.stateIndex(node, state), true);
			break;
		case CONDITIONAL:
			throw new IllegalStateException("a conditional likelihood is entered by NetworkSession, which knows the given nodes");
		case VALUE:
		case RANGE:
			throw new IllegalStateException("the value of a number is entered by NumericEvidence, on a copy of the network");
		case SOFT:
			throw new IllegalStateException("soft evidence is entered by NetworkSession, as a likelihood ratio");
		default:
			float[] weights = new float[likelihood.length];
			for (int i = 0; i < weights.length; i++) {
				weights[i] = (float) likelihood[i];
			}
			variable.addLikeliHood(weights);
		}
	}

	/** The JSON form: a state name, {@code {"not": ...}}, {@code {"likelihood": [...]}} or {@code {"soft": [...]}}. */
	public Object toJSON() {
		switch (kind) {
		case STATE:
			return state;
		case NOT_STATE:
			return new JSONObject().put("not", state);
		case VALUE:
			return new JSONObject().put("value", numeric.getLow());
		case RANGE:
			return new JSONObject().put("range", new JSONArray().put(end(numeric.getLow())).put(end(numeric.getHigh())));
		case CONDITIONAL:
			JSONArray array = new JSONArray();
			for (Row row : rows) {
				array.put(new JSONObject().put("given", new JSONObject(row.given)).put("weights", new JSONArray(row.weights)));
			}
			return new JSONObject().put("conditional", array);
		case SOFT:
			return new JSONObject().put("soft", new JSONArray(likelihood));
		default:
			return new JSONObject().put("likelihood", new JSONArray(likelihood));
		}
	}

	/** JSON has no infinity: an open end is null. */
	static Object end(double value) {
		return Double.isInfinite(value) ? JSONObject.NULL : (Object) value;
	}

	/** A short phrase: "yes", "not yes", "likelihood [0.8, 0.2]", "85", "80..92". */
	public String describe() {
		switch (kind) {
		case STATE:
			return state;
		case NOT_STATE:
			return "not " + state;
		case VALUE:
		case RANGE:
			return numeric.toString();
		case CONDITIONAL:
			return "conditional likelihood given " + given;
		case SOFT:
			return "soft " + java.util.Arrays.toString(likelihood);
		default:
			return "likelihood " + java.util.Arrays.toString(likelihood);
		}
	}
}
