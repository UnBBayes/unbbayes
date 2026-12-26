package unbbayes.actions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;

/**
 * About which value a number has before anything is observed, also in a network that isn't compiled: the picture of a formula is
 * drawn at it (#2804). The beliefs of a node's parents are taken as if they didn't depend on each other, and a step counts with its
 * middle, so it isn't the exact average. The window says which value it used.
 */
final class PriorAverages {

	/** So many numbers of the tables above are read at most; a node beyond that counts as if nothing were known. */
	private static final int MOST_READ = 2000000;

	private final Map<Node, double[]> known = new IdentityHashMap<Node, double[]>();
	private int read;

	/** @return the average, rounded to a place that its spread makes sensible */
	static double of(ProbabilisticNode number) {
		double[] beliefs = new PriorAverages().beliefs(number);
		BinEdges steps = number.getNumericPart().getEdges();
		double average = 0;
		double squares = 0;
		for (int i = 0; i < beliefs.length; i++) {
			double middle = middle(steps, i);
			average += beliefs[i] * middle;
			squares += beliefs[i] * middle * middle;
		}
		double spread = Math.sqrt(Math.max(0, squares - average * average));
		if (steps.getType().isWhole()) {
			return Math.rint(average);
		}
		if (!(spread > 0)) {
			return average;
		}
		int places = (int) -Math.floor(Math.log10(spread / 2));
		double rounded = new BigDecimal(average).setScale(places, RoundingMode.HALF_EVEN).doubleValue();
		return Math.max(steps.getType().getLow(), Math.min(steps.getType().getHigh(), rounded));
	}

	private static double middle(BinEdges steps, int step) {
		double low = steps.getEdge(step);
		double high = steps.getEdge(step + 1);
		if (Double.isInfinite(low) && Double.isInfinite(high)) {
			return 0;
		}
		return Double.isInfinite(low) ? high : Double.isInfinite(high) ? low : (low + high - (steps.getType().isWhole() ? 1 : 0)) / 2;
	}

	private double[] beliefs(Node node) {
		double[] beliefs = known.get(node);
		if (beliefs == null) {
			known.put(node, same(node)); // for a network with a cycle, which can't be calculated anyway
			beliefs = calculated(node);
			known.put(node, beliefs);
		}
		return beliefs;
	}

	private static double[] same(Node node) {
		double[] same = new double[Math.max(1, node.getStatesSize())];
		Arrays.fill(same, 1.0 / same.length);
		return same;
	}

	private double[] calculated(Node node) {
		double[] beliefs = new double[node.getStatesSize()];
		PotentialTable table = node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getProbabilityFunction() : null;
		if (table == null || table.variableCount() == 0 || table.getVariableAt(0) != node || table.tableSize() > MOST_READ - read) {
			return same(node);
		}
		read += table.tableSize();
		double[][] parents = new double[table.variableCount() - 1][];
		int columns = 1;
		for (int i = 0; i < parents.length; i++) {
			parents[i] = beliefs((Node) table.getVariableAt(i + 1));
			columns *= parents[i].length;
		}
		if (columns * beliefs.length != table.tableSize()) {
			return same(node);
		}
		double total = 0;
		for (int column = 0; column < columns; column++) {
			double weight = 1;
			int rest = column;
			for (double[] parent : parents) {
				weight *= parent[rest % parent.length];
				rest /= parent.length;
			}
			for (int state = 0; state < beliefs.length && weight > 0; state++) {
				double each = weight * table.getValue(column * beliefs.length + state);
				beliefs[state] += each;
				total += each;
			}
		}
		if (!(total > 0)) {
			return same(node);
		}
		for (int state = 0; state < beliefs.length; state++) {
			beliefs[state] /= total;
		}
		return beliefs;
	}
}
