package unbbayes.prs.sbn;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.prs.INode;

/**
 * 
 * Default implementation of {@link IMarginalOpinionEstimator}
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 */
public class MarginalOpinionEstimatorImpl implements IMarginalOpinionEstimator {

	private static Logger logger = LoggerFactory.getLogger(MarginalOpinionEstimatorImpl.class);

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
	public IOpinionDTO getOpinion(INode node, List<StatisticalSummary> marginalStats) {

		// TODO The following is just a stub, created only to return "something" 
		// so that we can run unit tests of depending classes
		logger.warn("Not implemented yet");
		List<Float> marginals = new ArrayList<>(marginalStats.size());
		float sum = 0f;
		float sumStdev = 0f;
		for (int state = 0; state < marginalStats.size(); state++) {
			float prob = (float) marginalStats.get(state).getMean();
			marginals.add(prob);
			sum += prob;
			sumStdev += marginalStats.get(state).getStandardDeviation();
		}
		float uncertainty = sumStdev / marginalStats.size();
		// "normalizing", just to look somehow consistent
		sum += uncertainty;
		if (sum <= 0f) {
			// don't normalize if everything was 0
			sum = 1f;
		}
		for (int i = 0; i < marginals.size(); i++) {
			marginals.set(i, marginals.get(i) / sum);
		}
		uncertainty /= sum;
		return new OpinionDTO(marginals, uncertainty);
	}

	/**
	 * A simple data transfer object containing final fields that should be
	 * specified in the constructor.
	 * 
	 * @author Shou Matsumoto
	 * @author Han Jun Yoon
	 */
	public class OpinionDTO implements IOpinionDTO {

		private final List<Float> marginals;
		private final float epistemicUncertainty;

		public OpinionDTO(List<Float> marginals, float epistemicUncertainty) {
			this.marginals = marginals;
			this.epistemicUncertainty = epistemicUncertainty;

		}

		@Override
		public List<Float> getMarginals() {
			return marginals;
		}

		@Override
		public float getEpistemicUncertainty() {
			return epistemicUncertainty;
		}

	}

}
