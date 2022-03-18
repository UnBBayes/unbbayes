package unbbayes.prs.bn;

import java.util.Arrays;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;

/**
 * This is the default implementation of {@link ILikelihoodExtractor}.
 * 
 * @author Shou Matsumoto
 */
public class LikelihoodExtractor extends AbstractLikelihoodExtractor {

	private float probErrorMargin = 0.00005f;

	private float neutralLikelihood = 1f;

	private boolean autoAdjustNeutralLikelihood = false;

	/**
	 * default constructor is protected to allow inheritance but disable public
	 * access.
	 * 
	 * Use {@link #newInstance()} or {@link #newInstance(boolean)} instead for
	 * public access.
	 */
	protected LikelihoodExtractor() {
		// empty constructor stub
	}

	/**
	 * Default constructor method.
	 * 
	 * @return {@link #newInstance(boolean)} with false as its argument.
	 */
	public static ILikelihoodExtractor newInstance() {
		return newInstance(false);
	}

	/**
	 * Default constructor initializing fields
	 * 
	 * @param autoAdjustNeutralLikelihood
	 *            : if true and if {@link TreeVariable#getLikelihoodParents()}
	 *            is not empty, then uniform, null/neutral value (i.e., value 1)
	 *            likelihood ratios will be automatically adjusted so that only
	 *            the conditional probabilities will be changed, without
	 *            changing the marginal probability of the parent node.
	 * 
	 * @return instance of {@link LikelihoodExtractor}
	 */
	public static ILikelihoodExtractor newInstance(
			boolean autoAdjustNeutralLikelihood) {
		LikelihoodExtractor ret = new LikelihoodExtractor();
		ret.setAutoAdjustNeutralLikelihood(autoAdjustNeutralLikelihood);
		return ret;
	}

	/**
	 * Just extracts the likelihood of the first node, assuming that the node is
	 * a {@link TreeVariable}.
	 * 
	 * @see unbbayes.prs.bn.ILikelihoodExtractor#extractLikelihoodRatio(java.util.List)
	 */
	public float[] extractLikelihoodRatio(Graph graph, INode n) {

		if (!(n instanceof TreeVariable)) {
			throw new IllegalArgumentException("Node '" + n
					+ "' is expected to be a " + TreeVariable.class);
		}

		TreeVariable node = (TreeVariable) n;

		// retrieve the likelihood
		float[] likelihood = node.getLikelihood();

		if (isAutoAdjustNeutralLikelihood()
				&& node.getLikelihoodParents() != null
				&& !node.getLikelihoodParents().isEmpty()) {

			likelihood = adjustConditionalLikelihoodRatio(likelihood, node,
					graph);

		}

		return likelihood;
	}

	/**
	 * Uses {@link #getCurrentProbability(Graph, TreeVariable)} to adjust the
	 * array of likelihood ratio so that conditional virtual evidence won't
	 * change the marginal probabilities of the parents. TODO correct this
	 * method to guarantee that the marginal of the parents are unchanged.
	 * 
	 * @param likelihood
	 *            : the original likelihood array
	 * @param mainNode
	 *            : the node who owns the likelihood array
	 * @param graph
	 *            : the network where the node belongs
	 * 
	 * @return a new array of likelihoods.
	 * 
	 * @see #extractLikelihoodRatio(Graph, INode)
	 * @see #isAutoAdjustNeutralLikelihood()
	 */
	protected float[] adjustConditionalLikelihoodRatio(float[] likelihood,
			TreeVariable mainNode, Graph graph) {

		/*
		 * Prepare sum of cells in conditional probability table for
		 * normalization. Sum of cells in conditional probability table is
		 * supposedly the product of parent's states (because each column in CPT
		 * sums to 1 and the number of columns is the product space of the
		 * parents).
		 */
		float total = mainNode.getLikelihoodParents().stream()
				// get states of parents
				.map(INode::getStatesSize)
				// get product
				.reduce(1, (x, y) -> x * y);

		// prepare current probability distribution (just the marginal
		// probability, if this is not a conditional soft evidence)
		float[] currentProbability = this.getCurrentProbability(graph,
				mainNode);
		if (currentProbability == null
				|| (currentProbability.length != likelihood.length)) {
			// TODO use localized resource files
			throw new UnsupportedOperationException(
					"Could not extract current probability from " + mainNode
							+ " in " + graph
							+ ". This might indicate a bug or incompatible library version.");
		}

		// normalize current probability
		for (int i = 0; i < currentProbability.length; i++) {
			currentProbability[i] /= total;
		}

		int numStates = mainNode.getStatesSize();
		float errorMargin = getProbErrorMargin();

		// cells to keep constant
		boolean[] keepConstant = new boolean[likelihood.length];
		// initialize to true
		Arrays.fill(keepConstant, true);
		// find columns in likelihood containing only 1
		for (int firstColumnIndex = 0; firstColumnIndex < likelihood.length; firstColumnIndex += numStates) {
			for (int row = 0; row < numStates; row++) {
				// if current likelihood is not 1 (with error margin),
				// then disable the entire column
				if (Math.abs(1f
						- likelihood[firstColumnIndex + row]) > errorMargin) {
					for (int offset = 0; offset < numStates; offset++) {
						keepConstant[firstColumnIndex + offset] = false;
					}
					// go to next column
					break;
				}
			}
		}

		// Normalize likelihood array.
		// Use a clone to avoid changes to the
		// values in the original array
		ProbabilisticTable likelihoodTable = new ProbabilisticTable();
		likelihoodTable.addVariable(mainNode);
		for (INode parent : mainNode.getLikelihoodParents()) {
			likelihoodTable.addVariable(parent);
		}
		likelihoodTable.setValues(likelihood);
		// normalize by column first
		new NormalizeTableFunction().applyFunction(likelihoodTable);
		// then, normalize entire table
		likelihoodTable.normalize();
		likelihood = likelihoodTable.getValues();

		// this is going to be the ratio.
		float[] ratio = new float[likelihood.length];

		// this value will be reused to normalize the ratio
		total = 0;

		// calculate ratio.
		for (int i = 0; i < ratio.length; i++) {
			if ((likelihood[i] == 0f && currentProbability[i] == 0f)
					|| keepConstant[i]) {
				// we are changing the probability from 0 to 0. Although 0/0 is
				// not defined, we consider the ratio to be 1 (because they
				// don't change)
				ratio[i] = 1f;
			} else {
				ratio[i] = likelihood[i];
			}
			total += ratio[i];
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
	 * @return the autoAdjustNeutralLikelihood : if true and if
	 *         {@link TreeVariable#getLikelihoodParents()} is not empty, then
	 *         uniform, null/neutral value (i.e., value 1) likelihood ratios
	 *         will be automatically adjusted so that only the conditional
	 *         probabilities will be changed, without changing the marginal
	 *         probability of the parent node. Default is false.
	 * 
	 * @see #extractLikelihoodRatio(Graph, INode)
	 */
	public boolean isAutoAdjustNeutralLikelihood() {
		return autoAdjustNeutralLikelihood;
	}

	/**
	 * @param autoAdjustNeutralLikelihood
	 *            : if true and if {@link TreeVariable#getLikelihoodParents()}
	 *            is not empty, then uniform, null/neutral value (i.e., value 1)
	 *            likelihood ratios will be automatically adjusted so that only
	 *            the conditional probabilities will be changed, without
	 *            changing the marginal probability of the parent node. Default
	 *            is false.
	 * 
	 * @see #extractLikelihoodRatio(Graph, INode)
	 */
	public void setAutoAdjustNeutralLikelihood(
			boolean autoAdjustNeutralLikelihood) {
		this.autoAdjustNeutralLikelihood = autoAdjustNeutralLikelihood;
	}

	/**
	 * @return the probErrorMargin : differences in probability/likelihood below
	 *         this value will be considered as negligible.
	 * 
	 */
	public float getProbErrorMargin() {
		return probErrorMargin;
	}

	/**
	 * @param probErrorMargin
	 *            : differences in probability/likelihood below this value will
	 *            be considered as negligible.
	 */
	public void setProbErrorMargin(float probErrorMargin) {
		this.probErrorMargin = probErrorMargin;
	}

	/**
	 * @return the neutralLikelihood : this value will be considered as the
	 *         null/neutral likelihood ratio value (default to 1).
	 * 
	 * @see #isAutoAdjustNeutralLikelihood()
	 */
	public float getNeutralLikelihood() {
		return neutralLikelihood;
	}

	/**
	 * @param neutralLikelihood
	 *            : this value will be considered as the null/neutral likelihood
	 *            ratio value (default to 1).
	 * 
	 * @see #isAutoAdjustNeutralLikelihood()
	 */
	public void setNeutralLikelihood(float neutralLikelihood) {
		this.neutralLikelihood = neutralLikelihood;
	}
}
