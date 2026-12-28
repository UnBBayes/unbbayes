package unbbayes.evaluation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;

import unbbayes.evaluation.exception.EvaluationCancelledException;
import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.MapMonteCarloSampling;
import unbbayes.util.Debug;

/**
 * Estimates the confusion matrices of {@link ExactEvaluation} from a forward (Monte Carlo)
 * sample of the network kept as a map from each distinct sampled configuration to the number
 * of times it was sampled. The evidence configurations are sampled, while the posterior of the
 * target given each sampled configuration is computed exactly with the junction tree (#61).
 * Configurations are kept by their states, so any number of possible configurations works
 * (#69).
 * See {@link SampledConfusionMatrix}.
 */
public class MemoryEfficientApproximateEvaluation extends AEvaluation {
	
	private static Random random = new Random();

	// ------- VALUES THAT DO NOT CHANGE --------//

	private int sampleSize;

	MapMonteCarloSampling mc;
	
	/** each distinct sampled configuration, and the number of times it was sampled */
	private byte[][] sampledConfigurations;
	private int[] timesSampled;
	
	// It will change when more than one target node is allowed
	private TreeVariable targetNode;

	// ------- VALUES THAT DO CHANGE FOR EACH SUB-EVALUATION --------//

	private List<Node> positionNodeList;

	private int[] positionTargetNodeList;

	private int[] positionEvidenceNodeList;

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
	 * @see #MemoryEfficientApproximateEvaluation(int, long)
	 */
	private Long seed;
	
	/**
	 * Creates an evaluation whose sample is drawn from an unseeded generator, so
	 * results vary slightly from run to run.
	 * @param sampleSize number of Monte Carlo trials.
	 */
	public MemoryEfficientApproximateEvaluation(int sampleSize) {
		this.sampleSize = sampleSize;
	}
	
	/**
	 * Creates an evaluation whose sample is drawn from a generator seeded with the given
	 * value, so the same network, sample size and seed always give the same results.
	 * This is meant for tests and reproducible experiments.
	 * @param sampleSize number of Monte Carlo trials.
	 * @param seed seed for the sampler's random number generator.
	 */
	public MemoryEfficientApproximateEvaluation(int sampleSize, long seed) {
		this(sampleSize);
		this.seed = seed;
	}
	
	protected void evaluate(List<String> targetNodeNameList,
			List<String> evidenceNodeNameList, boolean onlyGCM) throws EvaluationException {
		
		// 1. Generate the MC sample from the network file
		// Trial# StateIndexForNode1 StateIndexForNode2 StateIndexForNodeJ NumerTimesSampled
		// 001 0 1 0 10
		// 002 2 0 1 35
		// ...
		// i x y z nTimes
		// This sampler takes no listener: it is stopped from its per-sample step once this
		// evaluation is cancelled (issue #121)
		MapMonteCarloSampling sampling = new MapMonteCarloSampling() {
			@Override
			protected int[] simulate() {
				if (MemoryEfficientApproximateEvaluation.this.isCancelled()) {
					throw new CancellationException();
				}
				return super.simulate();
			}
		};
		if (seed != null) {
			sampling.setRandom(new Random(seed));
		}
		mc = sampling;
		long init = System.currentTimeMillis();
		try {
			mc.start(net, sampleSize);
		} catch (CancellationException e) {
			throw new EvaluationCancelledException();
		} catch (IllegalArgumentException e) {
			// e.g. a node with more states than a sampled byte holds (#73)
			throw new EvaluationException(e.getMessage());
		}
		long end = System.currentTimeMillis();
		Debug.println("Time elapsed for sampling: " + (float)(end-init)/1000);
		// Not getSampledStatesMap(), whose int keys overflow on large networks (#69).
		sampledConfigurations = mc.getSampledStatesCompactMatrix();
		timesSampled = mc.getStatesSetTimesSampled();
		Debug.println("Sample size: " + sampleSize);
		Debug.println("Sample map size: " + sampledConfigurations.length);
//		show(sampleMatrix);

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
		// target state is j, of the exact posterior P(T=i|e) of the trial's evidence e. Each
		// distinct sampled configuration counts as many times as it was sampled. The posterior
		// is NOT estimated from the sample's own frequencies, which made the CM optimistic
		// (#56, #61): see SampledConfusionMatrix. The sample ignores findings, so there are no
		// conditions.
		SampledConfusionMatrix estimate = new SampledConfusionMatrix(net, targetNode,
				evidenceNodeList, Collections.<TreeVariable, SampledConfusionMatrix.Condition>emptyMap(),
				positionTargetNodeList[0], positionEvidenceNodeList);
		for (int k = 0; k < sampledConfigurations.length; k++) {
			checkCancelled(); // stop once this evaluation is cancelled (#121)
			estimate.add(sampledConfigurations[k], 1, timesSampled[k]);
		}
		float[][] CM = estimate.getCM();
		lastPCCStandardError = estimate.getPCCStandardError();
		lastUnsampledTargetStates = estimate.getUnsampledStates();
		lastImpossibleTargetStates = estimate.getImpossibleStates();

        long end = System.currentTimeMillis();
        Debug.println("Time elapsed for computing CM: " + (float)(end-init)/1000);

		return CM;
	}

	
	/**
	 * Get the multidimensional evaluation coordinate from the monte carlo
	 * multidimensional coordinate.
	 * 
	 * @param dim Monte carlo multidimensional coordinate.
	 * @return The corresponding multidimensional coordinate.
	 */
	protected int[] getMultidimensionalCoord(byte[] dim) {
		int size = targetNodeList.length + evidenceNodeList.length;
		int multidimensionalCoord[] = new int[size];
		for (int i = 0; i < positionTargetNodeList.length; i++) {
			multidimensionalCoord[i] = IMonteCarloSampling.stateIndex(dim[positionTargetNodeList[i]]);
		}
		for (int i = 0; i < positionEvidenceNodeList.length; i++) {
			multidimensionalCoord[i + positionTargetNodeList.length] = IMonteCarloSampling.stateIndex(dim[positionEvidenceNodeList[i]]);
		}
		return multidimensionalCoord;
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
			sampleSize = 50000000;
		}

		MemoryEfficientApproximateEvaluation evaluationApproximate = new MemoryEfficientApproximateEvaluation(sampleSize);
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
