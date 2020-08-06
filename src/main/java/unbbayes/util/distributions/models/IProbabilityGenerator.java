package unbbayes.util.distributions.models;

import java.util.List;
import java.util.Map;


public interface IProbabilityGenerator {
	
	public enum DISTRIBUTION_TYPE {
		BETA, EXPONENTIAL, GAUSSIAN, POISSON, WEIBULL
	}
	
	public Map<Double, Double> generateValues(int count);

	public List<Double> generateSamples(int count);
	
	public double getExpectedMean();

	public double getExpectedStandardDeviation();

	public String getDescription();
	
	public boolean isDiscrete();
	
}
