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

		// A hard evidence has a variance of 0 AND a mean of 0 or 1 (with error margin). A small variance alone is not
		// one: the variance of 10 % with 2,000 cases is already below the margin (#4662).
		if (Math.abs(varianceTrue) < ERROR_MARGIN
				&& (Math.abs(meanTrue) < ERROR_MARGIN || Math.abs(1f - meanTrue) < ERROR_MARGIN)) {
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
		} else if (varianceTrue <= 0f) {
			// nothing varies, so there's no uncertainty, and nothing to divide by
			uncertainty = 0f;
			marginals.add(1f - meanTrue);
			marginals.add(meanTrue);
		} else {
			// common case:
			// calculate alpha and beta parameters of Beta distribution
			float alpha = (((1 - meanTrue) / varianceTrue) - (1 / meanTrue)) * (meanTrue * meanTrue);
			float beta = alpha * ((1 / meanTrue) - 1);

			// With neither state above one case, all is uncertainty: from 0 cases, or just below 0 by sampling noise, the
			// formulas below give a belief far above 1, which was rounded to certain (#4935). The base rate doesn't change
			// that: it is not part of the belief, so this holds with the prior as base rate too.
			if (alpha <= 1f && beta <= 1f) {
				return new OpinionDTO(new ArrayList<>(List.of(0f, 0f)), 1f);
			}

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
			// the same algorithm should work for binary nodes too...
		}

		logger.debug("Estimating approximate multinomial opinion of multinomial node '{}' with {} states", node,
				marginalStats.size());

		// check if this has hard evidence
		int evidence = getHardEvidenceState(marginalStats);
		OpinionDTO opinion = null;
		if (evidence >= 0) {
			// this is a hard evidence.
			// hard evidence has no uncertainty
			// This list stores (b1, ... , bn)
			List<Float> marginals = new ArrayList<>(marginalStats.size());
			// this is "u"
			float uncertainty = 0f;

			// fill the list of marginals with 0
			// (but 1 for the evidence state)
			for (int i = 0; i < marginalStats.size(); i++) {
				if (i == evidence) {
					marginals.add(1f);
				} else {
					marginals.add(0f);
				}
			}
			// wrap to data transfer object and return
			opinion = new OpinionDTO(marginals, uncertainty);
		} else {
			// The common case...
			// calculate alpha parameters of Dirichlet distribution
			List<Float> alphas = calculateDirichletAlphaParameter(marginalStats);
			if (alphas == null) {
				// nothing varies: the means are the beliefs, without uncertainty
				List<Float> marginals = new ArrayList<>(marginalStats.size());
				for (StatisticalSummary stat : marginalStats) {
					marginals.add((float) stat.getMean());
				}
				opinion = new OpinionDTO(marginals, 0f);
			} else if (alphas.stream().noneMatch(alpha -> alpha > 1f)) {
				// Almost nothing is known: no state has more than one case. Beliefs calculated from so few can come out
				// as certain, where the number of cases is 0 or (by sampling noise) just below it.
				opinion = new OpinionDTO(new ArrayList<>(Collections.nCopies(marginalStats.size(), 0f)), 1f);
			} else {
				// calculate opinion beliefs from alphas
				opinion = calculateMultinomialOpinionBeliefsAndUncertainty(alphas);
			}
		} // end of else (i.e., the common case)

		logger.debug("Estimated opinion: {}", opinion);
		if (opinion == null) {
			throw new NullPointerException("Could not instantiate list of posterior marginal opinions...");
		};
		return opinion;

	}
	

	/**
	 * Calculates the Dirichlet alpha parameters from means and variances of marginal probabilities. There is one number
	 * of cases for the whole node:
	 * <pre>
	 * AVG_i = alpha_i / alpha_0
	 * VAR_i = AVG_i(1-AVG_i) / (alpha_0 + 1)
	 * alpha_0 = SUM_i[AVG_i(1-AVG_i)] / SUM_i[VAR_i] - 1
	 * alpha_i = alpha_0 * AVG_i
	 * </pre>
	 * So the shares of the alphas are the means. One estimate for each state would put the sampling noise of its
	 * variance into its share, however many cases there are (#4662).
	 * 
	 * @param marginalStats : mean and variance of each state
	 * @return the alpha parameters, or null if no state varies or the number of cases isn't a finite number
	 */
	private List<Float> calculateDirichletAlphaParameter(List<StatisticalSummary> marginalStats) {

		if (marginalStats == null) {
			throw new NullPointerException("No list of marginal statistics were provided.");
		}

		double spread = 0;
		double variance = 0;
		for (StatisticalSummary stat : marginalStats) {
			spread += stat.getMean() * (1 - stat.getMean());
			variance += stat.getVariance();
		}
		double cases = spread / variance - 1;
		if (!(variance > 0) || !Double.isFinite(cases)) {
			return null;
		}

		List<Float> alphas = new ArrayList<>(marginalStats.size());
		for (StatisticalSummary stat : marginalStats) {
			alphas.add((float) (cases * stat.getMean()));
		}

		return alphas;

	}

	

	/**
	 * Calculates the beliefs and uncertainty from Dirichlet alpha parameters.
	 * The following formula is used: 
	 * <pre>
	 * r_i = alpha_i - 1;
	 * </pre>
	 * <pre>
	 * belief = r_i / (W + SUM_j[r_j])
	 * </pre>
	 * <pre>
	 * uncertainty = W / (W + SUM_j[r_j])
	 * </pre>
	 * 
	 * @param alphas : the Dirichlet alpha parameters
	 * @return opinion beliefs (first few elements) and uncertainty (last element)
	 * 
	 * @see #calculateMultinomialOpinionUncertainty(List)
	 * @see #calculateDirichletAlphaParameter(List)
	 */
	protected OpinionDTO calculateMultinomialOpinionBeliefsAndUncertainty(List<Float> alphas) {

		// estimate all r parameters
		List<Float> rParams = new ArrayList<>(alphas.size());
		for (int state = 0; state < alphas.size(); state++) {

			float alpha = alphas.get(state);

			// extract the default base rate from old marginals
			float baseRateTrue = 1f / alphas.size();
//			if (isApplyBaseRateAsPriorProbability() && (node instanceof ProbabilisticNode)) {
//				// use the prior probability as the base rate
//				ProbabilisticNode clone = ((ProbabilisticNode) node).basicClone();
//				clone.copyMarginalCopy((ProbabilisticNode) node);
//				clone.restoreMarginal();
//				baseRateTrue = clone.getMarginalAt(1);
//			}

			// Note: we should use count parameters
			// r_i = alpha_i - 1;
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

			rParams.add(r);

		} // end of iteration on all states

		// calculate SUM_j[r_j]
		float sum = rParams.stream().reduce(0f, (a, b) -> a + b);

		// obtain W
		float w = getDefaultDirichhletW(alphas);

		// Convert counts to opinion belief
		// belief = r_i / (W + SUM_j[r_j])
		List<Float> beliefs = new ArrayList<>(rParams.size());
		for (Float r : rParams) {
			beliefs.add(r / (w + sum));
		}

		// uncertainty = W / (W + SUM_j[r_j])
		float uncertainty = w / (w + sum);

		// extreme cases (i.e., near 0% and 100%) can cause the approximation to go wild
		// so round to 0% (or 100%) and adjust the uncertainty
		if (isHandleExtremeCases()) {

//			float sum = beliefs.stream().reduce(0f, (x, y) -> x + y);

			for (int state = 0; state < beliefs.size(); state++) {

				float belief = beliefs.get(state);
//				float disbelief = sum - belief;

				if (belief < 0f) {
					// set belief = 0 and adjust uncertainty so that sum is 1
					logger.debug("Belief was {}. Rounding to zero...", belief);
					float remaining = belief;
					belief = 0f;
					beliefs.set(state, belief);
					// Note: remaining is negative
					uncertainty += remaining;
					logger.debug("Uncertainty was  adjusted to {}.", uncertainty);
				}
//				if (disbelief < 0f) {
//					// set disbelief = 0 and adjust uncertainty so that sum is 1
//					logger.debug("Disbelief was {}. Rounding to zero...", disbelief);
//					float remaining = disbelief;
//					disbelief = 0f;
//					// Note: remaining is negative
//					uncertainty += remaining;
//					logger.debug("Uncertainty was  adjusted to {}.", uncertainty);
//				}
				if (belief > 1f) {
					// force belief = 1, disbelief = 0, uncertainty = 0.
					logger.debug("Belief was {}. Rounding to 1.", belief);
					belief = 1f;
					for (int i = 0; i < beliefs.size(); i++) {
						if (i == state) {
							beliefs.set(state, belief);
						} else {
							beliefs.set(i, 0f);
						}
					}
//					disbelief = 0f;
					uncertainty = 0f;
				}
//				if (disbelief > 1f) {
//					// force disbelief = 1, belief = 0, uncertainty = 0.
//					logger.debug("Disbelief was {}. Rounding to 1.", disbelief);
//					disbelief = 1f;
//					belief = 0f;
//					uncertainty = 0f;
//				}

			}
		}

		return new OpinionDTO(beliefs, uncertainty);
	}




	/**
	 * Obtains the W parameter of Dirichlet distribution,
	 * which denotes the uncertain evidence in data (it's usually 2 in beta distribution).
	 * @param alphas
	 * @return the number of states of the node (i.e., the size of alpha parameter).
	 */
	protected float getDefaultDirichhletW(List<Float> alphas) {
		if (alphas == null) {
			throw new NullPointerException("A null list was provided as the alpha parameters of Dirichlet distribution when calculating the 'W' parameter.");
		}
		return alphas.size();
	}

	/**
	 * @param marginalStats : If variance == 0 (with error margin) in any state,
	 *                      then we have a hard evidence...
	 * @return -1 if no hard evidence was found. The state of the evidence if found.
	 */
	protected int getHardEvidenceState(List<StatisticalSummary> marginalStats) {
		
		if (marginalStats == null) {
			logger.warn("The provided list of statistics of the marginal probabilities was null. Hard evidence cannot be detected.");
			return -1;
		}
		
		// iterate on states of current node/variable
		for (int state = 0; state < marginalStats.size(); state++) {
			// extract the statistics of current state
			StatisticalSummary current = marginalStats.get(state);
			// find the state which is 100% with near zero variance
			if (current.getVariance() <= ERROR_MARGIN) {
				// this is near zero variance.
				// check if it's set to 100%
				if (Math.abs(1d - current.getMean()) <= ERROR_MARGIN) {
					return state;
				}
			}
		} // end of iteration on state
		
		// no hard evidence found
		return -1;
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
