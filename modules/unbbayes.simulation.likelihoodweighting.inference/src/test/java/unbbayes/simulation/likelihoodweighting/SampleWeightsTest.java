package unbbayes.simulation.likelihoodweighting;

import static org.junit.Assert.assertArrayEquals;

import java.util.Arrays;

import org.junit.Test;

/** The sum of the weights, which all likelihood weighting algorithms use, also the second-order one (#4317). */
public class SampleWeightsTest {

	/** 5 million times 0.1. In a <code>float</code>, each addend was rounded once the sum was large. */
	@Test
	public void millionsOfSmallWeightsAreAddedUpExactly() {
		byte[][] samples = new byte[5000001][];
		Arrays.fill(samples, new byte[] { 0, 1 });
		samples[5000000] = new byte[] { 0, 0 };
		float[] weights = new float[samples.length];
		Arrays.fill(weights, 0.1f);
		assertArrayEquals(new float[] { 0.1f, 500000 }, SampleWeights.addUp(samples, 1, weights, 2), 0.04f);
	}
}
