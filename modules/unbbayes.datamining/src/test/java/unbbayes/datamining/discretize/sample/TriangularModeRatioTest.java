package unbbayes.datamining.discretize.sample;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The triangular sampler puts the mode where the mode ratio says (#3207). */
public class TriangularModeRatioTest {

	/** The mean of a triangular distribution is (lower + upper + mode) / 3. */
	private static void assertMean(float ratio, double mode) {
		TriangularDistributionSampler sampler = new TriangularDistributionSampler() {
		};
		sampler.setModeRatio(ratio);
		int samples = 100000;
		double sum = 0;
		for (int i = 0; i < samples; i++) {
			sum += sampler.generateSample("_2_to_12");
		}
		// the standard error is below 0.008
		assertEquals((2 + 12 + mode) / 3, sum / samples, 0.05);
	}

	@Test
	public void theModeFollowsTheRatio() {
		assertMean(0f, 2);
		assertMean(0.25f, 4.5);
		assertMean(1f, 12);
	}

	@Test
	public void aRatioOutsideTheIntervalIsHeldAtItsEnd() {
		assertMean(1.5f, 12);
		assertMean(-1f, 2);
	}
}
