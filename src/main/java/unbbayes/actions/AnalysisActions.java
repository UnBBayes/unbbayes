package unbbayes.actions;

import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.numeric.OptionWeights;
import unbbayes.prs.id.BestOptions;
import unbbayes.prs.id.BestPlan;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.DecisionOrder;
import unbbayes.prs.id.MissingUtilities;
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
		Set<INode> ret = new LinkedHashSet<INode>();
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
			Set<INode> all = new LinkedHashSet<INode>(session.getNetwork().getNodes());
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
							+ "any 'evidence' passed here, and the best option (bestOptions has all that are equally good). A decision can be fixed to one "
							+ "of its options with a state name; its other options then show 0. {\"not\": option} rules one out and leaves the others open. An option under "
							+ "which the evidence is impossible has null instead of a number, is listed in the "
							+ "decision's impossible, and is never the best one. A decision can have no numbers yet: "
							+ "noUtilities then says what to decide or enter first. If the evidence depends on an "
							+ "open decision, no option is the best (best is null, noBest says why): its numbers "
							+ "answer a what-if and are no advice. While a decision "
							+ "is open, read what comes after it in bestPlan: the best choice of the next decision "
							+ "for each result, the probabilities if those choices are made, or that a decision "
							+ "comes first. If decisions can be made in any order, bestPlan's order says so and names the one the plan starts with.",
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
			session.ensureCompiled(); // first: it can take back evidence that doesn't fit, or that is impossible
			List<String> notes = session.takeCompileNotes(extra.keySet());
			final Map<String, Finding> used = new LinkedHashMap<String, Finding>(session.getEvidence());
			used.putAll(extra);
			final JSONObject bestPlan = new JSONObject();
			final String[] chosenOrder = { "" };
			final JSONObject precision = new JSONObject(); // stays empty in a network without a number
			final String[] onlyJustFit = new String[1];
			JSONArray result = session.withEvidence(extra, new NetworkSession.Work<JSONArray>() {
				public JSONArray call() throws ActionException {
					onlyJustFit[0] = session.onlyJustFitNote();
					JSONArray ret = new JSONArray();
					ProbabilisticNetwork answered = session.answered(); // with the findings; a copy if there is a number (#2803)
					Map<DecisionNode, Set<Integer>> ruledOut = OptionWeights.impossible(answered);
					Map<DecisionNode, MissingUtilities> missing = MissingUtilities.of(answered);
					BestOptions bestOptions = new BestOptions(answered);
					if (session.numericAnswer() != null) {
						InferenceActions.putPrecision(precision, session.numericAnswer().precisionOfUtilities());
					}
					for (DecisionNode own : decisions) {
						DecisionNode decision = (DecisionNode) session.answered(own);
						Set<Integer> impossible = ruledOut.getOrDefault(decision, Collections.<Integer>emptySet());
						JSONArray names = new JSONArray();
						JSONArray values = new JSONArray();
						double[] utilities = new double[decision.getStatesSize()];
						for (int i = 0; i < decision.getStatesSize(); i++) {
							if (impossible.contains(i)) {
								utilities[i] = Double.NaN;
								values.put(JSONObject.NULL); // the engine has a 0 here that is no expected utility (#3490)
								names.put(decision.getStateAt(i));
								continue;
							}
							if (missing.containsKey(decision)) {
								utilities[i] = Double.NaN;
								values.put(JSONObject.NULL); // the number that the engine has can be wrong (#3528)
								continue;
							}
							float value = decision.getMarginalAt(i);
							if (Float.isNaN(value) || Float.isInfinite(value)) {
								throw NetworkSession.impossible(null);
							}
							values.put(NetworkSession.decimal(value));
							utilities[i] = value;
						}
						boolean fixed = decision.isMade(); // chosen, or the only option that isn't ruled out (#3675)
						JSONArray best = new JSONArray();
						List<Node> findings = MissingUtilities.findingsBelow(decision);
						boolean onlyOne = names.length() > 0 && names.length() == decision.getStatesSize() - 1;
						JSONObject noBest = null;
						if (fixed) {
							best.put(decision.getStateAt(decision.getChoice()));
						} else if (onlyOne) {
							best.put(decision.getStateAt(IntStream.range(0, utilities.length).filter(i -> !impossible.contains(i)).findFirst().getAsInt()));
						} else if (missing.containsKey(decision)) {
							// noUtilities says why there is no best option
						} else if (!findings.isEmpty()) {
							noBest = new JSONObject().put("reason", MissingUtilities.getNoBestText(decision, findings, Node::getName, Locale.ROOT))
									.put("evidence", namesOf(findings));
						} else {
							for (int option : bestOptions.of(utilities)) {
								best.put(decision.getStateAt(option));
							}
						}
						ret.put(new JSONObject().put("node", decision.getName())
								.put("options", new JSONArray(NetworkSession.states(decision)))
								.put("expectedUtilities", values).put("impossible", names)
								.put("best", best.length() == 0 ? JSONObject.NULL : best.getString(0)).put("bestOptions", best)
								.put("noUtilities", describe(missing.get(decision), decision)).put("noBest", noBest == null ? JSONObject.NULL : noBest)
								.put("fixedByEvidence", fixed));
					}
					describe(session, BestPlan.of(answered), bestPlan);
					chosenOrder[0] = DecisionOrder.of(answered.getNodes()).getChosenText();
					return ret;
				}
			});
			StringBuilder summary = new StringBuilder();
			for (int i = 0; i < result.length(); i++) {
				JSONObject decision = result.getJSONObject(i);
				boolean onlyOne = decision.getJSONArray("impossible").length() == decision.getJSONArray("options").length() - 1
						&& decision.getJSONArray("impossible").length() > 0;
				JSONArray best = decision.getJSONArray("bestOptions");
				if (!decision.isNull("noUtilities") || !decision.isNull("noBest")) {
					summary.append(i == 0 ? "" : " ")
							.append(decision.getJSONObject(decision.isNull("noUtilities") ? "noBest" : "noUtilities").getString("reason"));
					if (!onlyOne) {
						continue;
					}
				}
				summary.append(i == 0 ? "" : " ")
						.append(onlyOne ? "Only option left for " : best.length() > 1 ? "Equally good best options for " : "Best option for ")
						.append(decision.getString("node")).append(": ");
				for (int k = 0; k < best.length(); k++) {
					summary.append(k == 0 ? "" : ", ").append(best.getString(k));
				}
				summary.append('.');
			}
			summary.append(impossibleOptions(result));
			if (bestPlan.length() > 0 && BestPlan.Status.TOO_LARGE.name().toLowerCase(Locale.ROOT)
					.equals(bestPlan.getJSONArray("nodes").getJSONObject(0).getString("status"))) {
				summary.append(" The diagram is too large for bestPlan, which has no numbers."); // all its nodes say so
			} else if (bestPlan.length() > 0 && bestPlan.getJSONArray("nodes").length() > 1) {
				String first = bestPlan.getString("firstOpenDecision");
				summary.append(" In decisions, the numbers of a decision after ").append(first)
						.append(" say what can still be reached if its option is settled on now; bestPlan has what to choose once ")
						.append(first).append(" is made.");
				List<String> later = new ArrayList<String>();
				for (Object node : bestPlan.getJSONArray("nodes")) {
					String name = ((JSONObject) node).getString("node");
					if ("decide_first".equals(((JSONObject) node).getString("status")) && decisions.stream().anyMatch(own -> own.getName().equals(name))
							&& !name.equals(first)) {
						later.add(name);
					}
				}
				if (!later.isEmpty()) {
					summary.append(" Until then, it has no numbers for ").append(String.join(", ", later)).append('.');
				}
				if (!chosenOrder[0].isEmpty()) {
					summary.append(' ').append(chosenOrder[0]);
				}
			}
			if (bestPlan.length() > 0 && !chosenOrder[0].isEmpty()) {
				bestPlan.put("order", chosenOrder[0]);
			}
			JSONObject data = new JSONObject().put("decisions", result)
					.put("bestPlan", bestPlan.length() == 0 ? JSONObject.NULL : bestPlan)
					.put("evidence", InferenceActions.evidenceJSON(used)).put("algorithm", InferenceActions.ALGORITHM);
			for (String key : precision.keySet()) {
				data.put(key, precision.get(key));
			}
			if (precision.has("approximateBecause")) {
				summary.append(" The numbers are approximate: ").append(precision.getString("approximateBecause")).append('.');
			}
			if (onlyJustFit[0] != null) {
				summary.append(' ').append(onlyJustFit[0]);
			}
			data.put("notes", new JSONArray(notes));
			notes.forEach(note -> summary.append(' ').append(note));
			return ok(summary.toString(), data, false);
		}

		/** @return why a decision has no expected utilities yet, and what the user can do about it; null if it has them */
		private static Object describe(MissingUtilities reason, DecisionNode decision) {
			return reason == null ? JSONObject.NULL
					: new JSONObject().put("reason", reason.getText(decision, Node::getName, Locale.ROOT))
							.put("decide", reason.getDecision().getName()).put("enter", namesOf(reason.getUnknown()))
							.put("remove", namesOf(reason.getFindings()));
		}

		private static JSONArray namesOf(List<Node> nodes) {
			JSONArray names = new JSONArray();
			nodes.forEach(node -> names.put(node.getName()));
			return names;
		}

		/** @return a sentence with the options that the evidence rules out, or nothing if there are none */
		private static String impossibleOptions(JSONArray decisions) {
			List<String> options = new ArrayList<String>();
			for (int i = 0; i < decisions.length(); i++) {
				JSONObject decision = decisions.getJSONObject(i);
				for (Object option : decision.getJSONArray("impossible")) {
					options.add(decision.getString("node") + " = " + option);
				}
			}
			return options.isEmpty() ? ""
					: " Impossible with this evidence, so without an expected utility: " + String.join(", ", options) + ".";
		}

		/** Writes a plan (#627) into {@code into}, which stays empty if no decision is open. */
		private static void describe(NetworkSession session, BestPlan plan, JSONObject into) {
			if (plan.getFirstOpenDecision() == null) {
				return;
			}
			JSONArray nodes = new JSONArray();
			for (BestPlan.Entry entry : plan.getEntries()) {
				JSONObject node = new JSONObject().put("node", entry.getNode().getName())
						.put("status", entry.getStatus().name().toLowerCase(Locale.ROOT))
						.put("states", new JSONArray(NetworkSession.states(session.getNetwork().getNode(entry.getNode().getName()))));
				if (entry.getStatus() == BestPlan.Status.EXPECTED_UTILITIES) {
					node.put("expectedUtilities", numbers(entry.getValues())).put("best", new JSONArray(entry.getBest()));
				} else if (entry.getStatus() == BestPlan.Status.PROBABILITIES) {
					node.put("probabilities", numbers(entry.getValues()));
				} else if (entry.getStatus() == BestPlan.Status.BEST_FOR_EACH_RESULT) {
					JSONArray results = new JSONArray();
					for (BestPlan.Result result : entry.getResults()) {
						results.put(new JSONObject().put("given", new JSONObject(result.getGiven()))
								.put("probability", NetworkSession.round(result.getProbability()))
								.put("expectedUtilities", numbers(result.getExpectedUtilities()))
								.put("best", new JSONArray(result.getBest())));
					}
					node.put("results", results);
				}
				if (!entry.getAssumedChoices().isEmpty()) {
					node.put("assumes", new JSONObject(entry.getAssumedChoices()));
				}
				if (entry.getDecision() != null) {
					// tie, decide_first: the decision to make first; probabilities: the best choice for each result of it
					node.put(entry.getStatus() == BestPlan.Status.PROBABILITIES ? "assumesBestOf" : "decision",
							entry.getDecision());
				}
				nodes.put(node);
			}
			into.put("firstOpenDecision", plan.getFirstOpenDecision()).put("nodes", nodes);
		}

		private static JSONArray numbers(double[] values) {
			JSONArray ret = new JSONArray();
			for (double value : values) {
				ret.put(Double.isNaN(value) ? JSONObject.NULL : (Object) NetworkSession.decimal((float) value)); // an option that is ruled out
			}
			return ret;
		}
	}
}
