/**
 * 
 */
package unbbayes.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import cc.mallet.types.Dirichlet;
import cc.mallet.util.Randoms;

/**
 * @author src-shou.matsumoto
 *
 */
public class DirichletSamplerTest {

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for {@link unbbayes.util.DirichletSampler#sample()}.
	 */
	@Test
	public void testSample() {

		int numSamples = 2000;
		double[] alpha = new double[numSamples];

		// randomly generate alpha parameter
		for (int i = 0; i < alpha.length; i++) {
			alpha[i] = (Math.random() * numSamples);
		}

		Dirichlet dirMallet = new Dirichlet(Arrays.copyOf(alpha, alpha.length));
		DirichletSampler dirSampler = new DirichletSampler(
				Arrays.copyOf(alpha, alpha.length));

		// calculate normalized alpha
		double sum = 0;
		for (int i = 0; i < alpha.length; i++) {
			sum += alpha[i];
		}
		assertNotEquals(0f, sum, 0.000005);
		for (int i = 0; i < alpha.length; i++) {
			alpha[i] /= sum;
		}

		// sample mallet, calculate average, count time
		double[] sumDirichletSample = new double[alpha.length];
		Arrays.fill(sumDirichletSample, 0d);
		double timeBeforeExecution = System.currentTimeMillis();
		for (int i = 0; i < numSamples; i++) {
			double[] dist = dirMallet.nextDistribution();
			// sum distribution, so that later we can check that average is
			// close to normalized alpha
			for (int j = 0; j < dist.length; j++) {
				sumDirichletSample[j] += dist[j];
			}
		}
		// collect execution time
		double executionTimeMallet = System.currentTimeMillis()
				- timeBeforeExecution;

		// check that average is near (not larger than some error margin)
		// normalized alpha
		for (int i = 0; i < sumDirichletSample.length; i++) {
			sumDirichletSample[i] /= numSamples;
			assertEquals("Index = " + i, alpha[i], sumDirichletSample[i], 0.01);
		}

		// sample from DirichletSampler, calculate average, count time
		Arrays.fill(sumDirichletSample, 0d);
		timeBeforeExecution = System.currentTimeMillis();
		for (int i = 0; i < numSamples; i++) {
			double[] dist = dirSampler.sample();
			// sum distribution, so that later we can check that average is
			// close to normalized alpha
			for (int j = 0; j < dist.length; j++) {
				sumDirichletSample[j] += dist[j];
			}
		}
		// collect execution time
		double executionTimeDirichletSampler = System.currentTimeMillis()
				- timeBeforeExecution;

		// check that average is near (not larger than some error margin)
		// normalized alpha
		for (int i = 0; i < sumDirichletSample.length; i++) {
			sumDirichletSample[i] /= numSamples;
			assertEquals("Index = " + i, alpha[i], sumDirichletSample[i], 0.01);
		}

		// check that time of DirichletSampler is at least as fast of mallet +-
		// 0.5 seconds
		assertTrue("Time (millils) dirichletsampler/mallet: "
				+ executionTimeDirichletSampler + "/" + executionTimeMallet,
				executionTimeDirichletSampler <= (executionTimeMallet + 500));

	}

	/**
	 * Test method for
	 * {@link Dirichlet#learnParameters(double[], int[][], int[])}
	 */
	@Test
	public void testLearnDirichlet() throws Exception {
		int iterationsToTest[] = { 1000, 2000, 5000 };
		int numSamplesToTest[] = { 100, 1000 };
		double[] baseAlpha = { 2, 8 };

		List<double[]> learnedParams = new ArrayList<>();
		for (int iterationIndex = 0; iterationIndex < iterationsToTest.length; iterationIndex++) {
			for (int sampleIndex = 0; sampleIndex < numSamplesToTest.length; sampleIndex++) {
				double[] ret = learnBetaDist(baseAlpha,
						iterationsToTest[iterationIndex],
						numSamplesToTest[sampleIndex]);
				learnedParams.add(ret);
			}
		}

		for (double[] params : learnedParams) {
			assertEquals(baseAlpha[0], params[0], 2);
			assertEquals(baseAlpha[1], params[1], 2);
		}
	}

	/**
	 * Uses {@link Dirichlet#learnParametersWithDigamma(Object[])} to learn the
	 * alpha and beta parameters of dirichlet.
	 * 
	 * @param initialAlpha
	 *            : alpha parameters to start the iteration.
	 *            {@link Dirichlet#learnParametersWithDigamma(Object[])} is an
	 *            iterative process that searches for the maximum likelihood
	 *            starting from this point.
	 * @param numIterations
	 *            : number of histograms to sample (this is used for training --
	 *            it impacts the precision)
	 * @param histogramSize
	 *            : number of beta-binomial samples to be used to sample a
	 *            histogram (this is used to generate 1 sample -- does not
	 *            impact the precision so much compared to the number of
	 *            iterations).
	 * @return 1-dimensional array containing 2 elements: the alpha and beta
	 *         parameters of Beta distribution.
	 */
	public double[] learnBetaDist(double initialAlpha[], int numIterations,
			int histogramSize) {
		Randoms random = new Randoms();

		Dirichlet betaSampler = new Dirichlet(initialAlpha);

		Object[] observations = new Object[numIterations];
		for (int iteration = 0; iteration < numIterations; iteration++) {
			double[] distribution = betaSampler.nextDistribution();
			int[] histogram = new int[distribution.length];
			for (int sample = 0; sample < histogramSize; sample++) {
				histogram[random.nextDiscrete(distribution)]++;
			}
			observations[iteration] = histogram;
		}

		Dirichlet learnedBeta = new Dirichlet(2, 1);
		learnedBeta.learnParametersWithDigamma(observations);

		double[] ret = new double[initialAlpha.length];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = learnedBeta.alpha(i);
		}
		return ret;
	}

}
