package unbbayes.util.distributions.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.distribution.WeibullDistribution;
import org.apache.commons.math3.random.JDKRandomGenerator;
import org.apache.commons.math3.random.RandomGenerator;

import unbbayes.util.distributions.exceptions.InvalidValueException;


public class WeibullDistributionGenerator implements IProbabilityGenerator {
	private double alpha;
	private double beta;

	private WeibullDistribution weibullDist;

	public WeibullDistributionGenerator(double alpha, double beta) throws InvalidValueException {
		if (alpha >= 1.0 && beta >= 0.5) {
			this.alpha = alpha;
			this.beta = beta;
		}

		else {
			throw new InvalidValueException("alpha and beta needs to be > 0.0");
		}

	}

	@Override
	public Map<Double, Double> generateValues(int count) {
		Map<Double, Double> values = new HashMap<Double, Double>();
		RandomGenerator rngen = new JDKRandomGenerator();
		weibullDist = new WeibullDistribution(rngen, alpha, beta);

		for (int i = 0; i < count; i++) {

			double value = -1;
			double probability = -1;

			while ((value < 0 || probability < 0) || (probability > 1.0)) {
				value = weibullDist.sample();
				probability = weibullDist.density(value);
			}

			values.put(value, probability);
		}

		return values;
	}

	@Override
	public double getExpectedMean() {
		return this.weibullDist.getNumericalMean();
	}

	@Override
	public double getExpectedStandardDeviation() {
		return Math.sqrt(this.weibullDist.getNumericalVariance());
	}

	@Override
	public String getDescription() {
		return "Weibull Distribution (alpha = " + alpha + ", beta = " + beta + ")";
	}

	public boolean isDiscrete() {
		return false;
	}

	@Override
	public List<Double> generateSamples(int count) {
		Map<Double, Double> values = generateValues(count);
		List<Double> valueList = new ArrayList<Double>(values.values());
		return valueList;
	}
}
