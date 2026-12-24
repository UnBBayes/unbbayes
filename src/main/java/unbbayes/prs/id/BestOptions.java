package unbbayes.prs.id;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;

/**
 * Tells which options of a decision are the best ones. The junction tree works with float numbers, so two options that are equally good
 * can differ in the last digits. Everything that names a best option asks here, so that a tie is a tie everywhere (#3531).
 */
public final class BestOptions {

	/** The largest difference that rounding makes, for each unit of the utilities. */
	private static final double PRECISION = 1e-6;

	private final double tolerance;

	/** @param network an influence diagram; utilities that are entered later aren't seen */
	public BestOptions(Network network) {
		double sum = 0;
		for (Node node : network.getNodes()) {
			if (node instanceof UtilityNode) {
				PotentialTable table = (PotentialTable) ((UtilityNode) node).getProbabilityFunction();
				double largest = 0;
				for (int i = 0; i < table.tableSize(); i++) {
					largest = Math.max(largest, Math.abs(table.getValue(i)));
				}
				sum += largest;
			}
		}
		tolerance = PRECISION * sum;
	}

	/** @return whether two expected utilities differ by no more than the rounding */
	public boolean areEqual(double utility, double other) {
		return Math.abs(utility - other) <= tolerance;
	}

	/**
	 * @param utilities one for each option; NaN for an option that has none, because the findings rule it out
	 * @return the options with the highest number, and those that are equally good, in their order; empty if no option has a number
	 */
	public List<Integer> of(double[] utilities) {
		double highest = Double.NEGATIVE_INFINITY;
		for (double utility : utilities) {
			if (utility > highest) {
				highest = utility;
			}
		}
		List<Integer> best = new ArrayList<Integer>();
		for (int i = 0; i < utilities.length; i++) {
			if (areEqual(utilities[i], highest)) {
				best.add(i);
			}
		}
		return best;
	}
}
