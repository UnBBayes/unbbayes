package unbbayes.util.distributions;

import org.junit.Assert;
import org.junit.Test;

import unbbayes.util.distributions.exceptions.InvalidValueException;
import unbbayes.util.distributions.models.IProbabilityGenerator.DISTRIBUTION_TYPE;
import unbbayes.util.distributions.samples.SampleUtils;

public class SamplesTests {

	@Test
	public void testWeibullGenerator() throws InvalidValueException {
		double alpha = 4.0;
		double beta = 4.0;
		double[] params = new double[2];
		params[0] = alpha;
		params[1] = beta;
		int number_samples = 120;
		int num_states = 3;
		float[] values;
		values = SampleUtils.generateSamples(DISTRIBUTION_TYPE.WEIBULL, params,
				number_samples, num_states);

		for (int i = 0; i < number_samples;) {
			float total = 0;
			for (int j = 0; j < num_states; j++) {
				float value = values[i];
				total = total + value;
				i++;
			}
			Assert.assertEquals(total, 1.0, 0.0001);
		}
	}

	@Test(expected = InvalidValueException.class)
	public void testWeibullGeneratorException() throws InvalidValueException {
		double alpha = 4.0;
		double beta = 4.0;
		double[] params = new double[2];
		params[0] = alpha;
		params[1] = beta;
		int number_samples2 = 100;
		int num_states2 = 3;
		SampleUtils.generateSamples(DISTRIBUTION_TYPE.WEIBULL, params,
				number_samples2, num_states2);

	}

	@Test
	public void testPoissonGenerator() throws InvalidValueException {
		double p = 4.0;
		double[] params = new double[1];
		params[0] = p;
		int number_samples = 120;
		int num_states = 3;
		float[] values;
		values = SampleUtils.generateSamples(DISTRIBUTION_TYPE.POISSON, params,
				number_samples, num_states);

		for (int i = 0; i < number_samples;) {
			float total = 0;
			for (int j = 0; j < num_states; j++) {
				float value = values[i];
				total = total + value;
				i++;
			}
			Assert.assertEquals(total, 1.0, 0.0001);
		}

	}

	@Test(expected = InvalidValueException.class)
	public void testPoissonGeneratorException() throws InvalidValueException {
		double p = 4.0;
		double[] params = new double[1];
		params[0] = p;
		int number_samples2 = 100;
		int num_states2 = 3;
		SampleUtils.generateSamples(DISTRIBUTION_TYPE.POISSON, params,
				number_samples2, num_states2);

	}

	@Test
	public void testGaussianGenerator() throws InvalidValueException {
		double mean = 4.0;
		double std = 4.0;
		double[] params = new double[2];
		params[0] = mean;
		params[1] = std;
		int number_samples = 120;
		int num_states = 3;
		float[] values;
		values = SampleUtils.generateSamples(DISTRIBUTION_TYPE.GAUSSIAN, params,
				number_samples, num_states);

		for (int i = 0; i < number_samples;) {
			float total = 0;
			for (int j = 0; j < num_states; j++) {
				float value = values[i];
				total = total + value;
				i++;
			}
			Assert.assertEquals(total, 1.0, 0.0001);
		}

	}

	@Test(expected = InvalidValueException.class)
	public void testGaussianGeneratorException() throws InvalidValueException {
		double mean = 4.0;
		double std = 4.0;
		double[] params = new double[2];
		params[0] = mean;
		params[1] = std;
		int number_samples2 = 100;
		int num_states2 = 3;
		SampleUtils.generateSamples(DISTRIBUTION_TYPE.GAUSSIAN, params,
				number_samples2, num_states2);

	}

	@Test
	public void testExponentialGenerator() throws InvalidValueException {
		double rate = 4.0;
		double[] params = new double[1];
		params[0] = rate;
		int number_samples = 120;
		int num_states = 3;
		float[] values;
		values = SampleUtils.generateSamples(DISTRIBUTION_TYPE.EXPONENTIAL,
				params, number_samples, num_states);

		for (int i = 0; i < number_samples;) {
			float total = 0;
			for (int j = 0; j < num_states; j++) {
				float value = values[i];
				total = total + value;
				i++;
			}
			Assert.assertEquals(total, 1.0, 0.0001);
		}

	}

	@Test(expected = InvalidValueException.class)
	public void testExponentialGeneratorException()
			throws InvalidValueException {
		double rate = 4.0;
		double[] params = new double[21];
		params[0] = rate;
		int number_samples2 = 100;
		int num_states2 = 3;
		SampleUtils.generateSamples(DISTRIBUTION_TYPE.EXPONENTIAL, params,
				number_samples2, num_states2);

	}

	@Test
	public void testBetaGenerator() throws InvalidValueException {
		double alpha = 5.0;
		double beta = 7.0;
		double[] params = new double[2];
		params[0] = alpha;
		params[1] = beta;
		int number_samples = 120;
		int num_states = 3;
		float[] values;
		values = SampleUtils.generateSamples(DISTRIBUTION_TYPE.BETA, params,
				number_samples, num_states);

		for (int i = 0; i < number_samples;) {
			float total = 0;
			for (int j = 0; j < num_states; j++) {
				float value = values[i];
				total = total + value;
				i++;
			}
			Assert.assertEquals(total, 1.0, 0.0001);
		}

	}

	@Test(expected = InvalidValueException.class)
	public void testBetaGeneratorException() throws InvalidValueException {
		double alpha = 5.0;
		double beta = 7.0;
		double[] params = new double[2];
		params[0] = alpha;
		params[1] = beta;
		int number_samples2 = 100;
		int num_states2 = 3;
		SampleUtils.generateSamples(DISTRIBUTION_TYPE.BETA, params,
				number_samples2, num_states2);
	}

}
