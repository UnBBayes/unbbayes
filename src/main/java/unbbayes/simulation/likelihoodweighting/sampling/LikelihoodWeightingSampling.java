package unbbayes.simulation.likelihoodweighting.sampling;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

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
			if (node.isNegativeFinding()) {
				sampledStates[i] = sampleOtherState(nTrial, getProbabilityMassFunction(i, sampledStates), node.getEvidence());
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
	}

	/**
	 * Samples a node whose evidence says that it is <b>not</b> in a state (#4260): one of its other states, in proportion to
	 * their probabilities. The weight of the trial is multiplied by the sum of these, which is the probability of the evidence
	 * given the parents.
	 * @param pmf the probability of each state given the sampled parents; it isn't changed
	 * @param excluded the state that the node is not in
	 * @return the sampled state. If all the others have the probability 0, any of them, and the weight is 0
	 */
	protected int sampleOtherState(int nTrial, double[] pmf, int excluded) {
		double sum = 0;
		int last = excluded == 0 ? pmf.length - 1 : 0; // stays if there is nothing to draw
		for (int state = 0; state < pmf.length; state++) {
			if (state != excluded && pmf[state] > 0) {
				sum += pmf[state];
				last = state;
			}
		}
		probabilityEvidenceGivenParentList[nTrial] *= sum;
		if (sum > 0) {
			double left = getRandom().nextDouble() * sum;
			for (int state = 0; state < last; state++) { // the last one also takes what rounding leaves
				if (state != excluded && pmf[state] > 0) {
					left -= pmf[state];
					if (left < 0) {
						return state;
					}
				}
			}
		}
		return last;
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
