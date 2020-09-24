package unbbayes.util.distributions.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.distribution.PoissonDistribution;

import unbbayes.util.distributions.exceptions.InvalidValueException;




public class PoissonDistributionGenerator implements IProbabilityGenerator {

	private double p;
	private PoissonDistribution poissonDist;

	public PoissonDistributionGenerator(double p) throws InvalidValueException {

		if (p >= 1.0) {
			this.p = p;
		}

		else {
			throw new InvalidValueException("p needs to be > 1.0");
		}

	}

	@Override
	public Map<Double, Double> generateValues(int count) {
		Map<Double, Double> values = new HashMap<Double, Double>();
		poissonDist = new PoissonDistribution(p);

		for (int i = 0; i < count; i++) {
			int value = -1;
			double probability = -1;

			while (probability < 0 || probability >1.0) {
				value = poissonDist.sample();
				probability = poissonDist.probability(value);
			}

			values.put((double) value, probability);

		}

		return values;
	}

	@Override
	public double getExpectedMean() {
		return poissonDist.getMean();
	}

	@Override
	public double getExpectedStandardDeviation() {
		return Math.sqrt(poissonDist.getNumericalVariance());
	}

	@Override
	public String getDescription() {
		return "Poisson Distribution (p = " + p + ")";
	}

	public boolean isDiscrete() {
		return true;
	}

	@Override
	public List<Double> generateSamples(int count) {
		List<Double> values = new ArrayList<Double>();
		poissonDist = new PoissonDistribution(p);

		for (int i = 0; i < count; i++) {
			int value = -1;
			double probability = -1;

			while (probability < 0 || probability >1.0) {
				value = poissonDist.sample();
				
				probability = poissonDist.probability(value);
			}

			values.add(probability);

		}
		return values;
	}

}
