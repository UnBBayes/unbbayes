package unbbayes.util.distributions.samples;

import unbbayes.util.distributions.exceptions.InvalidValueException;
import unbbayes.util.distributions.models.BetaDistributionGenerator;
import unbbayes.util.distributions.models.ExponentialDistributionGenerator;
import unbbayes.util.distributions.models.GaussianDistributionGenerator;
import unbbayes.util.distributions.models.IProbabilityGenerator;
import unbbayes.util.distributions.models.IProbabilityGenerator.DISTRIBUTION_TYPE;
import unbbayes.util.distributions.models.PoissonDistributionGenerator;
import unbbayes.util.distributions.models.WeibullDistributionGenerator;

/**
 *
 * @deprecated directly use the implementations of {@link IProbabilityGenerator}
 *             instead.
 *
 * @see BetaDistributionGenerator
 * @see ExponentialDistributionGenerator
 * @see GaussianDistributionGenerator
 * @see PoissonDistributionGenerator
 * @see WeibullDistributionGenerator
 */
@Deprecated(forRemoval = true, since = "4.22.19")
public class SampleUtils {

	public static String parseToString(float[] value) {
		String result = "";
		for (int i = 0; i < value.length; i++) {
			result = result + value[i] + ";";
		}

		return result.substring(0, result.length() - 1);
	}

	public static float[] generateSamples(
			IProbabilityGenerator.DISTRIBUTION_TYPE distType, double[] params,
			int number_states) throws InvalidValueException {

		if (distType == DISTRIBUTION_TYPE.EXPONENTIAL) {

			double rate = params[0];

			return generateExponentialSamples(rate, number_states);
		}

		else if (distType == DISTRIBUTION_TYPE.BETA) {
			double alpha = params[0];
			double beta = params[1];

			return generateBetaSamples(alpha, beta, number_states);
		}

		else if (distType == DISTRIBUTION_TYPE.GAUSSIAN) {

			double mean = params[0];
			double stdv = params[1];

			return generateGaussianSamples(mean, stdv, number_states);
		}

		else if (distType == DISTRIBUTION_TYPE.POISSON) {
			double p = params[0];

			return generatePoissonSamples(p, number_states);
		}

		else if (distType == DISTRIBUTION_TYPE.WEIBULL) {

			double alpha = params[0];
			double beta = params[1];

			return generateWeibullSamples(alpha, beta, number_states);
		}

		else {
			return null;
		}

	}

	private static float[] generateWeibullSamples(double alpha, double beta,
			int number_states) {
		float[] samples = new float[number_states];
		WeibullDistributionGenerator wbGen = null;
		try {
			wbGen = new WeibullDistributionGenerator(alpha, beta);
			float seed = wbGen.generateSamples(1).get(0).floatValue();
			samples = derivate(wbGen, seed, number_states);
		} catch (InvalidValueException e) {
			e.printStackTrace();
		}
		return samples;
	}

	private static float[] generatePoissonSamples(double p, int number_states) {
		float[] samples = new float[number_states];
		PoissonDistributionGenerator poisGen = null;
		try {
			poisGen = new PoissonDistributionGenerator(p);
			float seed = poisGen.generateSamples(1).get(0).floatValue();
			samples = derivate(poisGen, seed, number_states);
		} catch (InvalidValueException e) {
			e.printStackTrace();
		}
		return samples;
	}

	private static float[] generateGaussianSamples(double mean, double stdv,
			int number_states) {
		float[] samples = new float[number_states];
		GaussianDistributionGenerator gausGen = null;
		try {
			gausGen = new GaussianDistributionGenerator(mean, stdv);
			float seed = gausGen.generateSamples(1).get(0).floatValue();
			samples = derivate(gausGen, seed, number_states);
		} catch (InvalidValueException e) {
			e.printStackTrace();
		}
		return samples;
	}

	private static float[] generateBetaSamples(double alpha, double beta,
			int number_states) {
		float[] samples = new float[number_states];
		BetaDistributionGenerator betaGen = null;
		try {
			betaGen = new BetaDistributionGenerator(alpha, beta);
			float seed = betaGen.generateSamples(1).get(0).floatValue();
			samples = derivate(betaGen, seed, number_states);

		} catch (InvalidValueException e) {
			e.printStackTrace();
		}
		return samples;
	}

	private static float[] generateExponentialSamples(double rate,
			int number_states) {
		float[] samples = new float[number_states];
		ExponentialDistributionGenerator expoGen = null;
		try {
			expoGen = new ExponentialDistributionGenerator(rate);
			float seed = expoGen.generateSamples(1).get(0).floatValue();
			samples = derivate(expoGen, seed, number_states);

		} catch (InvalidValueException e) {
			e.printStackTrace();
		}
		return samples;
	}

	private static float[] derivate(IProbabilityGenerator pbGen, float seed,
			int number_samples) {
		float[] samples = new float[number_samples];
		samples[0] = seed;
		float max = 1 - samples[0];
		float min = 0;

		for (int i = 1; i < number_samples - 1; i++) {
			// samples[i] = rngen.nextFloat() * (max - min);
			samples[i] = (pbGen.generateSamples(1)).get(0).floatValue()
					* (max - min);
			max = max - samples[i];

			if (max < 0) {
				for (int j = i; j < number_samples - 1; j++) {
					samples[j] = 0;
				}
			}
		}

		samples[number_samples - 1] = max;

		return samples;
	}

}
