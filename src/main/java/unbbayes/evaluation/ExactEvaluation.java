package unbbayes.evaluation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;

public class ExactEvaluation extends AEvaluation {
	
	private static Random random = new Random();

	// ------- VALUES THAT DO NOT CHANGE --------//

	// It will change when more than one target node is allowed
	protected TreeVariable targetNode;
	
	// -------- OUTPUT VALUES - EVALUATION --------//
	
	/**
	 * As this is an exact evaluation there is no error.
	 * @return There is no error, so it always returns zero.
	 */
	public float getError() {
		return 0;
	}

	/**
	 * Computes the confusion matrix P(T | T) = sum over e of P(T | e) P(e | T), enumerating every
	 * combination e of the evidence states. The network is compiled once, and each combination
	 * is propagated once by {@link #propagateEvidence(int[], float[])} (#840).
	 */
	@Override
	protected float[][] computeCM(List<String> targetNodeNameList, List<String> evidenceNodeNameList) throws EvaluationException {
		
		init(targetNodeNameList, evidenceNodeNameList);

		// FIXME For now let's just consider the simple case of having just one
		// target node!
		targetNode = targetNodeList[0];
		if (targetNodeList.length != 1) {
			throw new EvaluationException("For now, just one target node is accepted!");
		}
		if (statesProduct == PRODUCT_OVERFLOW) {
			// The int count and index of the combinations would wrap around: to 0 for 2^32
			// combinations, so that nothing was enumerated and an all-zero matrix came out (#73).
			// Enumerating that many combinations, one propagation each, is infeasible anyway.
			throw new EvaluationException("Exact evaluation must enumerate "
					+ getStatesProductExact() + " combinations of the target and evidence states, "
					+ "more than the " + Integer.MAX_VALUE + " it can index. Select fewer evidence "
					+ "nodes, or use an approximate (sampling) evaluation.");
		}

		// Compile once (#840). This used to compile three times per row, in
		// getProbTargetGivenEvidence, getEvidencesJointProbability and
		// getTargetPriorProbability, and compilation was most of the time of a row. The rows are
		// now grouped by evidence combination: each combination is propagated once, from the
		// compiled state that net.initialize() restores, and that one propagation gives every
		// P(T = t | e) and, through the normalisation constant, P(e).
		try {
			net.compile();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}
		int targetStates = targetNode.getStatesSize();
		// P(T), read once from the compiled network without evidence
		float[] probT = new float[targetStates];
		List<Integer> impossible = new ArrayList<Integer>();
		for (int t = 0; t < targetStates; t++) {
			probT[t] = targetNode.getMarginalAt(t);
			if (probT[t] == 0) {
				impossible.add(t);
			}
		}
		lastImpossibleTargetStates = impossible;

		float [][] postTGivenE = new float[targetStates][evidenceStatesProduct];
		float [][] postEGivenT = new float[evidenceStatesProduct][targetStates];
		// P(T | e) for the current evidence combination, and P(e)
		float[] postT = new float[targetStates];
		boolean[] done = new boolean[evidenceStatesProduct];
		try {
			for (int row = 0; row < statesProduct; row++) {
				// It has the state of target/evidence node at index i (first nodes are target then evidence)
				int [] states = getMultidimensionalCoord(row);
				int indexEvidence = getEvidenceLinearCoord(states);
				if (done[indexEvidence]) {
					// every row of this evidence combination was filled when it was first met
					continue;
				}
				checkCancelled(); // stop once this evaluation is cancelled (#121)
				float probE = propagateEvidence(states, postT);
				for (int t = 0; t < targetStates; t++) {
					postTGivenE[t][indexEvidence] = postT[t];
					// P(E|T) = P(T|E)P(E)/P(T), in the same float operations as before. It isn't defined
					// for a state that can't happen: 0 there gives its column of zeros, not 0/0 (#3803)
					postEGivenT[indexEvidence][t] = probT[t] == 0 ? 0 : postT[t] * probE / probT[t];
				}
				done[indexEvidence] = true;
			}
		} finally {
			// Leave the network as the last compile used to: compiled, without evidence. A
			// failure here is only logged, so that it does not hide the exception (a
			// cancellation, say) that may be leaving the loop.
			try {
				net.initialize();
			} catch (Exception e) {
				Debug.println(getClass(), "Could not reset the network after the evaluation", e);
			}
		}
		
		// Compute probabilities for target given target and set as CM
		// P(T|T) = P(T|E)P(E|T)
		int N = targetNode.getStatesSize();
		float[][] CM = new float[N][N];
		// ikj pure row
        //long start = System.currentTimeMillis(); 
        for (int i = 0; i < N; i++) {
            float[] arowi = postTGivenE[i];
            float[] crowi = CM[i];
            for (int k = 0; k < evidenceStatesProduct; k++) {
                float[] browk = postEGivenT[k];
                float aik = arowi[k];
                for (int j = 0; j < N; j++) {
                    crowi[j] += aik * browk[j];
                }
            }
        }
        //long stop = System.currentTimeMillis();
        //float elapsed = (stop - start) / 1000.0f;
        //System.out.println("Order ikj pure row:   " + elapsed + " seconds");
        //show(postTGivenE);
        //show(postEGivenT);
        //show(CM);
		
		return CM;
	}

	/**
	 * Propagates one combination of evidence states from the compiled state of {@link #net},
	 * without recompiling it (#840).
	 * <p>
	 * {@link ProbabilisticNetwork#initialize()} removes the findings and restores the clique
	 * and separator tables that the last compilation stored, so the propagation starts from the
	 * same tables as after {@link ProbabilisticNetwork#compile()} and gives the same marginals.
	 * Those tables are normalised, so the normalisation constant of the propagation,
	 * {@link IJunctionTree#getN()}, is the probability of the findings.
	 *
	 * @param states the states of the target (index 0, ignored) and of each evidence node, in
	 * the order of {@link #evidenceNodeList}.
	 * @param postTargetGivenEvidence receives P(T = t | e) for every state t of the target.
	 * @return P(e), the joint probability of the evidence states. When the evidence is
	 * impossible the propagation fails; then P(e) and every P(T = t | e) are 0, as when
	 * {@link #getProbTargetGivenEvidence(int[])} and {@link #getEvidencesJointProbability(int[])}
	 * caught that failure.
	 * @throws EvaluationException if the network cannot be reset to its compiled state.
	 */
	protected float propagateEvidence(int[] states, float[] postTargetGivenEvidence) throws EvaluationException {
		try {
			net.initialize();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}
		for (int i = 0; i < evidenceNodeList.length; i++) {
			// The evidence state index is its index plus one, because the target node is the first index.
			evidenceNodeList[i].addFinding(states[1 + i]);
		}
		try {
			net.updateEvidences();
		} catch (Exception e) {
			// impossible evidence: updateEvidences has already reset the network
			Arrays.fill(postTargetGivenEvidence, 0);
			return 0;
		}
		for (int t = 0; t < postTargetGivenEvidence.length; t++) {
			postTargetGivenEvidence[t] = targetNode.getMarginalAt(t);
		}
		return net.getJunctionTree().getN();
	}

	protected float[] getExatProbTargetGivenEvidence() throws EvaluationException {
		// TODO for now I am just considering there is one target node!
		TreeVariable targetNode = targetNodeList[0];

		try {
			net.compile();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}

		float[] postProbList = new float[statesProduct];

		int sProd = targetNode.getStatesSize();

		int[][] stateCombinationMatrix = new int[statesProduct][1 + evidenceNodeList.length];
		int state = 0;
		for (int row = 0; row < statesProduct; row++) {
			checkCancelled(); // stop once this evaluation is cancelled (#121)
			stateCombinationMatrix[row][0] = row / (statesProduct / sProd);
			for (int j = 0; j < evidenceNodeList.length; j++) {
				sProd *= evidenceNodeList[j].getStatesSize();
				state = (row / (statesProduct / sProd))
						% evidenceNodeList[j].getStatesSize();
				evidenceNodeList[j].addFinding(state);
				stateCombinationMatrix[row][j + 1] = state;
			}
			sProd = targetNode.getStatesSize();
			try {
				net.updateEvidences();
				postProbList[row] = targetNode
						.getMarginalAt(stateCombinationMatrix[row][0]);
			} catch (Exception e) {
				postProbList[row] = 0;
			}
			try {
				net.compile();
			} catch (Exception e) {
				throw new EvaluationException(e.getMessage());
			}
		}

		return postProbList;
	}
	
	/**
	 * Compiles the network and computes one value for one row of the confusion matrix table.
	 * <p>
	 * Not used by {@link #computeCM(List, List)} since #840; it compiles the network on every
	 * call. Kept for subclasses.
	 */
	protected float getProbTargetGivenEvidence(int[] states) throws EvaluationException {
		try {
			net.compile();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}
		
		// Add findings
		for (int i = 0; i < evidenceNodeList.length; i++) {
			// The evidence state index is its index plus one, because the target node is the first index.
			evidenceNodeList[i].addFinding(states[1 + i]);
		}
		
		try {
			net.updateEvidences();
			return targetNode.getMarginalAt(states[0]);
		} catch (Exception e) {
			return 0;
		}
		
	}
	
	/**
	 * Compiles the network and computes one value for one row of the confusion matrix table.
	 * <p>
	 * Not used by {@link #computeCM(List, List)} since #840; it compiles the network on every
	 * call. Kept for subclasses.
	 */
	protected float getEvidencesJointProbability(int states[]) throws EvaluationException {
		try {
			net.compile();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}

		float prob = 1;

		for (int j = 0; j < evidenceNodeList.length; j++) {
			
			if (j > 0) {
				evidenceNodeList[j-1].addFinding(states[j-1]);
			}
			
			try {
				net.updateEvidences();
				prob *= evidenceNodeList[j].getMarginalAt(states[j]);
			} catch (Exception e) {
				return 0;
			}
			
		}

		return prob;
		
	}
	
	protected float[] getEvidencesJointProbability() throws EvaluationException {
		try {
			net.compile();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}

		float[] jointProbability = new float[evidenceStatesProduct];

		int sProd = 1;

		// TODO - Rommel - Remove the matrix afterwards!!
		//byte[][] stateCombinationMatrix = new byte[evidenceStatesProduct][evidenceNodeList.length];
		int stateCurrentNode = 0;
		int statePreviousNode = 0;
		for (int row = 0; row < evidenceStatesProduct; row++) {
			checkCancelled(); // stop once this evaluation is cancelled (#121)
			jointProbability[row] = 1;
			for (int j = 0; j < evidenceNodeList.length; j++) {
				sProd *= evidenceNodeList[j].getStatesSize();
				stateCurrentNode = (row / (evidenceStatesProduct / sProd))
						% evidenceNodeList[j].getStatesSize();
				
				//stateCombinationMatrix[row][j] = (byte) state;
				//for (int k = j - 1; k < 0; k--) {
				if (j > 0) {
					evidenceNodeList[j-1].addFinding(statePreviousNode);
				}
				
				try {
					net.updateEvidences();
					jointProbability[row] *= evidenceNodeList[j]
							.getMarginalAt(stateCurrentNode);
				} catch (Exception e) {
					jointProbability[row] = 0;
				}
				
				statePreviousNode = stateCurrentNode;
			}
			sProd = 1;
			try {
				net.compile();
			} catch (Exception e) {
				throw new EvaluationException(e.getMessage());
			}
		}

		//printProbMatrix(stateCombinationMatrix, jointProbability);
		return jointProbability;
		
	}
	
	/**
	 * Compiles the network and computes one value for one row of the confusion matrix table.
	 * <p>
	 * Not used by {@link #computeCM(List, List)} since #840; it compiles the network on every
	 * call. Kept for subclasses.
	 */
	protected float getTargetPriorProbability(int state) throws EvaluationException {
		try {
			net.compile();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}

		return targetNode.getMarginalAt(state);
	}
	
	protected float[] getTargetPriorProbability() throws EvaluationException {
		try {
			net.compile();
		} catch (Exception e) {
			throw new EvaluationException(e.getMessage());
		}

		float[] priorProb = new float[targetNode.getStatesSize()];
		for (int i = 0; i < targetNode.getStatesSize(); i++) {
			priorProb[i] = targetNode.getMarginalAt(i);
		}
		
		return priorProb;
	}
	
	public static void main(String[] args) throws Exception {
		
		boolean runSmallTest = false;
		boolean onlyGCM = true;

		List<String> targetNodeNameList = new ArrayList<String>();
		List<String> evidenceNodeNameList = new ArrayList<String>();
		String netFileName = "";
		if (runSmallTest) {
			targetNodeNameList = new ArrayList<String>();
			targetNodeNameList.add("Springler");
	
			evidenceNodeNameList = new ArrayList<String>();
			evidenceNodeNameList.add("Cloudy");
			evidenceNodeNameList.add("Rain");
			evidenceNodeNameList.add("Wet");
	
			netFileName = "src/test/resources/testCases/evaluation/WetGrass.xml";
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
		}

		
		// EXACT //
		ExactEvaluation evaluationExact = new ExactEvaluation();
		evaluationExact.evaluate(netFileName, targetNodeNameList,
				evidenceNodeNameList, onlyGCM);
		
		System.out.println("----TOTAL------");
		
		System.out.println("LCM:\n");
		show(evaluationExact.getEvidenceSetCM());
		
		System.out.println("\n");
		
		System.out.println("PCC: ");
		System.out.printf("%2.2f\n", evaluationExact.getEvidenceSetPCC() * 100);
		
		if (!onlyGCM) {
			System.out.println("\n\n\n");
			System.out.println("----MARGINAL------");
			System.out.println("\n\n");
			
			List<EvidenceEvaluation> list = evaluationExact.getBestMarginalImprovement();
			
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
			
			list = evaluationExact.getBestIndividualPCC();
			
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
			
			list = evaluationExact.getBestIndividualCostRate();
			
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
