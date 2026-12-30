package unbbayes.simulation.likelihoodweighting;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;

/**
 * The probability of a state in each drawn table, each with a weight: the sum of the weights of the table's samples (#4325).
 * The mean, the variance and the standard deviation count the weights; the rest of the statistics don't.
 */
class WeightedStatistics extends DescriptiveStatistics {

	private static final long serialVersionUID = 1L;

	/** One for each value, in the order of the values */
	private final List<Double> weights = new ArrayList<Double>();

	@Override
	public void addValue(double value) {
		add(value, 1);
	}

	/** @param weight how much the value counts; above 0 */
	void add(double value, double weight) {
		weights.add(weight);
		super.addValue(value);
	}

	@Override
	public double getMean() {
		double sum = 0;
		double total = 0;
		for (int i = 0; i < weights.size(); i++) {
			sum += weights.get(i) * getElement(i);
			total += weights.get(i);
		}
		return sum / total; // NaN without values, as the superclass says
	}

	/** The unbiased weighted variance: with equal weights, the ordinary one. 0 for one value. */
	@Override
	public double getVariance() {
		if (weights.isEmpty()) {
			return Double.NaN;
		}
		double mean = getMean();
		double total = 0;
		for (double weight : weights) {
			total += weight;
		}
		double squares = 0;
		double freedom = 0; // the total minus the sum of the squared weights over the total
		for (int i = 0; i < weights.size(); i++) {
			double difference = getElement(i) - mean;
			squares += weights.get(i) * difference * difference;
			freedom += weights.get(i) * ((total - weights.get(i)) / total);
		}
		return freedom > 0 ? squares / freedom : 0;
	}

	@Override
	public double getStandardDeviation() {
		return Math.sqrt(getVariance());
	}

	@Override
	public void clear() {
		weights.clear();
		super.clear();
	}

	@Override
	public DescriptiveStatistics copy() {
		WeightedStatistics copy = new WeightedStatistics();
		for (int i = 0; i < weights.size(); i++) {
			copy.add(getElement(i), weights.get(i));
		}
		return copy;
	}
}
