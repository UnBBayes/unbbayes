package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.DoubleBinaryOperator;

/**
 * The bins of a numeric node: edges <code>e0 &lt; e1 &lt; ... &lt; eK</code>, each with its {@link Origin}. A bin holds its
 * lower edge and not its upper one, except the last bin of a real number, which holds both. The first and the last edge are
 * the ends of the type's range, so an open range gives open tail bins. For whole numbers the last edge is one above the
 * range, as {@code X <= 10} is {@code X < 11}: so the largest value can have a bin of its own, which {@code X = 10} needs.
 * Immutable.
 */
public final class BinEdges {

	/** @return the last edge of this type */
	private static double end(NumericType type) {
		return type.isWhole() ? type.getHigh() + 1 : type.getHigh();
	}

	/** Why an edge is there. If there are several reasons, the first one in this order counts. */
	public enum Origin {
		/** an end of the type's range */
		RANGE,
		/** a child compares the node with this number, or an observed range ends here, so the answer is exact there */
		THRESHOLD,
		/** the user asked for it; it is never moved */
		USER,
		/** filled in, to have enough bins */
		AUTOMATIC
	}

	private final NumericType type;
	private final double[] edges;
	private final Origin[] origins;

	private BinEdges(NumericType type, TreeMap<Double, Origin> all) {
		this.type = type;
		this.edges = all.keySet().stream().mapToDouble(Double::doubleValue).toArray();
		this.origins = all.values().toArray(new Origin[0]);
	}

	/**
	 * Puts edges together. A number that comes from several sources is one edge.
	 * @param thresholds see {@link #thresholds(NumericType, Comparison, double)}. One outside the range is left out: every
	 *            value is on the same side of it
	 * @param user edges the user asked for; one outside the range is refused
	 * @param automatic edges that fill up the number of bins, all inside the range
	 */
	public static BinEdges of(NumericType type, Collection<Double> thresholds, Collection<Double> user,
			Collection<Double> automatic) {
		TreeMap<Double, Origin> all = new TreeMap<Double, Origin>();
		all.put(type.getLow(), Origin.RANGE);
		all.put(end(type), Origin.RANGE);
		for (double edge : thresholds) {
			if (Double.isNaN(edge)) {
				throw new NumericModelException("NaN can't be an edge of a node of type " + type + ".");
			}
			if (edge > type.getLow() && edge < end(type)) {
				add(type, all, edge, Origin.THRESHOLD);
			}
		}
		for (double edge : user) {
			add(type, all, edge, Origin.USER);
		}
		for (double edge : automatic) {
			add(type, all, edge, Origin.AUTOMATIC);
		}
		return new BinEdges(type, all);
	}

	private static void add(NumericType type, Map<Double, Origin> all, double edge, Origin origin) {
		if (!type.contains(edge)) {
			throw new NumericModelException(Numbers.text(edge) + " can't be an edge of a node of type " + type + ".");
		}
		all.putIfAbsent(edge + 0.0, origin); // + 0.0 turns -0.0 into 0.0, which a map keeps apart
	}

	/**
	 * The edges that make a comparison with a constant exact: with them, every bin is on one side of it. For whole numbers,
	 * {@code X <= 3} is {@code X < 4}, and {@code X = 3} needs the bin from 3 to 4.
	 */
	public static List<Double> thresholds(NumericType type, Comparison comparison, double constant) {
		if (!type.isWhole()) {
			if (comparison == Comparison.EQUAL || comparison == Comparison.NOT_EQUAL) {
				throw new NumericModelException("A real number equals " + Numbers.text(constant)
						+ " with probability 0. Compare it with <, <=, > or >=.");
			}
			return Collections.singletonList(constant);
		}
		Numbers.checkHasNeighbours(constant);
		switch (comparison) {
		case LESS:
		case AT_LEAST:
			return Collections.singletonList(Math.ceil(constant));
		case AT_MOST:
		case MORE:
			return Collections.singletonList(Math.floor(constant) + 1);
		default:
			return Numbers.isWholeOrInfinite(constant) ? Arrays.asList(constant, constant + 1) : Collections.<Double>emptyList();
		}
	}

	/**
	 * @param more the ends of an observed range
	 * @return these edges and more, which split bins. One that is there already is a threshold now: the belief jumps there. An end of
	 *         the type's range, or a number outside it, changes nothing
	 */
	BinEdges with(Collection<Double> more) {
		TreeMap<Double, Origin> all = new TreeMap<Double, Origin>();
		for (int i = 0; i < edges.length; i++) {
			all.put(edges[i], origins[i]);
		}
		for (double edge : more) {
			if (edge > edges[0] && edge < edges[edges.length - 1]) {
				all.remove(edge + 0.0);
				add(type, all, edge, Origin.THRESHOLD);
			}
		}
		return new BinEdges(type, all);
	}

	public NumericType getType() {
		return type;
	}

	/** @return the number of bins, one less than the number of edges */
	public int getBinCount() {
		return edges.length - 1;
	}

	/** @param i from 0 to {@link #getBinCount()}, both included */
	public double getEdge(int i) {
		return edges[i];
	}

	/** @param i from 0 to {@link #getBinCount()}, both included */
	public Origin getOrigin(int i) {
		return origins[i];
	}

	/** @return the edges between the ends of the range that have this origin */
	public List<Double> getEdges(Origin origin) {
		List<Double> found = new ArrayList<Double>();
		for (int i = 0; i < edges.length; i++) {
			if (origins[i] == origin) {
				found.add(edges[i]);
			}
		}
		return found;
	}

	/** @return whether the bins are the same, whatever their edges are there for */
	public boolean hasSameBins(BinEdges other) {
		return other != null && type.equals(other.type) && Arrays.equals(edges, other.edges);
	}

	/** @return whether a bin starts or ends at this number */
	public boolean isEdge(double value) {
		return Arrays.binarySearch(edges, value + 0.0) >= 0;
	}

	/** @return the bin that has the value, from 0 */
	public int binOf(double value) {
		if (!type.contains(value)) {
			throw new NumericModelException(Numbers.text(value) + " is not a value of type " + type + ".");
		}
		int i = Arrays.binarySearch(edges, value + 0.0);
		return Math.min(i >= 0 ? i : -i - 2, getBinCount() - 1); // a real number's last bin holds its upper end too
	}

	/** @return the probability of each bin. The distribution must stay inside the range */
	public double[] probabilities(NumericDistribution distribution) {
		return ofBins(distribution, distribution::probability);
	}

	/** @return the natural logarithm of the probability of each bin, also where the probability is too small for a double */
	double[] logProbabilities(NumericDistribution distribution) {
		return ofBins(distribution, distribution::logProbability);
	}

	private double[] ofBins(NumericDistribution distribution, DoubleBinaryOperator probability) {
		if (distribution.getLow() < type.getLow() || distribution.getHigh() > type.getHigh()) {
			throw new NumericModelException("The distribution can leave the range of " + type + ".");
		}
		double[] result = new double[getBinCount()];
		for (int i = 0; i < result.length; i++) {
			// nothing is beyond the ends, so the outer bins may take all there is
			result[i] = probability.applyAsDouble(i == 0 ? Double.NEGATIVE_INFINITY : edges[i],
					i == result.length - 1 ? Double.POSITIVE_INFINITY : edges[i + 1]);
		}
		return result;
	}


	@Override
	public boolean equals(Object other) {
		return other instanceof BinEdges && hasSameBins((BinEdges) other) && Arrays.equals(origins, ((BinEdges) other).origins);
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(edges);
	}

	@Override
	public String toString() {
		StringBuilder text = new StringBuilder();
		for (double edge : edges) {
			text.append(text.length() == 0 ? "" : ", ").append(Numbers.text(edge));
		}
		return text.toString();
	}
}
