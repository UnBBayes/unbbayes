package unbbayes.util.distributions.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.distribution.ExponentialDistribution;
import org.apache.commons.math3.random.JDKRandomGenerator;
import org.apache.commons.math3.random.RandomGenerator;

import unbbayes.util.distributions.exceptions.InvalidValueException;


public class ExponentialDistributionGenerator implements IProbabilityGenerator {

	private  double rate;
	private ExponentialDistribution expoDist;

	public ExponentialDistributionGenerator(double rate) throws InvalidValueException {
		
			if (rate >= 1) {
				this.rate = rate;
			}
		
			else {
				throw new InvalidValueException("rate needs to be >= 1.0");
			}
		
	}

	@Override
	public Map<Double, Double> generateValues(int count) {
		Map<Double, Double> values = new HashMap<Double, Double>();
		RandomGenerator rngen = new JDKRandomGenerator();

		expoDist = new ExponentialDistribution(rngen, rate);

		for (int i = 0; i < count; i++) {
			double value = -1;
			double probability =-1;
			
			while (value < 0 || probability < 0) {
				value = expoDist.sample();
				probability = expoDist.density(value);
			}
			
			values.put(value, probability);
		}

		return values;
	}

	@Override
	public double getExpectedMean() {
		return expoDist.getMean();
	}

	@Override
	public double getExpectedStandardDeviation() {
		return Math.sqrt(expoDist.getNumericalVariance());
	}

	@Override
	public String getDescription() {
		return "Exponential Distribution (\u03bb = " + rate + ")";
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
