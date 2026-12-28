package unbbayes.simulation.likelihoodweighting.sampling;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.ILikelihoodWeightingSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;

/**
 * 
 * Likelihood Weighting sampling based on MC sampling. However, it does not 
 * sample for the evidence nodes, it just sets as the given state, and it 
 * calculates P(E|Par(E)) for each trial. 
 * 
 * @author Rommel Carvalho (rommel.carvalho@gmail.com)
 *
 */
// TODO ROMMEL - CREATE ONE SAMPLING THAT USES MAPMCSAMPLING
// TODO since evaluation classes are using sampling classes, I could not move this sampling class into a plugin folder.
public class LikelihoodWeightingSampling extends MatrixMonteCarloSampling implements ILikelihoodWeightingSampling {
	
	protected List<Node> evidenceNodeList;
	// P(E|Par(E)) = ProductOf[P(Ei|Par(Ei))] for all evidences (findings). There is
	// one probability associated with each trial.
	/** @deprecated use {@link #getFullStatesSetWeight()} and {@link #setFullStatesSetWeight(float[])} instead */
	protected float [] probabilityEvidenceGivenParentList;

	/**
	 * Return P(E|Par(E)) = ProductOf[P(Ei|Par(Ei))] for all evidences (findings). 
	 * There is one probability associated with each trial.
	 * @return P(E|Par(E)) for each trial.
	 */
	public float[] getFullStatesSetWeight() {
		return probabilityEvidenceGivenParentList;
	}
	
	/**
	 * @param fullStatesSetWeight :
	 * The P(E|Par(E)) = ProductOf[P(Ei|Par(Ei))] for all evidences (findings). 
	 * There is one probability associated with each trial.
	 */
	protected void setFullStatesSetWeight(float[] fullStatesSetWeight) {
		this.probabilityEvidenceGivenParentList = fullStatesSetWeight;
	}

	/**
	 * Delegates to {@link #start(ProbabilisticNetwork, int, long)}
	 * @deprecated use {@link #start(ProbabilisticNetwork, int, long)} instead
	 */
	public void start(ProbabilisticNetwork pn , int nTrials){
		this.start(pn, nTrials, getElapsedTimeMillis());
	}
	
	/**
	 * Responsible for setting the initial variables for Likelihood Weighting.
	 * Besides sampling (like MC), it calculates P(E|Par(E)) for each trial.
	 * @param pn Probabilistic network that will be used for sampling.
	 * @param nTrials Number of trials to generate.
	 * @param timeMillis : timeout in milliseconds
	 */
	@Override
	public void start(ProbabilisticNetwork pn , int nTrials, long timeMillis){
		this.probabilityEvidenceGivenParentList = new float[nTrials];
		// Init all values as 1, because we are going to multiply these numbers for 
		// P(E|Par(E)) = ProductOf[P(Ei|Par(Ei))] for all evidences (findings).
		Arrays.fill(probabilityEvidenceGivenParentList, 1f);
		super.start(pn, nTrials, timeMillis);
	}
	
	/** Cuts the weights to the same length as the table of samples (#4259). */
	@Override
	protected void keepDrawnSamples(int drawn) {
		super.keepDrawnSamples(drawn);
		setFullStatesSetWeight(Arrays.copyOf(getFullStatesSetWeight(), drawn));
	}

	@Override
	/**
	 * It does the same thing as the MC sampling, but now it calculates P(E|Par(E)) \
	 * for each trial. 
	 */
	protected void simulate(int nTrial) {
		// Parents and table strides are computed once per run, and the buffers are reused, so a
		// sample costs no lookups and no allocation (#839). Evidence nodes draw no random number,
		// as before, so the stream of draws, and hence the sample for a fixed seed, is unchanged.
		int size = samplingNodeOrderQueue.size();
		int[] sampledStates = getSampledStatesBuffer(size);
		byte[] row = sampledStatesMatrix[nTrial];
		for(int i = 0 ; i < size; i++){
			TreeVariable node = (TreeVariable)samplingNodeOrderQueue.get(i);
			// If it is an evidence node, then we do not need to sample it.
			if (node.isNegativeFinding() || node.hasLikelihood()) {
				sampledStates[i] = sampleWithEvidence(nTrial, getProbabilityMassFunction(i, sampledStates), node);
			} else if (node.hasEvidence()) {
				sampledStates[i] = node.getEvidence();
				// P(E|Par(E)) = ProductOf[P(Ei|Par(Ei))] for all evidences (findings)
				// We are now multiplying the evidence i with all previous evidences (or 1, otherwise).
				// Only the evidence state's probability is needed, so only that cell is read.
				probabilityEvidenceGivenParentList[nTrial] *= getProbabilityOfState(i, sampledStates, sampledStates[i]);
			} else {
				sampledStates[i] = getState(getProbabilityMassFunction(i, sampledStates));
			}
			// unsigned byte, see IMonteCarloSampling.stateIndex (#73)
			row[i] = (byte)sampledStates[i];
		}
		weighDependentEvidence(nTrial, sampledStates);
	}

	/**
	 * Samples a node whose evidence leaves more than one state open (#4260): "<b>not</b> this state"
	 * ({@link TreeVariable#isNegativeFinding()}) or uncertain evidence, a number for each state
	 * ({@link TreeVariable#getLikelihood()}). Each state is drawn in proportion to its probability times its number (0 for the
	 * excluded state and 1 for the others, if the evidence is "not"), and the weight of the trial is multiplied by the sum of
	 * these products. If the numbers depend on other nodes, these may come later in the sample: the node is then drawn as if it
	 * had no evidence, and {@link #weighDependentEvidence(int, int[])} counts the numbers.
	 * @param pmf the probability of each state given the sampled parents; it isn't changed
	 * @return the sampled state. If all the products are 0, any state, and the weight is 0
	 */
	protected int sampleWithEvidence(int nTrial, double[] pmf, TreeVariable node) {
		if (dependsOnOthers(node)) {
			return getState(pmf);
		}
		double sum = 0;
		int last = 0; // stays if there is nothing to draw
		for (int state = 0; state < pmf.length; state++) {
			double product = pmf[state] * getStrength(node, state);
			if (product > 0) {
				sum += product;
				last = state;
			}
		}
		probabilityEvidenceGivenParentList[nTrial] *= sum;
		if (sum > 0) {
			double left = getRandom().nextDouble() * sum;
			for (int state = 0; state < last; state++) { // the last one also takes what rounding leaves
				double product = pmf[state] * getStrength(node, state);
				if (product > 0) {
					left -= product;
					if (left < 0) {
						return state;
					}
				}
			}
		}
		return last;
	}

	/** @return the number that the evidence of the node gives to the state, see {@link #sampleWithEvidence(int, double[], TreeVariable)} */
	private static double getStrength(TreeVariable node, int state) {
		if (node.hasLikelihood()) {
			return node.getLikelihood()[state];
		}
		return state == node.getEvidence() ? 0 : 1;
	}

	/** @return true if the node has uncertain evidence with other numbers for each state of other nodes */
	private static boolean dependsOnOthers(TreeVariable node) {
		return node.hasLikelihood() && node.getLikelihoodParents() != null && !node.getLikelihoodParents().isEmpty();
	}

	/**
	 * Multiplies the weight of a trial by the uncertain evidence that depends on other nodes (#4260). Call it when every node of
	 * the trial has its state. The numbers are in the order of the helper node of the junction tree: first by the states of the
	 * node, then by those of the first node it depends on, and so on.
	 * @param sampledStates the state of each node, in sampling order
	 */
	protected void weighDependentEvidence(int nTrial, int[] sampledStates) {
		for (int i = 0; i < sampledStates.length; i++) {
			TreeVariable node = (TreeVariable) samplingNodeOrderQueue.get(i);
			if (dependsOnOthers(node)) {
				int index = sampledStates[i];
				int step = node.getStatesSize();
				for (INode other : node.getLikelihoodParents()) {
					index += step * sampledStates[getQueueIndexByName().get(other.getName())];
					step *= other.getStatesSize();
				}
				probabilityEvidenceGivenParentList[nTrial] *= node.getLikelihood()[index];
			}
		}
	}

	/**
	 * Not implemented.
	 * @return null.
	 */
	public float[] getCompactStatesSetWeight() {
		return null;
	}

	/**
	 * Not implemented.
	 * @return null.
	 */
	public Map<Integer, Float> getMapStatesSetWeight() {
		return null;
	}
	
}
