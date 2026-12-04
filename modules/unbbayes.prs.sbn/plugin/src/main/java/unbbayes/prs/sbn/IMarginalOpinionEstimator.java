package unbbayes.prs.sbn;

import java.util.List;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;

import unbbayes.prs.INode;

/**
 * 
 * Common interface for classes that calculate the opinion of a node with N
 * states as a tuple (p1,p2,...,pN, u). The input is the statistics
 * {@link StatisticalSummary} of marginal probabilities of the node.
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 * 
 * @see IOpinionTableBuilder
 * @see IterativeJunctionTreeSBNAlgorithm
 * @see {@link unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}
 *
 */
public interface IMarginalOpinionEstimator {

	/**
	 * <p>
	 * Common data-transfer object that stores the opinion of a node with N states
	 * as a tuple (p1,p2,...,pN, u), whose p1,...,pN are marginal probabilities and
	 * u is the epistemic uncertainty.
	 * </p>
	 * <p>
	 * p1 +...+ pN + u = 1
	 * </p>
	 * 
	 * @author Shou Matsumoto
	 * @author Han Jun Yoon
	 *
	 */
	public interface IOpinionDTO {
		/**
		 * @return the p1,...,pN from the tuple (p1,...,pN, u).
		 */
		public List<Float> getMarginals();

		/**
		 * @return the u from the tuple (p1,...,pN, u).
		 */
		public float getEpistemicUncertainty();
	}

	/**
	 * Calculates the opinion from statistics of marginal probabilities of a node.
	 * 
	 * @param node      : the node (with N states) who owns the marginal
	 *                  probability.
	 * @param marginals : statistics of marginal probabilities. See
	 *                  {@link IterativeJunctionTreeSBNAlgorithm}.
	 * 
	 * @return the data transfer object that represents the tuple (p1,p2,...,pN, u).
	 */
	public IOpinionDTO getOpinion(INode node, List<StatisticalSummary> marginals);

	/**
	 * @return new instance of default implementation of
	 *         {@link IMarginalOpinionEstimator}
	 */
	public static IMarginalOpinionEstimator getInstance() {
		return MarginalOpinionEstimatorImpl.getInstance();
	}

}
