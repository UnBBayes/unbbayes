package unbbayes.util.distributions.models;

import java.util.List;
import java.util.Map;

/**
 * 
 * Common interface for samplers of probability distributions.
 * 
 * @see BetaDistributionGenerator
 * @see ExponentialDistributionGenerator
 * @see GaussianDistributionGenerator
 * @see PoissonDistributionGenerator
 * @see WeibullDistributionGenerator
 */
public interface IProbabilityGenerator {

	/**
	 * Directly instantiate the generator objects instead of referring to a
	 * pre-defined enumeration.
	 * 
	 * @deprecated use some implementation of {@link IProbabilityGenerator}
	 *             instead.
	 * 
	 * @see BetaDistributionGenerator
	 * @see ExponentialDistributionGenerator
	 * @see GaussianDistributionGenerator
	 * @see PoissonDistributionGenerator
	 * @see WeibullDistributionGenerator
	 */
	@Deprecated(forRemoval = true, since = "4.22.19")
	public enum DISTRIBUTION_TYPE {
		BETA, EXPONENTIAL, GAUSSIAN, POISSON, WEIBULL
	}

	/**
	 * @param count
	 *            : number of samples to generate.
	 * @return : a map whose the key is the sample and value is the probability
	 *         of that sample.
	 */
	public Map<Double, Double> generateValues(int count);

	/**
	 * This should be equivalent to the keys of {@link #generateValues(int)}
	 * 
	 * @param count
	 *            : number of samples to generate.
	 * @return samples of this distribution
	 */
	public List<Double> generateSamples(int count);

	/**
	 * @return the distribution's mean
	 */
	public double getExpectedMean();

	/**
	 * @return the distribution's standard deviation
	 */
	public double getExpectedStandardDeviation();

	/**
	 * @return a textual description of this distribution
	 */
	public String getDescription();

	/**
	 * 
	 * @return
	 */
	public boolean isDiscrete();

}
