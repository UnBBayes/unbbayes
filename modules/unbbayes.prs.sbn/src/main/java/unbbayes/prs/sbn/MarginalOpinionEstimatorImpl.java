package unbbayes.prs.sbn;

import java.util.List;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;

import unbbayes.prs.INode;

/**
 * 
 * Default implementation of {@link IMarginalOpinionEstimator}
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 */
public class MarginalOpinionEstimatorImpl implements IMarginalOpinionEstimator {

	/**
	 * Default constructor is protected to avoid direct public access, but still
	 * allow inheritance. Use {@link #getInstance()} instead for public access.
	 */
	protected MarginalOpinionEstimatorImpl() {
		// empty on purpose
	}

	/**
	 * @return new instance of {@link MarginalOpinionEstimatorImpl}
	 */
	public static IMarginalOpinionEstimator getInstance() {
		return new MarginalOpinionEstimatorImpl();
	}

	@Override
	public IOpinionDTO getOpinion(INode node, List<StatisticalSummary> marginals) {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

}
