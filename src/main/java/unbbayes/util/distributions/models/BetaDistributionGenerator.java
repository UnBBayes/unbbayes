package unbbayes.util.distributions.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.distribution.BetaDistribution;
import org.apache.commons.math3.random.JDKRandomGenerator;
import org.apache.commons.math3.random.RandomGenerator;

import unbbayes.util.distributions.exceptions.InvalidValueException;



public class BetaDistributionGenerator implements IProbabilityGenerator {

	private double alpha;
	private double beta;

	private BetaDistribution betaDist;

	public BetaDistributionGenerator(double alpha, double beta) throws InvalidValueException {
		
			if (alpha >= 0.5 && beta >= 0.5) {
				this.alpha = alpha;
				this.beta = beta;
			}

			else {
				throw new InvalidValueException("alpha and beta needs to be > 0.5");
			}
	}

	@Override
	public Map<Double, Double> generateValues(int count) {
		Map<Double, Double> values = new HashMap<Double, Double>();
		RandomGenerator rngen = new JDKRandomGenerator();
		betaDist = new BetaDistribution(rngen, alpha, beta);

		for (int i = 0; i < count; i++) {
			double value = -1;
			double probability = -1;

			while (value < 0 || probability < 0) {
				value = betaDist.sample();
				probability = betaDist.density(value);
			}
			
			values.put(value, probability);
		}

		return values;
	}

	@Override
	public double getExpectedMean() {
		return this.betaDist.getNumericalMean();
	}

	@Override
	public double getExpectedStandardDeviation() {
		return Math.sqrt(betaDist.getNumericalVariance());
	}

	@Override
	public String getDescription() {
		return "Beta Distribution (alpha = " + alpha + ", beta = " + beta + ")";
	}

	@Override
	public boolean isDiscrete() {
		return false;
	}

	@Override
	public List<Double> generateSamples(int count) {
		Map<Double, Double> values = generateValues(count);
		List<Double> valueList = new ArrayList<Double>(values.keySet());
		return valueList;
	}

}
