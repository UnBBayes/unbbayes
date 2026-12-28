package unbbayes.prs.bn;

import java.util.Arrays;
import java.util.List;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;

/**
 * This is the implementation of {@link ILikelihoodExtractor} to be used
 * for soft evidences. 
 * This class uses Jeffrey's rule to convert soft evidences to likelihood ratios,
 * so that {@link JunctionTreeAlgorithm} can handle it as virtual nodes
 * @author Shou Matsumoto
 *
 */
public class JeffreyRuleLikelihoodExtractor extends AbstractLikelihoodExtractor {
	
//	/** Differences below this value will be considered as not different */
//	public static final float PROB_ERROR_MARGIN = 0.00005f;
	
/**
	 * Default constructor is protected in order to at least allow inheritance.
	 * @deprecated use {@link #newInstance()} instead.
	 */
	protected JeffreyRuleLikelihoodExtractor() {
		// TODO Auto-generated constructor stub
	}
	
	/**
	 * Default constructor method
	 * @return
	 */
	public static ILikelihoodExtractor newInstance() {
		return new JeffreyRuleLikelihoodExtractor();
	}

	/**
	 * Converts a soft evidence (probability user expects)
	 * to a likelihood ratio, so that {@link JunctionTreeAlgorithm#addVirtualNode(List)}
	 * can be used to implement soft evidences.
	 * This basically uses {@link TreeVariable#getLikelihood()} as the expected probability,
	 * and {@link TreeVariable#getMarginalAt(int)} as the actual probability, and the likelihood ratio
	 * is calculated as "expected probability" / "actual probability".
	 * <p>
	 * That is right for one node. With new probabilities on several nodes, each one moves the others, so the default listener of
	 * {@link JunctionTreeAlgorithm} first fits them all with {@link SoftEvidenceFit}; this method then returns that vector (#3494).
	 * Listeners that take each piece of evidence into the network for good, one after the other, don't.
	 * @see unbbayes.prs.bn.ILikelihoodExtractor#extractLikelihoodRatio(java.util.List)
	 * TODO change this method so that it can calculate the likelihood ratio for
	 * a conditional evidence (when nodes has more than 1 element)
	 */
	public float[] extractLikelihoodRatio(Graph graph, INode node) {
		if (node == null) {
			throw new IllegalArgumentException("nodes == null || nodes.isEmpty()");
		}
		
		// extract the main node
		TreeVariable mainNode = (TreeVariable)node;
		
//		if (mainNode.getLikelihoodParents() != null && !mainNode.getLikelihoodParents().isEmpty()) {
//			throw new IllegalArgumentException("Conditional soft evidence not supported yet");
//		}
		
		
		// the fit has worked it out already, together with the new probabilities of the other nodes (#3494)
		float[] fitted = mainNode.getFittedVector();
		if (fitted != null) {
			return fitted;
		}
		
		// this is the probability user expects
		float[] expectedProbability = mainNode.getLikelihood();
		
		// normalize expected probability
//		float total = 0;
//		for (float prob : expectedProbability) {
//			total += prob;
//		}
		// sum of cells in conditional probability table is supposedly the
		// product of parent's states (because each column in CPT sums to 1
		// and the number of columns is the product space of the parents)
		float total = mainNode.getLikelihoodParents().stream()
				// get states of parents
				.map(INode::getStatesSize)
				// get product
				.reduce(1, (x, y) -> x * y);
		// normalize expected probability
		// CAUTION: this is changing the values in the original likelihood array
		for (int i = 0; i < expectedProbability.length; i++) {
			expectedProbability[i] /= total;
		}
		
		// this is going to be the ratio. 
		float[] ratio = new float[expectedProbability.length];
		
		// Note: expectedProbability.length == ratio.length == length of a line in the CPT
		
		
		// prepare current probability distribution (just the marginal probability, if this is not a conditional soft evidence)
		float[] currentProbability = this.getCurrentProbability(graph, mainNode);
		if (currentProbability == null) {
			// TODO use resource files
			throw new UnsupportedOperationException("Could not extract current probability from " + node + " in " + graph);
		}
		// normalize current probability too
		for (int i = 0; i < currentProbability.length; i++) {
			currentProbability[i] /= total;
		}
		
		if (isImpossible(expectedProbability, currentProbability, node.getStatesSize())) {
			// No ratio makes a state possible again. With only zeros, the propagation has total 0, and
			// JunctionTreeAlgorithm#checkEvidence says that the findings can't all be true. The ratio stays in the virtual node
			// when another finding is taken back, so it must not allow any state: that would be other evidence than the user's (#3667)
			Arrays.fill(ratio, 0f);
			return ratio;
		}
		
		// this value will be reused to normalize the ratio
		total = 0;	
		// calculate ratio. 
		for (int i = 0; i < ratio.length; i++) {
			if (currentProbability[i] == 0f) {
				// we are changing the probability from 0 to 0. Although 0/0 is not defined, we consider the ratio to be 1 (because they don't change)
				// or another finding rules out the condition of this column, so what is expected under it has no say (#3667)
				ratio[i] = 1f;
			} else {
				ratio[i] = expectedProbability[i] / currentProbability[i];
			}
			total += ratio[i];
			
			/*
			 * We shall normalize probs of states of main node.
			 * E.g. for P(A|B), then the main node is A. Suppose states of A = {a1, a2} and B = {b1, b2}, then we shall normalize like the following:
			 * 
			 * Original "table" (the actual vector is unidimensional, though)
			 * ---------------
			 * |    |b1  | b2 |
			 * ----------------
			 * |a1  |.9	 | 99 |
			 * |a2  |.5	 | 13 |
			 * ----------------
			 * ----------------
			 * |Tot |113.4    |
			 * ----------------
			 * 
			 * Normalized
			 * ----------------------
			 * |    |b1       |   b2     |
			 * --------------------------
			 * |a1  |.9/113.4 | 99/113.4 |
			 * |a2  |.5/113.4 | 13/113.4 |
			 * --------------------------
			 */
			// the following code is only necessary if we want to normalize by column, not by the whole table.
//			if (((i+1) % node.getStatesSize()) == 0) {
//				// i+1 is pointing to first element on the column (thus, i is the last element in the column). Normalize
//				for (int j = i-(node.getStatesSize()-1); j <= i; j++) {
//					// normalize the last "n" ratio (n is the quantity of states of the main node - i.e. the number of lines in the table)
//					ratio[j] /= total;
//				}
//				// reset total, because total is for 1 column (the next column will have different total)
//				total = 0;
//			}
		}
		
		// normalize ratio
		for (int i = 0; i < ratio.length; i++) {
			if (total == 0f) {
				// if all elements were zero, then just distribute uniformly
				ratio[i] = 1f / ratio.length;
			} else {
				ratio[i] /= total;
			}
		}
		
		return ratio;
	}

	/**
	 * @return true if some state should get probability, but is impossible now, under a condition that is possible
	 */
	private static boolean isImpossible(float[] expected, float[] current, int states) {
		for (int i = 0; i < expected.length; i++) {
			if (expected[i] > 0f && current[i] == 0f && isConditionPossible(current, i, states)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * A column of the table has the states of the main node under one combination of the conditions' states. It holds only
	 * zeros if the other findings rule that combination out.
	 * 
	 * @param cell : any cell of the column
	 */
	private static boolean isConditionPossible(float[] current, int cell, int states) {
		int first = cell - cell % states;
		for (int i = first; i < first + states && i < current.length; i++) {
			if (current[i] > 0f) {
				return true;
			}
		}
		return false;
	}

}
