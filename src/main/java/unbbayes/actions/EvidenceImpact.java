package unbbayes.actions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.AnswerPrecision;
import unbbayes.util.dseparation.impl.MSeparationUtility;

/**
 * {@code evidence_impact} (issue #722): why a probability changed. For a target state and the
 * evidence (the session's findings plus any passed in the call), it gives, for each finding,
 * the target's probability with all the evidence, without that one finding, and the
 * difference; and the active paths (d-connecting trails) along which the finding reaches the
 * target, given the other findings.
 * <p>
 * Every number comes from the junction tree, as in {@code query}: the probability "without"
 * a finding is a propagation with the other findings only. Nothing is kept: the session's
 * evidence and the network are as they were afterwards (the network is reset, as after every
 * query; in the editor the assistant runs reads on a copy).
 * <p>
 * Paths: a path is a chain of arcs from the finding to the target, followed in either
 * direction, that visits no node twice. It is active (d-connecting) when every node inside it
 * lets influence pass: a node where two arcs meet head to head (a collider, {@code A -> C <- B})
 * passes only if it or one of its descendants has a finding; any other node passes only if it
 * has no hard finding. A soft finding (a likelihood), or a "not" finding on a node with more
 * than two states, leaves its node uncertain: it acts as an observed child of the node, so it
 * opens colliders at the node and above it but blocks nothing. When every other finding is hard,
 * whether the finding is d-separated from the target at all comes from the core's
 * {@link MSeparationUtility}, as in {@code d_separated}; with a soft one among them, from the
 * path search itself. When it is, the finding cannot move the target and has no paths.
 */
final class EvidenceImpact extends AbstractAction {

	/** Differences smaller than this are reported as no change (float noise). */
	static final double NO_CHANGE = 1e-6;

	/** The most paths listed per finding; the shortest, found first by iterative deepening. */
	static final int MAX_PATHS = 3;

	/**
	 * The most search steps per finding, over all depths, to bound the search in dense graphs.
	 * A depth costs about as much as all the shallower ones together, so deepening repeats little.
	 */
	static final int MAX_STEPS = 200000;

	EvidenceImpact() {
		super("evidence_impact",
				"Explains why a probability changed: for a target state and the evidence (the session's "
						+ "findings plus any passed here), returns for each finding the target's probability "
						+ "with all the evidence ('with'), without that finding ('without') and the "
						+ "difference, biggest mover first, and the active paths from the finding to the "
						+ "target given the other findings (e.g. \"S -> L -> E\"). Use it after showing "
						+ "evidence, when the user asks why; quote only its numbers. Changes nothing.",
				Schema.object().required("target", Schema.string("The chance node whose probability changed"))
						.optional("state", Schema.string("The target's state; its first state when omitted"))
						.optional("evidence",
								Schema.anyObject("Findings to add to the session's for this call, as in set_evidence")),
				true);
	}

	@Override
	protected ActionResult run(final NetworkSession session, Args args) throws ActionException {
		ProbabilisticNetwork net = session.requireNetwork();
		final TreeVariable target = StructureActions.chanceNode(session, args.string("target"));
		String stateName = args.optString("state");
		final int state = stateName == null ? 0 : stateIndex(target, stateName);
		final boolean compiledNow = !session.isCompiled();
		session.ensureCompiled(); // first: it can take back evidence that doesn't fit, or that is impossible
		Map<String, Finding> extra = InferenceActions.parseEvidence(session, args.optObject("evidence"));
		final Map<String, Finding> all = new LinkedHashMap<String, Finding>(session.getEvidence());
		all.putAll(extra);
		if (all.containsKey(target.getName())) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					"the target " + target.getName() + " has evidence itself, so its probability is fixed",
					"Pick a target without evidence, or leave its finding out with 'evidence'.");
		}
		List<String> notes = session.takeCompileNotes(extra.keySet()); // after the refusal, which has no place for them
		final AnswerPrecision[] precision = new AnswerPrecision[1]; // only in a network with a number (#2803)
		NetworkSession.Work<Double> read = new NetworkSession.Work<Double>() {
			public Double call() throws ActionException {
				if (session.numericAnswer() != null) {
					AnswerPrecision now = session.numericAnswer().precision(target);
					// the first reason stays until the next impact: a difference is exact if both of its numbers are
					precision[0] = precision[0] == null || precision[0].isExact() ? now : precision[0];
				}
				return session.beliefs(target)[state];
			}
		};
		double with = session.withFindings(all, read);
		final AnswerPrecision withPrecision = precision[0];
		String onlyJustFit = session.onlyJustFitNote(); // of the evidence, all of it (#3494)
		double prior = session.withFindings(Collections.<String, Finding>emptyMap(), read);
		final AnswerPrecision both = precision[0];

		List<JSONObject> impacts = new ArrayList<JSONObject>();
		for (Map.Entry<String, Finding> finding : all.entrySet()) {
			Map<String, Finding> others = new LinkedHashMap<String, Finding>(all);
			others.remove(finding.getKey());
			// leaving out a finding of possible evidence leaves possible evidence
			precision[0] = withPrecision;
			double without = session.withFindings(others, read);
			double difference = NetworkSession.round(with - without);
			Node node = session.node(finding.getKey());
			Set<Node> observed = new LinkedHashSet<Node>(); // hard findings: they block chains
			Set<Node> uncertain = new LinkedHashSet<Node>(); // soft findings: they only open colliders
			for (Map.Entry<String, Finding> other : others.entrySet()) {
				Node at = session.node(other.getKey());
				(blocks(at, other.getValue()) ? observed : uncertain).add(at);
			}
			List<List<Node>> paths = new ArrayList<List<Node>>();
			boolean more = false;
			boolean separated;
			if (uncertain.isEmpty()) {
				separated = dSeparated(net, node, target, observed);
				if (!separated) {
					more = activePaths(node, target, observed, uncertain, paths);
				}
			} else {
				more = activePaths(node, target, observed, uncertain, paths);
				separated = paths.isEmpty() && !more;
			}
			JSONArray pathsJSON = new JSONArray();
			for (List<Node> path : paths) {
				pathsJSON.put(new JSONObject().put("nodes", new JSONArray(NetworkSession.names(path)))
						.put("text", describe(path)));
			}
			JSONObject impact = new JSONObject().put("node", node.getName()).put("finding", finding.getValue().toJSON())
					.put("with", with).put("without", without).put("difference", difference)
					.put("absoluteDifference", Math.abs(difference))
					.put("direction", Math.abs(difference) < NO_CHANGE ? "none" : difference > 0 ? "up" : "down")
					.put("dSeparated", separated).put("paths", pathsJSON).put("morePaths", more);
			if (node.getDescription() != null && !node.getDescription().trim().isEmpty()
					&& !node.getDescription().equals(node.getName())) {
				impact.put("label", node.getDescription());
			}
			if (precision[0] != null) {
				InferenceActions.putPrecision(impact, precision[0]);
			}
			impacts.add(impact);
		}
		// biggest mover first; ties keep the order the findings were entered
		Collections.sort(impacts, new Comparator<JSONObject>() {
			public int compare(JSONObject a, JSONObject b) {
				return Double.compare(b.getDouble("absoluteDifference"), a.getDouble("absoluteDifference"));
			}
		});
		JSONObject biggest = impacts.isEmpty() || impacts.get(0).getDouble("absoluteDifference") < NO_CHANGE ? null
				: impacts.get(0);
		Set<String> pathNodes = new LinkedHashSet<String>();
		if (biggest != null) {
			JSONArray paths = biggest.getJSONArray("paths");
			for (int i = 0; i < paths.length(); i++) {
				JSONArray nodes = paths.getJSONObject(i).getJSONArray("nodes");
				for (int k = 0; k < nodes.length(); k++) {
					pathNodes.add(nodes.getString(k));
				}
			}
		}
		JSONObject data = new JSONObject().put("target", target.getName()).put("state", target.getStateAt(state))
				.put("evidence", InferenceActions.evidenceJSON(all)).put("with", with).put("prior", prior)
				.put("impacts", new JSONArray(impacts))
				.put("biggest", biggest == null ? JSONObject.NULL : (Object) biggest.getString("node"))
				.put("pathNodes", new JSONArray(pathNodes)).put("algorithm", InferenceActions.ALGORITHM)
				.put("compiledNow", compiledNow).put("notes", new JSONArray(notes));
		if (both != null) {
			InferenceActions.putPrecision(data, both);
		}
		return ok(summary(target.getName() + " = " + target.getStateAt(state), all, with, prior, biggest)
				+ (onlyJustFit == null ? "" : " " + onlyJustFit) + (notes.isEmpty() ? "" : " " + String.join(" ", notes)), data, false);
	}

	/** "P(L = yes | S = yes, X = yes) = 0.6 (prior 0.055). Biggest mover: X = yes (without it ...), via X <- E <- L." */
	private static String summary(String target, Map<String, Finding> all, double with, double prior,
			JSONObject biggest) {
		if (all.isEmpty()) {
			return "There is no evidence, so nothing moved P(" + target + ") = " + NetworkSession.round(with) + ".";
		}
		StringBuilder ret = new StringBuilder("P(").append(target).append(" | ")
				.append(InferenceActions.describeEvidence(all)).append(") = ").append(NetworkSession.round(with))
				.append(" (prior ").append(NetworkSession.round(prior)).append(").");
		if (biggest == null) {
			return ret.append(" No single finding changes it.").toString();
		}
		ret.append(" Biggest mover: ").append(biggest.getString("node")).append(" = ")
				.append(all.get(biggest.getString("node")).describe()).append(" (without it ")
				.append(NetworkSession.round(biggest.getDouble("without"))).append(", difference ")
				.append(biggest.getDouble("difference")).append(")");
		JSONArray paths = biggest.getJSONArray("paths");
		if (paths.length() > 0) {
			ret.append(", via ").append(paths.getJSONObject(0).getString("text"));
		}
		return ret.append('.').toString();
	}

	/** The state's index, ignoring case if no state matches exactly. */
	private static int stateIndex(Node node, String state) throws ActionException {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (node.getStateAt(i).equalsIgnoreCase(state.trim())) {
				return i;
			}
		}
		return NetworkSession.stateIndex(node, state); // throws, listing the states
	}

	/**
	 * True if a finding fixes its node's state, so the node blocks a chain through it: a state, or
	 * "not" one of two states. A likelihood, or "not" one of three or more states, does not.
	 * For a number, its value does, but not a range or a bin: a child may use the value, which can still be any in there. That
	 * holds for "not" one of two bins as well, which leaves the other bin.
	 */
	static boolean blocks(Node node, Finding finding) {
		switch (finding.getKind()) {
		case VALUE:
			return true;
		case STATE:
			return !NumericNodes.isWideBin(node, finding.getState());
		case NOT_STATE:
			if (node.getStatesSize() != 2) {
				return false;
			}
			String left = node.getStateAt(node.getStateAt(0).equals(finding.getState()) ? 1 : 0);
			return !NumericNodes.isWideBin(node, left);
		default:
			return false;
		}
	}

	/** Whether {@code a} and {@code b} are d-separated given {@code observed}, by the core's test. */
	static boolean dSeparated(ProbabilisticNetwork net, Node a, Node b, Set<Node> observed) {
		Set<INode> all = new LinkedHashSet<INode>(net.getNodes());
		return MSeparationUtility.newInstance().isDSeparated(all, Collections.<INode>singleton(a),
				Collections.<INode>singleton(b), new LinkedHashSet<INode>(observed));
	}

	/**
	 * Collects the shortest active paths from {@code from} to {@code to} given {@code observed}
	 * into {@code out} (at most {@link #MAX_PATHS}).
	 *
	 * @param observed  nodes with a hard finding: they block chains and open colliders
	 * @param uncertain nodes with a soft finding: they only open colliders
	 * @return true if there are more active paths than listed (or the search ran out of steps)
	 */
	static boolean activePaths(Node from, Node to, Set<Node> observed, Set<Node> uncertain, List<List<Node>> out) {
		Set<Node> opensColliders = new LinkedHashSet<Node>(); // a node with a finding, or an ancestor of one
		for (Node node : observed) {
			ancestors(node, opensColliders);
		}
		for (Node node : uncertain) {
			ancestors(node, opensColliders);
		}
		// iterative deepening (issue #913): look for paths of 1 arc, then 2, ..., so the first
		// paths found are the shortest. A depth-first search that stops at a count and then sorts
		// can miss a short path that lies behind long ones.
		List<List<Node>> found = new ArrayList<List<Node>>();
		int[] steps = { 0 };
		for (int length = 1; found.size() <= MAX_PATHS; length++) {
			List<Node> path = new ArrayList<Node>();
			path.add(from);
			boolean[] deeper = { false };
			if (search(path, to, length, observed, opensColliders, found, steps, deeper)) {
				out.addAll(found.subList(0, Math.min(MAX_PATHS, found.size())));
				return true; // out of steps: there may be more, or shorter ones unseen at this depth
			}
			if (!deeper[0]) {
				break; // no open path was cut at this length: no longer path exists
			}
		}
		out.addAll(found.subList(0, Math.min(MAX_PATHS, found.size())));
		return found.size() > MAX_PATHS;
	}

	/** {@code node} and every node it descends from, into {@code into}. */
	private static void ancestors(Node node, Set<Node> into) {
		if (into.add(node)) {
			for (Node parent : node.getParents()) {
				ancestors(parent, into);
			}
		}
	}

	/**
	 * Depth-first search for active simple paths of exactly {@code length} arcs, dropping a path
	 * as soon as an inner node blocks it. Stops once {@link #MAX_PATHS} + 1 paths are found (one
	 * more than listed, to know there are more).
	 *
	 * @param length the number of arcs of the paths to find
	 * @param deeper set to true if an open path reached {@code length} arcs without reaching
	 *               {@code to}, so a longer path may exist
	 * @return true if the search ran out of {@link #MAX_STEPS}
	 */
	private static boolean search(List<Node> path, Node to, int length, Set<Node> observed, Set<Node> opensColliders,
			List<List<Node>> found, int[] steps, boolean[] deeper) {
		Node last = path.get(path.size() - 1);
		List<Node> neighbours = new ArrayList<Node>(last.getChildren());
		neighbours.addAll(last.getParents());
		for (Node next : neighbours) {
			if (found.size() > MAX_PATHS) {
				return false;
			}
			if (++steps[0] > MAX_STEPS) {
				return true;
			}
			if (path.contains(next)) {
				continue;
			}
			if (path.size() >= 2 && !passes(path.get(path.size() - 2), last, next, observed, opensColliders)) {
				continue;
			}
			boolean full = path.size() == length; // adding next makes a path of `length` arcs
			if (next == to) {
				if (full) {
					List<Node> done = new ArrayList<Node>(path);
					done.add(next);
					found.add(done);
				}
				continue; // a path can't go through the target and come back to it
			}
			if (full) {
				deeper[0] = true;
				continue;
			}
			path.add(next);
			boolean cut = search(path, to, length, observed, opensColliders, found, steps, deeper);
			path.remove(path.size() - 1);
			if (cut) {
				return true;
			}
		}
		return false;
	}

	/** True if influence passes through {@code middle} on the way {@code before - middle - after}. */
	static boolean passes(Node before, Node middle, Node after, Set<Node> observed, Set<Node> opensColliders) {
		boolean collider = middle.getParents().contains(before) && middle.getParents().contains(after);
		return collider ? opensColliders.contains(middle) : !observed.contains(middle);
	}

	/** "X <- E <- L": the path with each arc's direction. */
	static String describe(List<Node> path) {
		StringBuilder ret = new StringBuilder(path.get(0).getName());
		for (int i = 1; i < path.size(); i++) {
			boolean forward = path.get(i - 1).getChildren().contains(path.get(i));
			ret.append(forward ? " -> " : " <- ").append(path.get(i).getName());
		}
		return ret.toString();
	}
}
