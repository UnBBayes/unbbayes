package unbbayes.prs.sbn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.stat.descriptive.StatisticalSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * 
 * Default implementation of {@link IMarginalOpinionEstimator}
 * 
 * @author Shou Matsumoto
 * @author Han Jun Yoon
 */
public class MarginalOpinionEstimatorImpl implements IMarginalOpinionEstimator {

	public static final float ERROR_MARGIN = 0.00005F;

	private static Logger logger = LoggerFactory.getLogger(MarginalOpinionEstimatorImpl.class);

	private OpinionTableBuilder opinionTranslator;

	/** The default non-informative prior weight "W" used to estimate opinions. */
	public static final float DEFAULT_NON_INFORMATIVE_PRIOR_WEIGHT = 2;

	private float nonInformativePriorWeight = DEFAULT_NON_INFORMATIVE_PRIOR_WEIGHT;

	private boolean isHandleExtremeCases = true;

	private boolean isApplyBaseRate = false;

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

	/**
	 * <p>
	 * This method only works with boolean random variables. This method simply
	 * solves a system of equations involving the mean and variance as follows (mu
	 * is the mean of the belief -- true -- state, and sigma is the standard
	 * deviation):
	 * </p>
	 * 
	 * <pre>
	 * alpha = (((1 - mu) / sigma ^ 2) - (1 / mu)) * mu ^ 2
	 * </pre>
	 * 
	 * <pre>
	 * beta = alpha((1 / mu) - 1)
	 * </pre>
	 * 
	 * <pre>
	 * r = alpha - 1
	 * s = beta - 1
	 * </pre>
	 * 
	 * @param node         : the node that owns this marginal opinion.
	 * 
	 * @param meanTrue     : mean of the belief (true) state of a boolean random
	 *                     variable.
	 * @param varianceTrue : variance (square of the standard deviation) of the
	 *                     belief (true) state of a boolean random variable.
	 * 
	 * @return a data transfer object containing the belief, disbelief, and
	 *         uncertainty values of the marginal opinion.
	 */
	public IOpinionDTO getBinomialOpinion(INode node, float meanTrue, float varianceTrue) {

		logger.debug("Estimating opinions from mean = {}, variance = {}", meanTrue, varianceTrue);

		// This list stores (b,d)
		List<Float> marginals = new ArrayList<>(2);
		// this is "u"
		float uncertainty;

		// if variance == 0 (with error margin), then we have a hard evidence...
		if (Math.abs(varianceTrue) < ERROR_MARGIN) {
			// this is a hard evidence.
			// hard evidence has no uncertainty
			uncertainty = 0f;
			if (Math.abs(1f - meanTrue) < ERROR_MARGIN) {
				// hard evidence to true state
				logger.debug("Setting hard evidence to true");
				marginals.add(0f);
				marginals.add(1f);
			} else {
				// hard evidence to false state
				logger.debug("Setting hard evidence to false");
				marginals.add(1f);
				marginals.add(0f);
			}
		} else {
			// common case:
			// calculate alpha and beta parameters of Beta distribution
			float alpha = (((1 - meanTrue) / varianceTrue) - (1 / meanTrue)) * (meanTrue * meanTrue);
			float beta = alpha * ((1 / meanTrue) - 1);

			// extract the default base rate from old marginals
			float baseRateTrue = 0.5f;
			if (isApplyBaseRateAsPriorProbability() && (node instanceof ProbabilisticNode)) {
				// use the prior probability as the base rate
				ProbabilisticNode clone = ((ProbabilisticNode) node).basicClone();
				clone.copyMarginalCopy((ProbabilisticNode) node);
				clone.restoreMarginal();
				baseRateTrue = clone.getMarginalAt(1);
			}

			// Note: we should use count parameters
			float r = alpha - 1f;
			boolean isBaseRateActive = false;
			if (r < 0) {
				logger.warn("Obtained negative r parameter ({}).", r);
				isBaseRateActive = true;
			}
			float s = beta - 1f;
			if (s < 0) {
				logger.warn("Obtained negative s parameter ({}).", s);
				isBaseRateActive = true;
			}
			if (isApplyBaseRateAsPriorProbability() && isBaseRateActive) {
				// count parameters r and s will be re-adjusted
				// considering that the base rate is the prior probabilities.
				r = alpha - ((1f - baseRateTrue) * getNonInformativePriorWeight());
				s = beta - (baseRateTrue * getNonInformativePriorWeight());
			}

			// Convert (r,s) to opinion (b,d,u).
			// b: belief
			float belief = getOpinionTranslator().translateB(r, s);
			// d: disbelief
			float disbelief = getOpinionTranslator().translateD(r, s);
			// u: uncertainty
			uncertainty = getOpinionTranslator().translateU(r, s);

			// extreme cases (i.e., near 0% and 100%) can cause the approximation to go wild
			// so round to 0% (or 100%) and adjust the uncertainty
			if (isHandleExtremeCases()) {
				if (belief < 0f) {
					// set belief = 0 and adjust uncertainty so that sum is 1
					logger.debug("Belief was {}. Rounding to zero...", belief);
					float remaining = belief;
					belief = 0f;
					// Note: remaining is negative
					uncertainty += remaining;
					logger.debug("Uncertainty was  adjusted to {}.", uncertainty);
				}
				if (disbelief < 0f) {
					// set disbelief = 0 and adjust uncertainty so that sum is 1
					logger.debug("Disbelief was {}. Rounding to zero...", disbelief);
					float remaining = disbelief;
					disbelief = 0f;
					// Note: remaining is negative
					uncertainty += remaining;
					logger.debug("Uncertainty was  adjusted to {}.", uncertainty);
				}
				if (belief > 1f) {
					// force belief = 1, disbelief = 0, uncertainty = 0.
					logger.debug("Belief was {}. Rounding to 1.", belief);
					belief = 1f;
					disbelief = 0f;
					uncertainty = 0f;
				}
				if (disbelief > 1f) {
					// force disbelief = 1, belief = 0, uncertainty = 0.
					logger.debug("Disbelief was {}. Rounding to 1.", disbelief);
					disbelief = 1f;
					belief = 0f;
					uncertainty = 0f;
				}
			}

			// update the marginals

			// index 0 should represent "false" (disbelief)
			marginals.add(disbelief);
			// index 1 should represent "true" (belief)
			marginals.add(belief);
		}

		// wrap to data transfer object and return
		OpinionDTO dto = new OpinionDTO(marginals, uncertainty);

		logger.debug("Estimated opinion: {}", dto);

		return dto;
	}

	/**
	 * Current version only works with binomial opinions. For multinomial variables,
	 * we should use Mallet (e.g.,
	 * {@link cc.mallet.types.Dirichlet#learnParametersWithDigamma(Object[])}).
	 * 
	 */
	@Override
	public IOpinionDTO getOpinion(INode node, List<StatisticalSummary> marginalStats) {

		logger.debug("Estimating opinions of node {}", node);

		// only nodes with 2 or more states are supported
		if (marginalStats.size() <= 1) {
			throw new IllegalArgumentException("Only boolean random variables are allowed. " + marginalStats.size()
					+ " statistics were provided for node " + node);
		}

		if (marginalStats.size() > 2) {
			// multinomial case
			return getMultinomialOpinion(node, marginalStats);
		} else {
			// binomial case: use exact calculation.
			// extract the mean and variance of the belief (true) state
			float mean = (float) marginalStats.get(1).getMean();
			float variance = (float) marginalStats.get(1).getVariance();

			// get binomial opinion
			return getBinomialOpinion(node, mean, variance);
		}

	}

	/**
	 * Converts a statistics of marginal probabilities to Dirichlet parameters,
	 * and then to multinomial opinions.
	 * 
	 * @param node : the owner of the marginal probabilities
	 * @param marginalStats : a statistics of the marginal probabilities.
	 * @return a data transfer object representing the opinion (marginal likelihoods + uncertainty parameter).
	 */
	protected IOpinionDTO getMultinomialOpinion(INode node, List<StatisticalSummary> marginalStats) {

		if (marginalStats == null) {
			throw new NullPointerException("The list of statistics of the marginal probabilities was null...");
		}

		if (marginalStats.size() < 2) {
			throw new UnsupportedOperationException("Dirichlet distribution is not ");
		}

		if (marginalStats.size() == 2) {
			logger.warn("Invoked getMultinomialOpinion for with node '" + node + "' with 2 states.");
//			return getBinomialOpinion(node, (float) marginalStats.get(0).getMean(),
//					(float) marginalStats.get(0).getVariance());
			// use the same algorithm for binary nodes too.
		}

		logger.debug("Estimating approximate multinomial opinion of multinomial node '{}' with {} states", node,
				marginalStats.size());

		// This list stores (b1, ... , bn)
		List<Float> marginals = new ArrayList<>(marginalStats.size());

		// this is "u"
		float uncertainty = 1f;

		// check if this has hard evidence
		int evidence = getHardEvidenceState(marginalStats);
		if (evidence >= 0) {
			// this is a hard evidence.
			// hard evidence has no uncertainty
			uncertainty = 0f;
			// fill the list of marginals with 0
			// (but 1 for the evidence state)
			for (int i = 0; i < marginalStats.size(); i++) {
				if (i == evidence) {
					marginals.add(1f);
				} else {
					marginals.add(0f);
				}
			}
		} else {
			// common case:
			// calculate alpha parameters of Dirichlet distribution
			for (int state = 0; state < marginalStats.size(); state++) {

				float alpha = calculateDirichletAlphaParameter(marginalStats.get(state));

				// extract the default base rate from old marginals
				float baseRateTrue = 1f / marginalStats.size();
				if (isApplyBaseRateAsPriorProbability() && (node instanceof ProbabilisticNode)) {
					// use the prior probability as the base rate
					ProbabilisticNode clone = ((ProbabilisticNode) node).basicClone();
					clone.copyMarginalCopy((ProbabilisticNode) node);
					clone.restoreMarginal();
					baseRateTrue = clone.getMarginalAt(1);
				}

				// Note: we should use count parameters
				float r = alpha - 1f;
				boolean isBaseRateActive = false;
				if (r < 0) {
					logger.warn("Obtained negative r parameter ({}).", r);
					isBaseRateActive = true;
				}
				if (isApplyBaseRateAsPriorProbability() && isBaseRateActive) {
					// count parameters r and s will be re-adjusted
					// considering that the base rate is the prior probabilities.
					r = alpha - ((1f - baseRateTrue) * getNonInformativePriorWeight());
				}

				// TODO Convert counts to opinion
				float belief = calculateMultinomialOpinionBelief(r);
				// update the marginals
				marginals.add(belief);

			} // end of iteration on all states

		} // end of else (i.e., the common case)

		// extreme cases (i.e., near 0% and 100%) can cause the approximation to go wild
		// so round to 0% (or 100%) and adjust the uncertainty
		if (isHandleExtremeCases()) {

			float sum = marginals.stream().reduce(0f, (x, y) -> x + y);

			for (int state = 0; state < marginals.size(); state++) {

				float belief = marginals.get(state);
				float disbelief = sum - belief;

				if (belief < 0f) {
					// set belief = 0 and adjust uncertainty so that sum is 1
					logger.debug("Belief was {}. Rounding to zero...", belief);
					float remaining = belief;
					belief = 0f;
					// Note: remaining is negative
					uncertainty += remaining;
					logger.debug("Uncertainty was  adjusted to {}.", uncertainty);
				}
				if (disbelief < 0f) {
					// set disbelief = 0 and adjust uncertainty so that sum is 1
					logger.debug("Disbelief was {}. Rounding to zero...", disbelief);
					float remaining = disbelief;
					disbelief = 0f;
					// Note: remaining is negative
					uncertainty += remaining;
					logger.debug("Uncertainty was  adjusted to {}.", uncertainty);
				}
				if (belief > 1f) {
					// force belief = 1, disbelief = 0, uncertainty = 0.
					logger.debug("Belief was {}. Rounding to 1.", belief);
					belief = 1f;
					disbelief = 0f;
					uncertainty = 0f;
				}
				if (disbelief > 1f) {
					// force disbelief = 1, belief = 0, uncertainty = 0.
					logger.debug("Disbelief was {}. Rounding to 1.", disbelief);
					disbelief = 1f;
					belief = 0f;
					uncertainty = 0f;
				}

			}
		}

		// wrap to data transfer object and return
		OpinionDTO dto = new OpinionDTO(marginals, uncertainty);

		logger.debug("Estimated opinion: {}", dto);

		return dto;

	}

	/**
	 * <pre>
	 * AVG = alpha_i / alpha_0
	 * VAR = AVG(1-AVG) / (alpha_0 + 1)
	 * </pre>
	 * <pre>
	 * alpha_0 = SUM_j[alpha_j]
	 * </pre>
	 * <pre>
	 * VAR(alpha_0 + 1) = AVG(1-AVG)
	 * VAR*alpha_0 + VAR = AVG-AVG^2
	 * alpha_0 = (AVG(1-AVG))/VAR - 1
	 * </pre>
	 * <pre>
	 * AVG = alpha_i / alpha_0
	 * alpha_i = alpha_0 * AVG
	 * alpha_i = ((AVG(1-AVG))/VAR - 1)* AVG
	 * </pre>
	 * @param statisticalSummary
	 * @return
	 */
	private float calculateDirichletAlphaParameter(StatisticalSummary statisticalSummary) {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	private float calculateMultinomialOpinionBelief(float r) {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	/**
	 * @param marginalStats : If variance == 0 (with error margin) in any state,
	 *                      then we have a hard evidence...
	 * @return -1 if no hard evidence was found. The state of the evidence if found.
	 */
	protected int getHardEvidenceState(List<StatisticalSummary> marginalStats) {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Multinomial variables not supported yet");
	}

	/**
	 * Obtains the list of statistics of marginal probabilities, if present.
	 * 
	 * @param net  : the network where the node resides.
	 * @param node : the marginal probabilities of the states of this node will be
	 *             considered.
	 * 
	 * @return statistics of marginal probabilities for each state of the node
	 * 
	 * @see unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME
	 */
	public List<StatisticalSummary> getMarginalStatistics(Network net, INode node) {
		@SuppressWarnings("unchecked")
		Map<ProbabilisticNode, List<StatisticalSummary>> mapStatisticsByState = (Map<ProbabilisticNode, List<StatisticalSummary>>) net
				.getProperty(IterativeSecondOrderJunctionTreeAlgorithm.STATE_SUMMARY_STATISTICS_PROPERTY_NAME);
		if (mapStatisticsByState == null) {
			return Collections.emptyList();
		}
		return mapStatisticsByState.get(node);
	}

	/**
	 * @return the object to be used to translate Beta/dirichlet parameters to/from
	 *         opinions.
	 * 
	 * @see OpinionTableBuilder#translateB(float, float)
	 * @see OpinionTableBuilder#translateD(float, float)
	 * @see OpinionTableBuilder#translateU(float, float)
	 */
	public synchronized OpinionTableBuilder getOpinionTranslator() {
		if (opinionTranslator == null) {
			opinionTranslator = (OpinionTableBuilder) OpinionTableBuilder.getInstance();
		}
		return opinionTranslator;
	}

	/**
	 * @param opinionTranslator : the object to be used to translate Beta/dirichlet
	 *                          parameters to/from opinions.
	 * 
	 * @see OpinionTableBuilder#translateB(float, float)
	 * @see OpinionTableBuilder#translateD(float, float)
	 * @see OpinionTableBuilder#translateU(float, float)
	 */
	public synchronized void setOpinionTranslator(OpinionTableBuilder opinionTranslator) {
		this.opinionTranslator = opinionTranslator;
	}

	/**
	 * @return non-informative prior weight "W" used for estimating opinions.
	 * 
	 * @see #DEFAULT_NON_INFORMATIVE_PRIOR_WEIGHT
	 */
	public float getNonInformativePriorWeight() {
		return nonInformativePriorWeight;
	}

	/**
	 * @param nonInformativePriorWeight : non-informative prior weight "W" used for
	 *                                  estimating opinions.
	 * 
	 * @see #DEFAULT_NON_INFORMATIVE_PRIOR_WEIGHT
	 */
	public void setNonInformativePriorWeight(float nonInformativePriorWeight) {
		this.nonInformativePriorWeight = nonInformativePriorWeight;
	}

	/**
	 * @return Extreme cases (i.e., near 0% and 100%) can cause the approximation to
	 *         go wild. This attribute should be set to true to round such extreme
	 *         cases (to 0% or 100%) and proportionally adjust the other states
	 *         (e.g., the uncertainty).
	 * 
	 */
	public boolean isHandleExtremeCases() {
		return isHandleExtremeCases;
	}

	/**
	 * @param isHandleExtremeCases : Extreme cases (i.e., near 0% and 100%) can
	 *                             cause the approximation to go wild. This
	 *                             attribute should be set to true to round such
	 *                             extreme cases (to 0% or 100%) and proportionally
	 *                             adjust the other states (e.g., the uncertainty).
	 */
	public void setHandleExtremeCases(boolean isHandleExtremeCases) {
		this.isHandleExtremeCases = isHandleExtremeCases;
	}

	/**
	 * @return if true, {@link #getBinomialOpinion(INode, float, float)} will
	 *         attempt to calculate the beta parameters proportionally to the base
	 *         rate parameters, assuming that such base rate is the prior
	 *         probabilities.
	 */
	public boolean isApplyBaseRateAsPriorProbability() {
		return isApplyBaseRate;
	}

	/**
	 * @param isApplyBaseRate : if true,
	 *                        {@link #getBinomialOpinion(INode, float, float)} will
	 *                        attempt to calculate the beta parameters
	 *                        proportionally to the base rate parameters, assuming
	 *                        that such base rate is the prior probabilities.
	 */
	public void setApplyBaseRateAsPriorProbability(boolean isApplyBaseRate) {
		this.isApplyBaseRate = isApplyBaseRate;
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

		@Override
		public String toString() {
			try {
				StringBuilder builder = new StringBuilder();
				builder.append("Marginals = [");
				for (Iterator<Float> iterator = getMarginals().iterator(); iterator.hasNext();) {
					Float marginal = iterator.next();
					builder.append(marginal);
					if (iterator.hasNext()) {
						builder.append(", ");
					}
				}
				builder.append("]; Uncertainty = ");
				builder.append(getEpistemicUncertainty());
				return builder.toString();
			} catch (Exception e) {
				String sup = super.toString();
				logger.warn("Failed to build string for object {}", sup, e);
				return sup;
			}
		}

	}

}
