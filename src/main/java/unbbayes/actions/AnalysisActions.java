package unbbayes.actions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.id.DecisionNode;
import unbbayes.util.dseparation.impl.MSeparationUtility;

/**
 * Read-only analyses (issue #486), moved into the core from the MCP prototype (#186) so every
 * client gets them (decision 8 of the LLM plan: the engine lives upstream):
 * {@code d_separated}, {@code expected_utilities} and {@code evaluate} (#968).
 */
public final class AnalysisActions {

	private AnalysisActions() {
	}

	/** Every action of this class. */
	public static List<Action> all() {
		List<Action> ret = new ArrayList<Action>();
		ret.add(new DSeparated());
		ret.add(new ExpectedUtilities());
		ret.add(new Evaluate());
		return ret;
	}

	/** The nodes named, as a set; unknown names fail. */
	private static Set<INode> nodes(NetworkSession session, List<String> names) throws ActionException {
		Set<INode> ret = new HashSet<INode>();
		if (names != null) {
			for (String name : names) {
				ret.add(session.node(name));
			}
		}
		return ret;
	}

	/** Fails if the two sets share a node. */
	private static void disjoint(String nameA, Set<INode> a, String nameB, Set<INode> b) throws ActionException {
		for (INode node : a) {
			if (b.contains(node)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						node.getName() + " is in both " + nameA + " and " + nameB, "x, y and z must not share nodes.");
			}
		}
	}

	/** The names of {@code nodes}, in the network's order. */
	private static List<String> inOrder(NetworkSession session, Set<INode> nodes) {
		List<String> ret = new ArrayList<String>();
		for (Node node : session.getNetwork().getNodes()) {
			if (nodes.contains(node)) {
				ret.add(node.getName());
			}
		}
		return ret;
	}

	/** {@code d_separated}. */
	static final class DSeparated extends AbstractAction {
		DSeparated() {
			super("d_separated",
					"Answers independence questions from the graph alone (no numbers): whether the nodes "
							+ "x and y are d-separated (conditionally independent) given the observed nodes z, "
							+ "and which nodes are d-separated from x given z. Use it to explain why evidence "
							+ "on one node does or does not change another (e.g. explaining away).",
					Schema.object().required("x", Schema.strings("One or more nodes"))
							.optional("y", Schema.strings("One or more nodes; omit to get only the list"))
							.optional("z", Schema.strings("The observed nodes; empty when omitted")),
					true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) throws ActionException {
			session.requireNetwork();
			Set<INode> x = nodes(session, args.strings("x"));
			Set<INode> y = nodes(session, args.optStrings("y"));
			Set<INode> z = nodes(session, args.optStrings("z"));
			disjoint("x", x, "z", z);
			disjoint("y", y, "z", z);
			disjoint("x", x, "y", y);
			Set<INode> all = new HashSet<INode>(session.getNetwork().getNodes());
			// One node at a time with isDSeparated, which tests the moral graph of the ancestors of
			// x, y and z. getAllDSeparatedNodes moralises the ancestors of every node it is given and
			// misses nodes (see the MCP prototype, #186).
			MSeparationUtility separation = MSeparationUtility.newInstance();
			Boolean separated = y.isEmpty() ? null : separation.isDSeparated(all, x, y, z);
			List<String> fromX = new ArrayList<String>();
			for (Node node : session.getNetwork().getNodes()) {
				if (!x.contains(node) && !z.contains(node)
						&& separation.isDSeparated(all, x, Collections.<INode>singleton(node), z)) {
					fromX.add(node.getName());
				}
			}
			JSONObject data = new JSONObject().put("x", new JSONArray(inOrder(session, x)))
					.put("y", new JSONArray(inOrder(session, y))).put("z", new JSONArray(inOrder(session, z)))
					.put("dSeparated", separated == null ? JSONObject.NULL : (Object) separated)
					.put("dSeparatedFromX", new JSONArray(fromX));
			String given = z.isEmpty() ? "" : " given " + inOrder(session, z);
			String summary = separated == null
					? "Nodes d-separated from " + inOrder(session, x) + given + ": " + fromX + "."
					: inOrder(session, x) + " and " + inOrder(session, y) + " are "
							+ (separated ? "" : "not ") + "d-separated" + given + ".";
			return ok(summary, data, false);
		}
	}

	/** {@code expected_utilities}. */
	static final class ExpectedUtilities extends AbstractAction {
		ExpectedUtilities() {
			super("expected_utilities",
					"For an influence diagram (a network with decision and utility nodes): the expected "
							+ "utility of each option of each decision, given the session's evidence plus "
							+ "any 'evidence' passed here, and the best option. A decision can be fixed to one "
							+ "of its options with a state name; its other options then show 0.",
					Schema.object().optional("evidence",
							Schema.anyObject("Extra findings for this call only, as in set_evidence")),
					true);
		}

		@Override
		protected ActionResult run(final NetworkSession session, Args args) throws ActionException {
			session.requireNetwork();
			final List<DecisionNode> decisions = new ArrayList<DecisionNode>();
			for (Node node : session.getNetwork().getNodes()) {
				if (node instanceof DecisionNode) {
					decisions.add((DecisionNode) node);
				}
			}
			if (decisions.isEmpty()) {
				throw new ActionException(ActionException.UNSUPPORTED_NODE,
						session.getNetwork().getName() + " has no decision node",
						"Expected utilities need an influence diagram; use query for probabilities.");
			}
			final Map<String, Finding> extra = InferenceActions.parseEvidence(session, args.optObject("evidence"));
			final Map<String, Finding> used = new LinkedHashMap<String, Finding>(session.getEvidence());
			used.putAll(extra);
			for (Map.Entry<String, Finding> entry : used.entrySet()) {
				if (session.node(entry.getKey()) instanceof DecisionNode
						&& entry.getValue().getKind() != Finding.Kind.STATE) {
					throw new ActionException(ActionException.INVALID_EVIDENCE,
							"a decision (" + entry.getKey() + ") can only be fixed to one of its options");
				}
			}
			JSONArray result = session.withEvidence(extra, new NetworkSession.Work<JSONArray>() {
				public JSONArray call() throws ActionException {
					JSONArray ret = new JSONArray();
					for (DecisionNode decision : decisions) {
						JSONArray values = new JSONArray();
						String best = null;
						float bestValue = Float.NEGATIVE_INFINITY;
						for (int i = 0; i < decision.getStatesSize(); i++) {
							float value = decision.getMarginalAt(i);
							if (Float.isNaN(value) || Float.isInfinite(value)) {
								throw NetworkSession.impossible(null);
							}
							values.put(NetworkSession.decimal(value));
							if (value > bestValue) {
								bestValue = value;
								best = decision.getStateAt(i);
							}
						}
						Finding fixed = used.get(decision.getName());
						ret.put(new JSONObject().put("node", decision.getName())
								.put("options", new JSONArray(NetworkSession.states(decision)))
								.put("expectedUtilities", values)
								.put("best", fixed != null ? fixed.getState() : best)
								.put("fixedByEvidence", fixed != null));
					}
					return ret;
				}
			});
			StringBuilder summary = new StringBuilder();
			for (int i = 0; i < result.length(); i++) {
				JSONObject decision = result.getJSONObject(i);
				summary.append(i == 0 ? "" : " ").append("Best option for ").append(decision.getString("node"))
						.append(": ").append(decision.getString("best")).append('.');
			}
			JSONObject data = new JSONObject().put("decisions", result)
					.put("evidence", InferenceActions.evidenceJSON(used)).put("algorithm", InferenceActions.ALGORITHM);
			return ok(summary.toString(), data, false);
		}
	}
}
