package unbbayes.util.distributions.models;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.math3.distribution.NormalDistribution;
import org.apache.commons.math3.random.JDKRandomGenerator;
import org.apache.commons.math3.random.RandomGenerator;

import unbbayes.util.distributions.exceptions.InvalidValueException;


public class GaussianDistributionGenerator implements IProbabilityGenerator{
	
	private  double mean;
	private  double std;
    
    public GaussianDistributionGenerator(double mean, double standardDeviation) throws InvalidValueException {
    	
			if (mean >= 0.0 && standardDeviation >= 0.1) {
				this.mean = mean;
				this.std = standardDeviation;
			}
		
			else {
				throw new InvalidValueException("means needs to be > 0.0 and standard deviation >=0.1");
			}
    	
	}

	
	@Override
	public Map<Double, Double> generateValues(int count) {
		Map<Double, Double> values =   new HashMap<Double, Double>();
		RandomGenerator rngen = new JDKRandomGenerator();
		NormalDistribution normalDist = new NormalDistribution(rngen,mean,std);
		
		for (int i=0; i<count; i++) {
			double value = -1;
			double probability = -1;

			while (value < 0 || probability < 0 || probability>1.0 || value>1.0) {
				value = normalDist.sample();
				probability = normalDist.density(value);
			}

			values.put(value, probability);
		}
		
		return values;
	}
	
	@Override
	public double getExpectedMean() {
		return mean;
	}

	@Override
	public double getExpectedStandardDeviation() {
		return std;
	}

	@Override
	public String getDescription() {
		return "Gaussian Distribution (\u03bc = " + mean + ", \u03c3 = " + std + ")";
	}
	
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
