package unbbayes.simulation.likelihoodweighting;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class WeightedStatisticsTest {

	@Test
	public void valuesCountWithTheirWeights() {
		WeightedStatistics statistics = new WeightedStatistics();
		statistics.add(0.2, 3);
		statistics.add(0.6, 1);
		assertEquals(0.3, statistics.getMean(), 1e-12);
		assertEquals(Math.sqrt(0.03), statistics.getStandardDeviation(), 1e-12);
		assertEquals(0.03, statistics.copy().getVariance(), 1e-12);
	}

	/** One table with nearly all the weight: a probability can't vary by more than 0.5 (#4325). */
	@Test
	public void theStandardDeviationOfAProbabilityIsAtMostHalf() {
		WeightedStatistics statistics = new WeightedStatistics();
		statistics.add(1, 1);
		statistics.add(0, 0.000001);
		assertEquals(0.001, statistics.getStandardDeviation(), 1e-6);
	}
}
