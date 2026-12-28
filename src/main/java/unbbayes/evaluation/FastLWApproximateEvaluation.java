package unbbayes.evaluation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.ILikelihoodWeightingSampling;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.util.longtask.ILongTaskProgressObserver;
import unbbayes.util.longtask.LongTaskProgressChangedEvent;

/**
 * Estimates the confusion matrices of {@link ExactEvaluation} from a likelihood weighting
 * sample of the network. This is the evaluation of the GUI ({@code EvaluationController}). The
 * findings the network has when evaluated are conditions: the sample is drawn given them, and
 * each matrix is the one of the network given them. The evidence configurations are sampled,
 * while the posterior of the target given each sampled configuration (and the conditions) is
 * computed exactly with the junction tree (#61). See {@link SampledConfusionMatrix}.
 */
public class FastLWApproximateEvaluation extends AEvaluation implements ILongTaskProgressObserver {
	
	private static Random random = new Random();

	// ------- VALUES THAT DO NOT CHANGE --------//

	protected int sampleSize;
	
	protected ILikelihoodWeightingSampling lw;

	// It will change when more than one target node is allowed
	protected TreeVariable targetNode;

	// ------- VALUES THAT DO CHANGE FOR EACH SUB-EVALUATION --------//

	protected byte[][] sampleMatrix;
	protected float[] sampleWeight;
	
	protected List<Node> positionNodeList;

	/**
	 * The evidence the network had when it was sampled, which the sample, and
	 * hence every estimated matrix, is conditioned on. Read before sampling, since computing a
	 * matrix compiles the network and so removes them.
	 */
	private Map<TreeVariable, SampledConfusionMatrix.Condition> sampledWith;

	/**
	 * The observed state of each node that had one when the network was sampled. It leaves out "not this state" and uncertain
	 * evidence, which have no observed state (#4260).
	 * @deprecated nothing here reads it any more; it stays for programs that extend this class
	 */
	@Deprecated
	protected Map<TreeVariable, Integer> conditions;

	protected int[] positionTargetNodeList;

	protected int[] positionEvidenceNodeList;
	
	// -------- OUTPUT VALUES - EVALUATION --------//

	/**
	 * @return the estimated standard error of {@link #getEvidenceSetPCC()}, from the spread of
	 * the posteriors averaged in each column (see {@link IEvaluation#getError()}).
	 */
	public float getError() {
		return (float) evidenceSetPCCStandardError;
	}
	
	/**
	 * Seed for the sampler, or null to sample from an unseeded generator.
	 * @see #FastLWApproximateEvaluation(int, long)
	 */
	protected Long seed;
	
	/**
	 * Creates an evaluation whose sample is drawn from an unseeded generator, so
	 * results vary slightly from run to run.
	 * @param sampleSize number of trials.
	 */
	public FastLWApproximateEvaluation(int sampleSize) {
		this.sampleSize = sampleSize;
	}
	
	/**
	 * Creates an evaluation whose sample is drawn from a generator seeded with the given
	 * value, so the same network, sample size and seed always give the same results.
	 * This is meant for tests and reproducible experiments.
	 * @param sampleSize number of trials.
	 * @param seed seed for the sampler's random number generator.
	 */
	public FastLWApproximateEvaluation(int sampleSize, long seed) {
		this(sampleSize);
		this.seed = seed;
	}
	
	protected void evaluate(List<String> targetNodeNameList,
			List<String> evidenceNodeNameList, boolean onlyGCM) throws EvaluationException {
		
		// Set the maximum progress for this long task
		setMaxProgress(evidenceNodeNameList.size());
		// Set the current progress as 1% of the maximum allowed.
		updateProgress((int)(maxProgress * 0.01)); 
		
		// 1. Generate the MC sample from the network file
		// Trial# StateIndexForNode1 StateIndexForNode2 StateIndexForNodeJ
		// 001 0 1 0
		// 002 2 0 1
		// ...
		// i x y z
		// The findings the network has now are the conditions the sample is drawn with.
		sampledWith = SampledConfusionMatrix.getConditions(net);
		conditions = SampledConfusionMatrix.getObservedStates(sampledWith);
		LikelihoodWeightingSampling sampling = new LikelihoodWeightingSampling();
		// Stop sampling once this evaluation is cancelled (issue #121)
		sampling.addSampleGenerationListener(stopSamplingWhenCancelled());
		if (seed != null) {
			sampling.setRandom(new Random(seed));
		}
		lw = sampling;
		// Register this long task as observer of the sampling task to get a better approximation of the total progress
		lw.registerObserver(this);
//		long init = System.currentTimeMillis();
		try {
			lw.start(net, sampleSize);
		} catch (IllegalArgumentException e) {
			// e.g. a node with more states than a sampled byte holds (#73)
			throw new EvaluationException(e.getMessage());
		}
		checkCancelled();
//		long end = System.currentTimeMillis();
//		System.out.println("Time elapsed for sampling: " + (float)(end-init)/1000);
//		init = System.currentTimeMillis();
		sampleMatrix = lw.getSampledStatesMatrix();
		sampleWeight = lw.getFullStatesSetWeight();
//		end = System.currentTimeMillis();
//		System.out.println("Time elapsed for matrix: " + (float)(end-init)/1000);
//		System.out.println();

		super.evaluate(targetNodeNameList, evidenceNodeNameList, onlyGCM);

	}
	
	protected float[][] computeCM(List<String> targetNodeNameList,
			List<String> evidenceNodeNameList) throws EvaluationException {

		init(targetNodeNameList, evidenceNodeNameList);

		long init = System.currentTimeMillis();

		// FIXME For now let's just consider the simple case of having just one
		// target node!
		targetNode = targetNodeList[0];
		if (targetNodeList.length != 1) {
			throw new EvaluationException("For now, just one target node is accepted!");
		}

		// Get the position in the sampled matrix of target and evidence nodes
		positionTargetNodeList = new int[targetNodeList.length];
		positionEvidenceNodeList = new int[evidenceNodeList.length];

		// Position of the nodes in the sampled matrix.
		positionNodeList = lw.getSamplingNodeOrderQueue();

		for (int i = 0; i < positionTargetNodeList.length; i++) {
			positionTargetNodeList[i] = positionNodeList.indexOf((Node)targetNodeList[i]);
		}

		for (int i = 0; i < positionEvidenceNodeList.length; i++) {
			positionEvidenceNodeList[i] = positionNodeList.indexOf((Node)evidenceNodeList[i]);
		}

		// 2. Estimate CM[i][j] = SUM_e P(T=i|e,c) P(e|T=j,c), where c are the conditions the sample
		// was drawn with, as the weighted mean, over the trials whose sampled target state is j, of
		// the exact posterior P(T=i|e,c) of the trial's evidence e. This used to estimate the
		// posterior from the sample's own weights, which made the CM optimistic (the
		// resubstitution bias of #56), and used the prior P(T) instead of P(T|c) and float sums of
		// the weights, which biased it when there were conditions (#61). See SampledConfusionMatrix.
		SampledConfusionMatrix estimate = new SampledConfusionMatrix(net, targetNode,
				evidenceNodeList, sampledWith, positionTargetNodeList[0], positionEvidenceNodeList);
		for (int i = 0; i < sampleMatrix.length; i++) {
			checkCancelled(); // stop once this evaluation is cancelled (#121)
			updateProgress(currentProgress + 1);
			estimate.add(sampleMatrix[i], sampleWeight[i], 1);
		}
		float[][] CM = estimate.getCM();
		lastPCCStandardError = estimate.getPCCStandardError();
		lastUnsampledTargetStates = estimate.getUnsampledStates();
		lastImpossibleTargetStates = estimate.getImpossibleStates();
		
		long end = System.currentTimeMillis();
		System.out.println("Time elapsed for computing CM: " + (float)(end-init)/1000);

		return CM;
	}
	
	/* LONG TASK BEGIN */
	
	private int previousSamplingProgress = 0;
	
	/**
	 * Compute an approximation of the maximum size for the progress of this long task and 
	 * set it as the value of maxProgress.
	 */
	protected void setMaxProgress(int evidenceNodeListSize) {
    	maxProgress = sampleSize * (2 * evidenceNodeListSize + 2);
    }
	
	/**
	 * To have a better approximation of the current progress, we have to keep track of the 
	 * sampling process used in this long task. 
	 */
	public void update(LongTaskProgressChangedEvent status) {
		
		int samplingProgress = (int)((float)status.getPercentageDone() / 10000 * sampleSize);
		// Add the delta sampling progress (samplingProgress - previousSamplingProgress) if delta > 0
		int delta = (samplingProgress - previousSamplingProgress);
		if (delta > 0) {
			updateProgress(currentProgress + delta);
			previousSamplingProgress = samplingProgress;
		}
	}
	
	/* LONG TASK END */


	public static void main(String[] args) throws Exception {
		
		boolean runSmallTest = false;
		boolean onlyGCM = true;

		List<String> targetNodeNameList = new ArrayList<String>();
		List<String> evidenceNodeNameList = new ArrayList<String>();
		String netFileName = "";
		int sampleSize = 0;
		if (runSmallTest) {
			targetNodeNameList = new ArrayList<String>();
			targetNodeNameList.add("Springler");
	
			evidenceNodeNameList = new ArrayList<String>();
			evidenceNodeNameList.add("Cloudy");
			evidenceNodeNameList.add("Rain");
			evidenceNodeNameList.add("Wet");
	
			netFileName = "src/test/resources/testCases/evaluation/WetGrass.xml";
			sampleSize = 100000;
		} else {
			targetNodeNameList = new ArrayList<String>();
			targetNodeNameList.add("TargetType");
	
			evidenceNodeNameList = new ArrayList<String>();
			evidenceNodeNameList.add("UHRR_Confusion");
			evidenceNodeNameList.add("ModulationFrequency");
			evidenceNodeNameList.add("CenterFrequency");
			evidenceNodeNameList.add("PRI");
			evidenceNodeNameList.add("PRF");
	
			netFileName = "src/test/resources/testCases/evaluation/AirID.xml";
			sampleSize = 500000;
		}

		// APPROXIMATE //
		FastLWApproximateEvaluation evaluationApproximate = new FastLWApproximateEvaluation(sampleSize);
		evaluationApproximate.evaluate(netFileName, targetNodeNameList,
				evidenceNodeNameList, onlyGCM);
		
		System.out.println("----TOTAL------");
		
		System.out.println("LCM:\n");
		show(evaluationApproximate.getEvidenceSetCM());
		System.out.println("\n");
		
		System.out.println("PCC: ");
		System.out.printf("%2.2f\n", evaluationApproximate.getEvidenceSetPCC() * 100);
		
		if (!onlyGCM) {
			System.out.println("\n\n\n");
			System.out.println("----MARGINAL------");
			System.out.println("\n\n");
			
			List<EvidenceEvaluation> list = evaluationApproximate.getBestMarginalImprovement();
			
			for (EvidenceEvaluation evidenceEvaluation : list) {
				
				System.out.println("-" + evidenceEvaluation.getName() + "-");
				System.out.println("\n\n");
				
				System.out.println("LCM:\n");
				show(evidenceEvaluation.getMarginalCM());
				
				System.out.println("\n");
				
				System.out.println("PCC: ");
				System.out.printf("%2.2f\n", evidenceEvaluation.getMarginalPCC() * 100);
				
				System.out.println("\n");
				
				System.out.println("Marginal Improvement: ");
				System.out.printf("%2.2f\n", evidenceEvaluation.getMarginalImprovement() * 100);
				
				System.out.println("\n\n");
			}
			
			System.out.println("\n");
			System.out.println("----INDIVIDUAL PCC------");
			System.out.println("\n\n");
			
			list = evaluationApproximate.getBestIndividualPCC();
			
			for (EvidenceEvaluation evidenceEvaluation : list) {
				
				System.out.println("-" + evidenceEvaluation.getName() + "-");
				System.out.println("\n\n");
				
				System.out.println("LCM:\n");
				show(evidenceEvaluation.getIndividualLCM());
				
				System.out.println("\n");
				
				System.out.println("PCC: ");
				System.out.printf("%2.2f\n", evidenceEvaluation.getIndividualPCC() * 100);
				
				System.out.println("\n\n");
				
				// Add random costs for each
				evidenceEvaluation.setCost(random.nextFloat() * 1000);
			}
			
			System.out.println("\n");
			System.out.println("----INDIVIDUAL PCC------");
			System.out.println("\n\n");
			
			list = evaluationApproximate.getBestIndividualCostRate();
			
			for (EvidenceEvaluation evidenceEvaluation : list) {
				
				System.out.println("-" + evidenceEvaluation.getName() + "-");
				System.out.println("\n\n");
				
				System.out.println("PCC: ");
				System.out.printf("%2.2f\n", evidenceEvaluation.getIndividualPCC() * 100);
				
				System.out.println("\n");
				
				System.out.println("Cost: ");
				System.out.printf("%2.2f\n", evidenceEvaluation.getCost());
				
				System.out.println("\n");
				
				System.out.println("Cost Rate: ");
				System.out.printf("%2.2f\n", evidenceEvaluation.getMarginalCost() * 100);
				
				System.out.println("\n\n");
			}
		}
	}
}
