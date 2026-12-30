package unbbayes.evaluation;

import java.util.LinkedHashMap;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.gui.resources.GuiResources;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling;
import unbbayes.util.ResourceController;

/**
 * Estimates the confusion matrix of {@link ExactEvaluation} from a sample of the network,
 * for the sampling evaluations ({@link FastMCApproximateEvaluation},
 * {@link FastLWApproximateEvaluation} and {@link MemoryEfficientApproximateEvaluation}).
 * <p>
 * The exact matrix is CM[i][j] = SUM_e P(T=i | e, c) P(e | T=j, c): the chance of classifying the
 * target T as i, by its posterior given the evidence e, when its true state is j. Here c are the
 * conditions (findings) the network had when it was sampled, if any (the GUI's "condition"
 * column, sampled with likelihood weighting); with no conditions this is the matrix of
 * {@link ExactEvaluation}. Column j is estimated as the weighted mean of the exact posterior
 * P(T=i | e, c) over the trials whose sampled target state is j:
 * <pre>
 *   CM[i][j] = SUM_{k: T_k=j} w_k P(T=i | e_k, c) / SUM_{k: T_k=j} w_k
 * </pre>
 * where w_k is the weight of trial k (1 for forward sampling, P(c | parents) for likelihood
 * weighting).
 * <p>
 * The posterior is computed exactly with the junction tree, once per distinct evidence
 * configuration, and is NOT estimated from the frequencies of the same sample. Estimating it
 * from the sample that is then scored is a resubstitution estimate: each trial is classified
 * with a posterior that already counts that trial, so the matrix is optimistic, badly so when
 * there are many evidence configurations for the number of trials (#56, #61). With the exact
 * posterior and unit weights each column is an unbiased mean of values in [0, 1] (given that
 * state j was sampled), so the standard error of an entry is at most 0.5/sqrt(N_j). With
 * likelihood weights it is a ratio (self-normalised importance sampling) estimate, whose bias
 * is of order 1/N_j.
 * <p>
 * Usage: create it for one CM, {@link #add(byte[], double, int)} every trial, then read
 * {@link #getCM()} and {@link #getPCCStandardError()}. The constructor compiles the network,
 * which removes its findings: read the conditions with
 * {@link #getConditions(ProbabilisticNetwork)} before sampling. The network is left compiled
 * and without findings by every call.
 */
final class SampledConfusionMatrix {

	/**
	 * What the sample was drawn with, for one node (#4260): the node is in a state, it is in any other state than that, or there
	 * is a number for each state (uncertain evidence). A class and not a record, because UnBBayes 4 gets it too, with Java 8.
	 */
	static final class Condition {
		private final int state;
		private final boolean not;
		/** null if the evidence is about one state */
		private final float[] likelihood;

		private Condition(TreeVariable node) {
			state = node.getEvidence();
			not = node.isNegativeFinding();
			likelihood = node.hasLikelihood() ? node.getLikelihood().clone() : null;
		}

		/** Enters it into the compiled network, for the next propagation. */
		private void enter(TreeVariable node) {
			node.addFinding(state, not);
			if (likelihood != null) {
				node.setMarginalProbabilities(likelihood); // the propagation multiplies these into the tables
			}
		}
	}

	private final ProbabilisticNetwork net;
	private final TreeVariable target;
	private final TreeVariable[] evidence;
	private final Map<TreeVariable, Condition> conditions;
	private final int targetPosition;
	private final int[] evidencePositions;
	private final int states;

	/** posterior of the target by evidence key: one junction tree propagation per key */
	private final Map<Long, double[]> posteriorByEvidence = new HashMap<Long, double[]>();

	/** sumPosterior[i][j] = SUM_{k: T_k=j} w_k P(T=i | e_k, c) */
	private final double[][] sumPosterior;
	/** SUM_{k: T_k=j} w_k, SUM w_k^2, and the sums of w_k^2 p and w_k^2 p^2 for p = P(T=j | e_k, c) */
	private final double[] sumWeight, sumWeight2, sumWeight2Diagonal, sumWeight2Diagonal2;
	/** number of trials with positive weight by sampled target state, N_j */
	private final int[] trials;
	/** the target states with P(T=j | c) = 0 */
	private final boolean[] impossible;

	/**
	 * Compiles the network, so its findings are removed.
	 * @param net the sampled network.
	 * @param target the target node T.
	 * @param evidence the evidence nodes, whose states form e.
	 * @param conditions the findings c the network had when sampled (see {@link #getConditions(ProbabilisticNetwork)}), or an empty map.
	 * @param targetPosition the column of the target in a trial.
	 * @param evidencePositions the column of each evidence node in a trial.
	 */
	SampledConfusionMatrix(ProbabilisticNetwork net, TreeVariable target, TreeVariable[] evidence,
			Map<TreeVariable, Condition> conditions, int targetPosition, int[] evidencePositions)
			throws EvaluationException {
		this.net = net;
		this.target = target;
		this.evidence = evidence;
		this.conditions = conditions;
		this.targetPosition = targetPosition;
		this.evidencePositions = evidencePositions;
		this.states = target.getStatesSize();
		long keys = 1;
		for (TreeVariable node : evidence) {
			try {
				keys = Math.multiplyExact(keys, node.getStatesSize());
			} catch (ArithmeticException e) {
				throw new EvaluationException("Too many evidence state combinations: more than " + Long.MAX_VALUE);
			}
		}
		sumPosterior = new double[states][states];
		sumWeight = new double[states];
		sumWeight2 = new double[states];
		sumWeight2Diagonal = new double[states];
		sumWeight2Diagonal2 = new double[states];
		trials = new int[states];
		try {
			net.compile();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}
		impossible = findImpossibleStates();
	}

	/**
	 * Finds the target states that the conditions, or the tables alone, rule out (#3803). The network
	 * is compiled and without findings before and after.
	 */
	private boolean[] findImpossibleStates() throws EvaluationException {
		boolean[] ret = new boolean[states];
		if (!conditions.isEmpty()) {
			for (Map.Entry<TreeVariable, Condition> condition : conditions.entrySet()) {
				condition.getValue().enter(condition.getKey());
			}
			propagate();
		}
		for (int j = 0; j < states; j++) {
			ret[j] = target.getMarginalAt(j) == 0;
		}
		if (!conditions.isEmpty()) {
			try {
				net.initialize();
			} catch (Exception e) {
				throw new EvaluationException(e.getMessage());
			}
		}
		return ret;
	}

	/**
	 * Propagates the findings of the network.
	 * @throws EvaluationException if there is no answer for them: every probability would be 0, and so would the PCC (#3188).
	 *         The network is then compiled and without findings.
	 */
	private void propagate() throws EvaluationException {
		try {
			net.updateEvidences();
			JunctionTreeAlgorithm.checkEvidence(new JunctionTreeAlgorithm(net));
		} catch (Exception e) {
			try {
				net.initialize();
			} catch (Exception again) {
				e.addSuppressed(again); // the first one says why there is no answer
			}
			throw new EvaluationException(e.getMessage());
		}
	}

	/** Whether state j can't happen. A state that was sampled can, however small its probability is. */
	private boolean isImpossible(int j) {
		return impossible[j] && trials[j] == 0;
	}

	/**
	 * @return the indexes of the target states that can't happen, in increasing order: their rows and
	 * columns of {@link #getCM()} are zeros, and the PCC and its standard error leave them out (#3803).
	 */
	List<Integer> getImpossibleStates() {
		List<Integer> ret = new ArrayList<Integer>();
		for (int j = 0; j < states; j++) {
			if (isImpossible(j)) {
				ret.add(j);
			}
		}
		return ret;
	}

	/**
	 * Reads the findings of the network, which a sampler conditions the sample on.
	 * Call it before sampling, since compiling the network removes them.
	 * @return what is known about each node that has a finding (empty if none).
	 * @throws EvaluationException if uncertain evidence depends on other nodes: the exact part has no place for it (#4260)
	 */
	static Map<TreeVariable, Condition> getConditions(ProbabilisticNetwork net) throws EvaluationException {
		Map<TreeVariable, Condition> conditions = new LinkedHashMap<TreeVariable, Condition>();
		for (int i = 0; i < net.getNodeCount(); i++) {
			if (net.getNodeAt(i) instanceof TreeVariable) {
				TreeVariable node = (TreeVariable) net.getNodeAt(i);
				if (node.hasLikelihood() && !node.getLikelihoodParents().isEmpty()) {
					throw new EvaluationException(MessageFormat.format(ResourceController.newInstance()
							.getBundle(GuiResources.class.getName()).getString("evaluationDependentEvidence"), node.getName()));
				}
				if (node.hasEvidence()) {
					conditions.put(node, new Condition(node));
				}
			}
		}
		return conditions;
	}

	/** @return the state of each node that was observed in one, without the evidence that leaves more than one state open */
	static Map<TreeVariable, Integer> getObservedStates(Map<TreeVariable, Condition> conditions) {
		Map<TreeVariable, Integer> observed = new LinkedHashMap<TreeVariable, Integer>();
		for (Map.Entry<TreeVariable, Condition> each : conditions.entrySet()) {
			if (!each.getValue().not && each.getValue().likelihood == null) {
				observed.put(each.getKey(), each.getValue().state);
			}
		}
		return observed;
	}

	/**
	 * Adds trials with the same sampled states and weight to the estimate.
	 * @param trial the sampled state of every node, in the sampler's order, as unsigned bytes
	 * (see {@link IMonteCarloSampling#stateIndex(byte)}, #73).
	 * @param weight the weight of each trial; trials of weight 0 are ignored.
	 * @param count the number of such trials (1, or the times a configuration was sampled).
	 */
	void add(byte[] trial, double weight, int count) throws EvaluationException {
		if (weight <= 0 || count <= 0) {
			return;
		}
		long key = 0;
		for (int k = 0; k < evidencePositions.length; k++) {
			key = key * evidence[k].getStatesSize() + IMonteCarloSampling.stateIndex(trial[evidencePositions[k]]);
		}
		double[] posterior = posteriorByEvidence.get(key);
		if (posterior == null) {
			posterior = computePosterior(trial);
			posteriorByEvidence.put(key, posterior);
		}
		int j = IMonteCarloSampling.stateIndex(trial[targetPosition]);
		trials[j] += count;
		double totalWeight = weight * count;
		double totalWeight2 = weight * weight * count;
		sumWeight[j] += totalWeight;
		sumWeight2[j] += totalWeight2;
		sumWeight2Diagonal[j] += totalWeight2 * posterior[j];
		sumWeight2Diagonal2[j] += totalWeight2 * posterior[j] * posterior[j];
		for (int i = 0; i < states; i++) {
			sumPosterior[i][j] += totalWeight * posterior[i];
		}
	}

	/** P(T | e, c) by junction tree propagation, for the evidence states of the trial. */
	private double[] computePosterior(byte[] trial) throws EvaluationException {
		try {
			// Removes the findings of the previous configuration and restores the prior beliefs.
			net.initialize();
			for (Map.Entry<TreeVariable, Condition> condition : conditions.entrySet()) {
				condition.getValue().enter(condition.getKey());
			}
			for (int k = 0; k < evidence.length; k++) {
				evidence[k].addFinding(IMonteCarloSampling.stateIndex(trial[evidencePositions[k]]));
			}
			propagate();
			double[] posterior = new double[states];
			for (int i = 0; i < states; i++) {
				posterior[i] = target.getMarginalAt(i);
			}
			// Leave the network without findings, as it was before the evaluation.
			net.initialize();
			return posterior;
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}
	}

	/**
	 * @return the indexes of the target states that can happen but have no trial of positive weight,
	 * in increasing order: their columns of {@link #getCM()} are zeros, not estimates, and the standard error
	 * is NaN (#69). Empty if every state that can happen was sampled.
	 */
	List<Integer> getUnsampledStates() {
		List<Integer> unsampled = new ArrayList<Integer>();
		for (int j = 0; j < states; j++) {
			if (trials[j] == 0 && !isImpossible(j)) {
				unsampled.add(j);
			}
		}
		return unsampled;
	}

	/**
	 * @return the estimated confusion matrix, CM[i][j] = P(classified as i | true state j).
	 * A target state that was never sampled has a column of zeros (see {@link #getUnsampledStates()}).
	 */
	float[][] getCM() {
		float[][] cm = new float[states][states];
		for (int j = 0; j < states; j++) {
			if (sumWeight[j] == 0) {
				continue;
			}
			for (int i = 0; i < states; i++) {
				cm[i][j] = (float) (sumPosterior[i][j] / sumWeight[j]);
			}
		}
		return cm;
	}

	/**
	 * Estimates the standard error of the PCC of {@link #getCM()} (the mean of its diagonal)
	 * as an estimate of the exact PCC, given the number of trials sampled in each target state.
	 * Each diagonal entry is a weighted mean of x_k = P(T=j | e_k, c), whose variance is
	 * estimated by SUM w_k^2 (x_k - mean)^2 / (SUM w_k)^2 / (1 - SUM w_k^2 / (SUM w_k)^2). With
	 * unit weights this is the usual s^2/N_j, with the unbiased sample variance s^2; with
	 * likelihood weights it is the large-sample (delta method) variance of a ratio estimate,
	 * with the same small-sample correction (the last factor, N_j/(N_j - 1) for unit weights).
	 * The entries of different columns come from different trials, so their variances add up.
	 * A state that can't happen has no part in the mean, so it has none here either.
	 * @return the standard error, or NaN if a target state that can happen was sampled fewer than twice.
	 */
	double getPCCStandardError() {
		double variance = 0;
		int possible = 0;
		for (int j = 0; j < states; j++) {
			if (isImpossible(j)) {
				continue;
			}
			possible++;
			if (trials[j] < 2) {
				return Double.NaN;
			}
			double mean = sumPosterior[j][j] / sumWeight[j];
			double squares = sumWeight2Diagonal2[j] - 2 * mean * sumWeight2Diagonal[j]
					+ mean * mean * sumWeight2[j];
			double concentration = sumWeight2[j] / (sumWeight[j] * sumWeight[j]);
			variance += Math.max(0, squares) / (sumWeight[j] * sumWeight[j]) / (1 - concentration);
		}
		return Math.sqrt(variance) / possible;
	}
}
