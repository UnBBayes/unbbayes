package unbbayes.evaluation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;

/**
 * Estimates the confusion matrices of {@link ExactEvaluation} from a forward (Monte Carlo)
 * sample of the network: the evidence configurations are sampled, while the posterior of the
 * target given each sampled configuration is computed exactly with the junction tree (#56).
 * See {@link SampledConfusionMatrix}.
 */
public class FastMCApproximateEvaluation extends AEvaluation {
	
	private static Random random = new Random();

	// ------- VALUES THAT DO NOT CHANGE --------//

	protected int sampleSize;
	
	protected IMonteCarloSampling mc;

	// It will change when more than one target node is allowed
	protected TreeVariable targetNode;

	// ------- VALUES THAT DO CHANGE FOR EACH SUB-EVALUATION --------//

	protected byte[][] sampleMatrix;
	
	protected List<Node> positionNodeList;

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
	 * Seed for the Monte Carlo sampler, or null to sample from an unseeded generator.
	 * @see #FastMCApproximateEvaluation(int, long)
	 */
	protected Long seed;
	
	/**
	 * Creates an evaluation whose sample is drawn from an unseeded generator, so
	 * results vary slightly from run to run.
	 * @param sampleSize number of Monte Carlo trials.
	 */
	public FastMCApproximateEvaluation(int sampleSize) {
		this.sampleSize = sampleSize;
	}
	
	/**
	 * Creates an evaluation whose sample is drawn from a generator seeded with the given
	 * value, so the same network, sample size and seed always give the same results.
	 * This is meant for tests and reproducible experiments (#43).
	 * @param sampleSize number of Monte Carlo trials.
	 * @param seed seed for the sampler's random number generator.
	 */
	public FastMCApproximateEvaluation(int sampleSize, long seed) {
		this(sampleSize);
		this.seed = seed;
	}
	
	protected void evaluate(List<String> targetNodeNameList,
			List<String> evidenceNodeNameList, boolean onlyGCM) throws EvaluationException {
		
		// 1. Generate the MC sample from the network file
		// Trial# StateIndexForNode1 StateIndexForNode2 StateIndexForNodeJ
		// 001 0 1 0
		// 002 2 0 1
		// ...
		// i x y z
		MatrixMonteCarloSampling sampling = new MatrixMonteCarloSampling();
		// Stop sampling once this evaluation is cancelled (issue #121)
		sampling.addSampleGenerationListener(stopSamplingWhenCancelled());
		if (seed != null) {
			// Fixed seed: make the sample, and hence every metric below, reproducible.
			sampling.setRandom(new Random(seed));
		}
		mc = sampling;
		long init = System.currentTimeMillis();
		try {
			mc.start(net, sampleSize);
		} catch (IllegalArgumentException e) {
			// e.g. a node with more states than a sampled byte holds (#73)
			throw new EvaluationException(e.getMessage());
		}
		checkCancelled();
		long end = System.currentTimeMillis();
		System.out.println("Time elapsed for sampling: " + (float)(end-init)/1000);
		init = System.currentTimeMillis();
		sampleMatrix = mc.getSampledStatesMatrix();
		end = System.currentTimeMillis();
		System.out.println("Time elapsed for matrix: " + (float)(end-init)/1000);
		System.out.println();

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
		positionNodeList = mc.getSamplingNodeOrderQueue();

		for (int i = 0; i < positionTargetNodeList.length; i++) {
			positionTargetNodeList[i] = positionNodeList.indexOf((Node)targetNodeList[i]);
		}

		for (int i = 0; i < positionEvidenceNodeList.length; i++) {
			positionEvidenceNodeList[i] = positionNodeList.indexOf((Node)evidenceNodeList[i]);
		}

		// 2. Estimate CM[i][j] = SUM_e P(T=i|e) P(e|T=j) as the mean, over the trials whose sampled
		// target state is j, of the exact posterior P(T=i|e) of the trial's evidence e. The
		// posterior is NOT estimated from the sample's own frequencies, which made the CM
		// optimistic (#56): see SampledConfusionMatrix. The forward sample ignores findings, so
		// there are no conditions.
		SampledConfusionMatrix estimate = new SampledConfusionMatrix(net, targetNode,
				evidenceNodeList, Collections.<TreeVariable, SampledConfusionMatrix.Condition>emptyMap(),
				positionTargetNodeList[0], positionEvidenceNodeList);
		for (int i = 0; i < sampleMatrix.length; i++) {
			checkCancelled(); // stop once this evaluation is cancelled (#121)
			estimate.add(sampleMatrix[i], 1, 1);
		}
		float[][] CM = estimate.getCM();
		lastPCCStandardError = estimate.getPCCStandardError();
		lastUnsampledTargetStates = estimate.getUnsampledStates();
		lastImpossibleTargetStates = estimate.getImpossibleStates();
		
		long end = System.currentTimeMillis();
		System.out.println("Time elapsed for computing CM: " + (float)(end-init)/1000);

		return CM;
	}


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
		FastMCApproximateEvaluation evaluationApproximate = new FastMCApproximateEvaluation(sampleSize);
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
