package unbbayes.util.distributions;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;

import unbbayes.util.distributions.exceptions.InvalidValueException;
import unbbayes.util.distributions.models.BetaDistributionGenerator;
import unbbayes.util.distributions.models.ExponentialDistributionGenerator;
import unbbayes.util.distributions.models.GaussianDistributionGenerator;
import unbbayes.util.distributions.models.PoissonDistributionGenerator;
import unbbayes.util.distributions.models.WeibullDistributionGenerator;

public class GeneratorTests {

	@Test
	public void betaDistGeneratorTest() throws InvalidValueException {

		BetaDistributionGenerator betaGen;
		betaGen = new BetaDistributionGenerator(5, 7);
		List<Double> samples = betaGen.generateSamples(100);

		assertNotNull(samples);

		for (double value : samples) {
			assertTrue(value >= 0.0d);
			assertTrue(value <= 1.0d);
		}

	}

	@Test(expected = InvalidValueException.class)
	public void betaDistGeneratorTestException() throws InvalidValueException {
		new BetaDistributionGenerator(0, 0);
		new BetaDistributionGenerator(0, 3);
		new BetaDistributionGenerator(3, 0);
	}

	@Test
	public void exponencialDistGeneratorTest() throws InvalidValueException {
		ExponentialDistributionGenerator expoGen;
		expoGen = new ExponentialDistributionGenerator(4);
		List<Double> samples = expoGen.generateSamples(100);

		assertNotNull(samples);

		for (double value : samples) {
			assertTrue(value >= 0.0d);
			assertTrue(value <= 1.0d);
		}

	}

	@Test(expected = InvalidValueException.class)
	public void exponencialDistGeneratorTestException()
			throws InvalidValueException {
		new ExponentialDistributionGenerator(0);
	}

	@Test
	public void gaussianDistGeneratorTest() throws InvalidValueException {
		GaussianDistributionGenerator gaussGen;
		gaussGen = new GaussianDistributionGenerator(4, 4);
		List<Double> samples = gaussGen.generateSamples(100);

		assertNotNull(samples);

		for (double value : samples) {
			assertTrue(value >= 0.0d);
			assertTrue(value <= 1.0d);
		}
	}

	@Test(expected = InvalidValueException.class)
	public void gaussianDistGeneratorTestException()
			throws InvalidValueException {
		new GaussianDistributionGenerator(0, 0);
	}

	@Test
	public void poissonDistGeneratorTest() throws InvalidValueException {
		PoissonDistributionGenerator poissonGen;
		poissonGen = new PoissonDistributionGenerator(4);
		List<Double> samples = poissonGen.generateSamples(100);

		assertNotNull(samples);

		for (double value : samples) {
			assertTrue(value >= 0.0d);
			assertTrue(value <= 1.0d);
		}

	}

	@Test(expected = InvalidValueException.class)
	public void poissonDistGeneratorTestException()
			throws InvalidValueException {
		new PoissonDistributionGenerator(0);

	}

	@Test
	public void weibullDistGeneratorTest() throws InvalidValueException {
		WeibullDistributionGenerator wbGen;
		wbGen = new WeibullDistributionGenerator(4, 4);
		List<Double> samples = wbGen.generateSamples(100);

		assertNotNull(samples);

		for (double value : samples) {
			assertTrue(value >= 0.0d);
			assertTrue(value <= 1.0d);
		}

	}

	@Test(expected = InvalidValueException.class)
	public void weibullDistGeneratorTestException()
			throws InvalidValueException {
		new WeibullDistributionGenerator(0, 0);
		new WeibullDistributionGenerator(3, 0);
		new WeibullDistributionGenerator(0, 3);

	}

}
