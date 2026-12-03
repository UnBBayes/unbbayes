package unbbayes.evaluation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

	public float getError() {
		return (float) (1/Math.sqrt(this.sampleSize));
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
		if (seed != null) {
			// Fixed seed: make the sample, and hence every metric below, reproducible.
			sampling.setRandom(new Random(seed));
		}
		mc = sampling;
		long init = System.currentTimeMillis();
		mc.start(net, sampleSize);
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

		// 2. Estimate CM[i][j] = SUM_e P(T=i|e) P(e|T=j), the chance of classifying the target as i
		// when its true state is j. It is estimated as the mean of P(T=i|e) over the evidence e of
		// the trials whose sampled target state is j.
		//
		// The posterior of each sampled evidence configuration is computed exactly, by propagating
		// it in the junction tree (once per distinct configuration), and is NOT estimated from the
		// sample's own frequencies. Estimating it from the same sample that is then scored (as this
		// class used to do) is a resubstitution estimate: each trial is classified with a posterior
		// that already counts that trial, so the CM is optimistic. The bias is large when there are
		// many evidence configurations for the number of trials (AirID: 54,000 configurations, PCC
		// 0.7599 instead of 0.7095 with 500,000 trials, 0.96 with 10,000 trials) and shrinks only
		// like 1/n (#56). With the exact posterior each trial with T=j adds an unbiased term, so
		// each CM entry is an unbiased mean (given that T=j was sampled at all) whose standard
		// error is at most 0.5/sqrt(number of trials with T=j).
		int statesSize = targetNode.getStatesSize();
		int targetPosition = positionTargetNodeList[0];
		double[][] sumPosterior = new double[statesSize][statesSize];
		int[] targetFrequency = new int[statesSize];
		Map<Long, float[]> posteriorByEvidence = new HashMap<Long, float[]>();
		try {
			net.compile();
			for (int i = 0; i < sampleMatrix.length; i++) {
				byte[] trial = sampleMatrix[i];
				long evidenceKey = 0;
				for (int k = 0; k < positionEvidenceNodeList.length; k++) {
					evidenceKey = evidenceKey * evidenceNodeList[k].getStatesSize()
							+ trial[positionEvidenceNodeList[k]];
				}
				float[] posterior = posteriorByEvidence.get(evidenceKey);
				if (posterior == null) {
					posterior = getPosteriorTargetGivenEvidence(trial);
					posteriorByEvidence.put(evidenceKey, posterior);
				}
				int j = trial[targetPosition];
				targetFrequency[j]++;
				for (int t = 0; t < statesSize; t++) {
					sumPosterior[t][j] += posterior[t];
				}
			}
			// Leave the network without findings, as it was before the evaluation.
			net.initialize();
		} catch (EvaluationException e) {
			throw e;
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}

		// 3. Set CM. A target state that was never sampled keeps a column of zeros.
		float[][] CM = new float[statesSize][statesSize];
		for (int j = 0; j < statesSize; j++) {
			if (targetFrequency[j] == 0) {
				continue;
			}
			for (int i = 0; i < statesSize; i++) {
				CM[i][j] = (float) (sumPosterior[i][j] / targetFrequency[j]);
			}
		}
		
		long end = System.currentTimeMillis();
		System.out.println("Time elapsed for computing CM: " + (float)(end-init)/1000);

		return CM;
	}


	/**
	 * Computes P(T | e) exactly for the evidence states of the given trial, by entering them
	 * as findings in the compiled network and propagating.
	 * @param trial a row of the sample matrix.
	 * @return the posterior of the target node, indexed by its state.
	 */
	protected float[] getPosteriorTargetGivenEvidence(byte[] trial) throws EvaluationException {
		try {
			// Removes the findings of the previous configuration and restores the prior beliefs.
			net.initialize();
			for (int k = 0; k < evidenceNodeList.length; k++) {
				evidenceNodeList[k].addFinding(trial[positionEvidenceNodeList[k]]);
			}
			net.updateEvidences();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}
		float[] posterior = new float[targetNode.getStatesSize()];
		for (int t = 0; t < posterior.length; t++) {
			posterior[t] = targetNode.getMarginalAt(t);
		}
		return posterior;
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
