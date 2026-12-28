package unbbayes.actions;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.evaluation.EvidenceEvaluation;
import unbbayes.evaluation.ExactEvaluation;
import unbbayes.evaluation.FastLWApproximateEvaluation;
import unbbayes.evaluation.IEvaluation;
import unbbayes.evaluation.exception.EvaluationCancelledException;
import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.AnswerPrecision;

/**
 * {@code evaluate} (issue #968): the desktop's "Evaluate network" (unbbayes.evaluation) on the
 * session's network. For one target node and a set of evidence nodes it estimates how often the
 * evidence would identify the target's true state: the confusion matrix CM[i][j] = P(the most
 * probable state given the evidence is i | the true state is j), its probability of correct
 * classification (PCC, the mean of the diagonal: every target state counts the same, whatever its
 * prior, and a state that can't happen under the conditions doesn't count, #3803), and for each evidence node its
 * PCC alone, the PCC of the others without it, its marginal improvement, its cost and its cost
 * rate (cost / (individual PCC * 100)), ranked by marginal improvement as in the desktop.
 * <p>
 * The approximate method is the desktop's ({@link FastLWApproximateEvaluation}: likelihood
 * weighting sample, exact posteriors); with the same network, sample size and seed it gives the
 * desktop's numbers. The exact method ({@link ExactEvaluation}) enumerates every configuration of
 * the target and the evidence, so it is limited to small sets. Conditions are hard findings the
 * sample is drawn with, as the desktop dialog's "condition" column.
 * <p>
 * In a network with a number (#2803) the answer also says whether it is exact. Two different errors can make it
 * approximate: a child that uses the value of a number that has only bins, with either method, and the sample. More
 * trials make only the second one smaller, and {@code standardError} is about that one alone, so the reason names both.
 * <p>
 * The evaluation runs on a copy of the network, so the session, its evidence and its junction
 * tree are untouched. It stops with {@code too_large} after {@link #timeLimitMillis}, so a large
 * sample cannot hold the network's queue.
 */
final class Evaluate extends AbstractAction {

	static final int DEFAULT_SAMPLE_SIZE = 10000;
	static final int MAX_SAMPLE_SIZE = 1000000;
	/** Sample size times sampled nodes: the sample matrix holds one byte per cell. */
	static final long MAX_SAMPLE_CELLS = 50000000L;
	/** Configurations of the target and the evidence the exact method may enumerate. */
	static final long MAX_EXACT_CONFIGURATIONS = 10000L;
	/** How long an evaluation may run before it is cancelled; tests lower it. */
	static long timeLimitMillis = 60000L;

	static final String APPROXIMATE = "approximate";
	static final String EXACT = "exact";

	Evaluate() {
		super("evaluate",
				"Evaluates how well a set of evidence nodes identifies a target node's state (the desktop's "
						+ "'Evaluate network'): the confusion matrix (rows: the state the evidence points to, "
						+ "columns: the true state), the probability of correct classification (PCC) and, for each "
						+ "evidence node, its PCC alone, the PCC without it, its marginal improvement and cost "
						+ "rate, best first. The PCC is the mean over the target's states, each with the same weight, "
						+ "without the ones that can't happen under the conditions; 'impossibleStates' names those. "
						+ "'approximate' (default) samples with likelihood weighting; give "
						+ "'seed' for repeatable numbers. 'exact' enumerates, so only for a few small nodes. "
						+ "Changes nothing.",
				Schema.object().required("target", Schema.string("The chance node to identify"))
						.required("evidence", Schema.strings("The chance nodes that would be observed (at least one)"))
						.optional("method", Schema.choice("How to evaluate; approximate when omitted", APPROXIMATE, EXACT))
						.optional("sampleSize", Schema.number("Trials for the approximate method; " + DEFAULT_SAMPLE_SIZE
								+ " when omitted, at most " + MAX_SAMPLE_SIZE))
						.optional("seed", Schema.number("Seed for the approximate method's sampler, for repeatable numbers"))
						.optional("conditions", Schema.anyObject(
								"Hard findings the evaluation assumes, as {node: state}; not on the target or evidence"))
						.optional("costs", Schema.anyObject("The cost of observing each evidence node, as {node: number}; 0 when omitted")),
				true);
	}

	@Override
	protected ActionResult run(final NetworkSession session, Args args) throws ActionException {
		ProbabilisticNetwork net = session.requireNetwork();
		for (Node node : net.getNodes()) {
			if (!(node instanceof ProbabilisticNode)) {
				throw new ActionException(ActionException.UNSUPPORTED_NODE,
						node.getName() + " is not a chance node; evaluation works on Bayesian networks only",
						"Evaluate a network without decision, utility or continuous nodes.");
			}
		}
		ProbabilisticNode target = StructureActions.chanceNode(session, args.string("target"));
		Set<String> evidence = new LinkedHashSet<String>();
		for (String name : args.strings("evidence")) {
			ProbabilisticNode node = StructureActions.chanceNode(session, name);
			if (node == target) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"the target " + target.getName() + " cannot also be evidence");
			}
			if (!evidence.add(node.getName())) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, node.getName() + " is listed twice in 'evidence'");
			}
		}
		if (evidence.isEmpty()) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "'evidence' needs at least one node");
		}
		Map<String, Integer> conditions = conditions(session, args.optObject("conditions"), target, evidence);
		Map<String, Float> costs = costs(session, args.optObject("costs"), evidence);

		String method = args.optString("method");
		if (method == null) {
			method = APPROXIMATE;
		}
		int sampleSize = 0;
		Long seed = null;
		if (APPROXIMATE.equals(method)) {
			double size = args.optNumber("sampleSize", DEFAULT_SAMPLE_SIZE);
			if (size != Math.rint(size) || size < 1 || size > MAX_SAMPLE_SIZE) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"'sampleSize' must be a whole number from 1 to " + MAX_SAMPLE_SIZE);
			}
			sampleSize = (int) size;
			if ((long) sampleSize * net.getNodeCount() > MAX_SAMPLE_CELLS) {
				throw new ActionException(ActionException.TOO_LARGE,
						"a sample of " + sampleSize + " trials of " + net.getNodeCount() + " nodes is too large",
						"Use at most " + (MAX_SAMPLE_CELLS / net.getNodeCount()) + " trials for this network.");
			}
			if (args.has("seed")) {
				double value = args.optNumber("seed", 0);
				if (value != Math.rint(value) || Math.abs(value) > 9007199254740991d) {
					throw new ActionException(ActionException.INVALID_ARGUMENTS, "'seed' must be a whole number");
				}
				seed = (long) value;
			}
		} else if (EXACT.equals(method)) {
			if (args.has("sampleSize") || args.has("seed")) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"'sampleSize' and 'seed' are for the approximate method only");
			}
			if (!conditions.isEmpty()) {
				// ExactEvaluation compiles for every configuration, which drops the findings
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"'conditions' are for the approximate method only",
						"Leave out conditions, or use the approximate method.");
			}
			long configurations = target.getStatesSize();
			for (String name : evidence) {
				configurations *= session.node(name).getStatesSize();
				if (configurations > MAX_EXACT_CONFIGURATIONS) {
					throw new ActionException(ActionException.TOO_LARGE,
							"the exact method would enumerate more than " + MAX_EXACT_CONFIGURATIONS
									+ " configurations of the target and the evidence",
							"Use the approximate method, or fewer evidence nodes.");
				}
			}
		} else {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					"'method' must be " + APPROXIMATE + " or " + EXACT);
		}

		AnswerPrecision bins = null; // only in a network with a number
		if (!conditions.isEmpty() || NumericNodes.anyIn(net)) {
			// impossible conditions would give a confusion matrix of NaN: refuse them first
			Map<String, Finding> findings = new java.util.LinkedHashMap<String, Finding>();
			for (Map.Entry<String, Integer> condition : conditions.entrySet()) {
				findings.put(condition.getKey(),
						Finding.state(session.node(condition.getKey()).getStateAt(condition.getValue())));
			}
			// every number of the answer follows from the probabilities of the target and the evidence together
			final List<Node> together = new ArrayList<Node>();
			together.add(target);
			for (String name : evidence) {
				together.add(session.node(name));
			}
			bins = session.withFindings(findings, new NetworkSession.Work<AnswerPrecision>() {
				@Override
				public AnswerPrecision call() {
					return session.numericAnswer() == null ? null : session.numericAnswer().precision(together);
				}
			});
		}

		ProbabilisticNetwork copy;
		try {
			copy = CheckActions.CheckNetwork.copyOf(net);
		} catch (IOException e) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE,
					"this network cannot be copied for the evaluation: " + e.getMessage());
		}
		for (Map.Entry<String, Integer> condition : conditions.entrySet()) {
			((ProbabilisticNode) copy.getNode(condition.getKey())).addFinding(condition.getValue());
		}
		final IEvaluation evaluation = seed != null ? new FastLWApproximateEvaluation(sampleSize, seed)
				: APPROXIMATE.equals(method) ? new FastLWApproximateEvaluation(sampleSize) : new ExactEvaluation();
		List<String> evidenceNames = new ArrayList<String>(evidence);
		List<String> targets = new ArrayList<String>();
		targets.add(target.getName());
		List<EvidenceEvaluation> ranked;
		float pcc;
		float[][] cm;
		Thread watchdog = watchdog(evaluation);
		try {
			evaluation.evaluate(copy, targets, evidenceNames, false);
			for (EvidenceEvaluation each : evaluation.getEvidenceEvaluationList()) {
				Float cost = costs.get(each.getName());
				each.setCost(cost == null ? 0f : cost);
			}
			ranked = evaluation.getBestMarginalImprovement();
			pcc = evaluation.getEvidenceSetPCC();
			cm = evaluation.getEvidenceSetCM();
		} catch (EvaluationCancelledException e) {
			throw new ActionException(ActionException.TOO_LARGE,
					"the evaluation took more than " + (timeLimitMillis / 1000) + " seconds and was stopped",
					"Use a smaller sample, fewer evidence nodes or the approximate method.");
		} catch (EvaluationException e) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, "the evaluation failed: " + e.getMessage());
		} finally {
			watchdog.interrupt();
		}

		JSONArray matrix = new JSONArray();
		for (float[] row : cm) {
			JSONArray values = new JSONArray();
			for (float value : row) {
				values.put(NetworkSession.decimal(value));
			}
			matrix.put(values);
		}
		JSONArray evidenceJSON = new JSONArray();
		try {
			for (EvidenceEvaluation each : ranked) {
				evidenceJSON.put(new JSONObject().put("node", each.getName())
						.put("marginalPcc", NetworkSession.decimal(each.getMarginalPCC()))
						.put("marginalImprovement", NetworkSession.decimal(each.getMarginalImprovement()))
						.put("individualPcc", NetworkSession.decimal(each.getIndividualPCC()))
						.put("cost", NetworkSession.decimal(each.getCost()))
						.put("costRate", NetworkSession.decimal(each.getMarginalCost())));
			}
		} catch (EvaluationException e) {
			throw new ActionException(ActionException.INTERNAL, "the evaluation gave no result: " + e.getMessage());
		}
		JSONObject conditionsJSON = new JSONObject();
		for (Map.Entry<String, Integer> condition : conditions.entrySet()) {
			conditionsJSON.put(condition.getKey(), session.node(condition.getKey()).getStateAt(condition.getValue()));
		}
		JSONObject data = new JSONObject().put("target", target.getName())
				.put("states", new JSONArray(NetworkSession.states(target)))
				.put("evidence", evidenceJSON).put("conditions", conditionsJSON).put("method", method)
				.put("pcc", NetworkSession.decimal(pcc)).put("confusionMatrix", matrix)
				.put("impossibleStates", new JSONArray(evaluation.getImpossibleTargetStates()));
		if (APPROXIMATE.equals(method)) {
			float error = evaluation.getError();
			data.put("sampleSize", sampleSize).put("standardError", Float.isNaN(error) ? JSONObject.NULL
					: (Object) NetworkSession.decimal(error))
					.put("unsampledStates", new JSONArray(evaluation.getUnsampledTargetStates()));
			if (seed != null) {
				data.put("seed", seed);
			}
		}
		boolean isApproximate = false;
		if (bins != null) {
			InferenceActions.putPrecision(data, bins);
			if (APPROXIMATE.equals(method)) {
				data.put("precision", APPROXIMATE).put("approximateBecause", bins.isExact()
						? "the numbers come from a sample; standardError is its error"
						: data.getString("approximateBecause") + ", and the numbers come from a sample; standardError is the error of "
								+ "the sample only");
			}
			isApproximate = APPROXIMATE.equals(data.getString("precision"));
		}
		String summary = "PCC of " + target.getName() + " from " + evidenceNames + ": "
				+ String.format(java.util.Locale.ROOT, "%.4f", pcc) + (isApproximate ? " (approximate)" : "")
				+ (ranked.isEmpty() ? "" : "; most useful: " + ranked.get(0).getName()) + ".";
		return ok(summary, data, false);
	}

	/** The conditions, as state indexes by node name. */
	private static Map<String, Integer> conditions(NetworkSession session, JSONObject json, ProbabilisticNode target,
			Set<String> evidence) throws ActionException {
		Map<String, Integer> ret = new LinkedHashMap<String, Integer>();
		if (json == null) {
			return ret;
		}
		for (Iterator<String> keys = json.keys(); keys.hasNext();) {
			String key = keys.next();
			ProbabilisticNode node = StructureActions.chanceNode(session, key);
			if (node == target || evidence.contains(node.getName())) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						node.getName() + " is the target or evidence, so it cannot be a condition");
			}
			Object state = json.get(key);
			if (!(state instanceof String)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"a condition is one state name, as {\"" + node.getName() + "\": \"" + node.getStateAt(0) + "\"}");
			}
			ret.put(node.getName(), NetworkSession.stateIndex(node, (String) state));
		}
		return ret;
	}

	/** The costs, by evidence node name. */
	private static Map<String, Float> costs(NetworkSession session, JSONObject json, Set<String> evidence)
			throws ActionException {
		Map<String, Float> ret = new LinkedHashMap<String, Float>();
		if (json == null) {
			return ret;
		}
		for (Iterator<String> keys = json.keys(); keys.hasNext();) {
			String key = keys.next();
			String name = session.node(key).getName();
			if (!evidence.contains(name)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						"'costs' names " + name + ", which is not an evidence node");
			}
			double cost = Args.number(json.get(key), "costs." + name);
			if (!(cost >= 0) || Double.isInfinite(cost)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, "the cost of " + name + " must be 0 or more");
			}
			ret.put(name, (float) cost);
		}
		return ret;
	}

	/** A daemon thread that cancels the evaluation after {@link #timeLimitMillis}, unless interrupted. */
	private static Thread watchdog(final IEvaluation evaluation) {
		Thread ret = new Thread(new Runnable() {
			public void run() {
				try {
					Thread.sleep(timeLimitMillis);
					evaluation.cancel();
				} catch (InterruptedException e) {
					// finished in time
				}
			}
		}, "evaluate-time-limit");
		ret.setDaemon(true);
		ret.start();
		return ret;
	}
}
