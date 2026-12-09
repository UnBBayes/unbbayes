package unbbayes.actions;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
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
 * {"soft": [0.7, 0.3]}         soft evidence by Jeffrey's rule (issue #967): the probability
 *                              each state should end up with, given the other findings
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
		SOFT
	}

	private final Kind kind;
	private final String state;
	private final double[] likelihood;

	private Finding(Kind kind, String state, double[] likelihood) {
		this.kind = kind;
		this.state = state;
		this.likelihood = likelihood;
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
						+ "with one weight per state, or {\"soft\": [p1, p2, ...]} with the probability "
						+ "each state should end up with.");
	}

	/**
	 * Checks that the finding fits {@code node}: a node that takes evidence, a state it has, a
	 * likelihood of the right length with weights &gt;= 0, not all zero.
	 *
	 * @throws ActionException if it does not fit
	 */
	public void check(Node node) throws ActionException {
		if (!(node instanceof TreeVariable) || node instanceof UtilityNode) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE,
					node.getName() + " cannot take evidence (it is not a chance or decision node)");
		}
		if (kind == Kind.LIKELIHOOD || kind == Kind.SOFT) {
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
		case SOFT:
			return new JSONObject().put("soft", new JSONArray(likelihood));
		default:
			return new JSONObject().put("likelihood", new JSONArray(likelihood));
		}
	}

	/** A short phrase: "yes", "not yes", "likelihood [0.8, 0.2]". */
	public String describe() {
		switch (kind) {
		case STATE:
			return state;
		case NOT_STATE:
			return "not " + state;
		case SOFT:
			return "soft " + java.util.Arrays.toString(likelihood);
		default:
			return "likelihood " + java.util.Arrays.toString(likelihood);
		}
	}
}
