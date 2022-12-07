package unbbayes.prs.sbn;

import java.util.ArrayList;
import java.util.Iterator;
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

	public static final float ERROR_MARGIN = 0.00005F;

	private static Logger logger = LoggerFactory.getLogger(MarginalOpinionEstimatorImpl.class);

	private OpinionTableBuilder opinionTranslator;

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
	 * @param meanTrue     : mean of the belief (true) state of a boolean random
	 *                     variable.
	 * @param varianceTrue : variance (square of the standard deviation) of the
	 *                     belief (true) state of a boolean random variable.
	 * 
	 * @return a data transfer object containing the belief, disbelief, and
	 *         uncertainty values of the marginal opinion.
	 */
	public IOpinionDTO getBinomialOpinion(float meanTrue, float varianceTrue) {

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

			// Note: we should use count parameters
			float r = alpha - 1;
			if (r < 0) {
				logger.warn("Obtained negative r parameter ({}). Rounding...", r);
				r = 0f;
			}
			float s = beta - 1;
			if (s < 0) {
				logger.warn("Obtained negative s parameter ({}). Rounding...", s);
				s = 0f;
			}

			// Convert (r,s) to opinion (b,d,u).
			// b: belief
			marginals.add(getOpinionTranslator().translateB(r, s));
			// d: disbelief
			marginals.add(getOpinionTranslator().translateD(r, s));
			// u: uncertainty
			uncertainty = getOpinionTranslator().translateU(r, s);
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

		if (marginalStats.size() != 2) {
			throw new IllegalArgumentException("Only boolean random variables are allowed. " + marginalStats.size()
					+ " statistics were provided for node " + node);
		}

		// extract the mean and variance of the belief (true) state
		float mean = (float) marginalStats.get(1).getMean();
		float variance = (float) marginalStats.get(1).getVariance();

		// get binomial opinion
		return getBinomialOpinion(mean, variance);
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
				for (Iterator iterator = getMarginals().iterator(); iterator.hasNext();) {
					Float marginal = (Float) iterator.next();
					builder.append(marginal);
					if (iterator.hasNext()) {
						builder.append(", ");
					}
				}
				for (Float marginal : getMarginals()) {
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
