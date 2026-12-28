package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.commons.math3.analysis.solvers.BrentSolver;

/**
 * What is believed about a number, also inside its bins: how probable a value below any limit is, the average, and where most
 * values are. Made by {@link NumericEvidence#summary}. Immutable.
 * <p>
 * The engine gives the probability of each bin only. A bin can't be taken as flat inside: the outer ones are wide, and nearly all
 * of their values are at one end. But each row of the node's table was filled from a distribution, and a child sees only which bin
 * a value is in. So inside a bin, a row keeps the shape of its distribution whatever was observed, and
 * <pre>
 * below(v) = the beliefs of the bins before v
 *          + the sum, over the rows r, of p(r, k) * P_r(e_k &lt;= X &lt; v) / P_r(e_k &lt;= X &lt; e_k+1)
 * </pre>
 * where k is the bin that holds v, from edge e_k to e_k+1, and p(r, k) is the belief in row r and bin k together.
 * <p>
 * Nothing is known inside a bin of <code>bins { ... }</code>: see {@link #isKnownInside()}.
 * <p>
 * The time of a call grows with the rows of the table. A curve of 240 values takes about 50 ms with 1,000 rows, which is two
 * numeric parents of 32 bins each, and 7 s with the 131,072 rows of the largest table. {@link #between} takes about a third of
 * that. So from some 2,000 rows on, neither belongs in the window's thread.
 */
public final class NumericSummary {

	/** with less than this, a table of floats can say 0 for a step that is possible */
	private static final double LEAST_IN_TABLE = 1e-30;

	/** from here on, a quotient of two probabilities loses digits, and their logarithms are used */
	private static final double LEAST_SAFE = 1e-290;

	/** an end is firm if it stays where it is with this much more or less probability below it: some ten times a float's rounding */
	private static final double NEAR = 1e-6;

	/** the observed value, or null */
	private final Double value;
	private final double[] edges;
	private final boolean whole;
	/** for each bin, the rows that are possible together with it */
	private final NumericDistribution[][] rows;
	/** for each bin, the belief in each of these rows together with the bin; all of them add up to 1 */
	private final double[][] beliefs;
	/** the belief in a value below each edge */
	private final double[] below;
	private final boolean knownInside;
	private final double[] wideStep;
	/** for {@link #drawnBetween}: every row, the belief in row r and bin k together, and the edges at which a jump is real */
	private final NumericDistribution[] allRows;
	private final double[] joint;
	private final boolean[] jumps;
	private final AnswerPrecision precision;

	/** @param value the observed value */
	NumericSummary(double value) {
		this.value = value;
		this.edges = null;
		this.whole = false;
		this.rows = null;
		this.beliefs = null;
		this.below = null;
		this.knownInside = true;
		this.wideStep = null;
		this.allRows = null;
		this.joint = null;
		this.jumps = null;
		this.precision = AnswerPrecision.EXACT;
	}

	/**
	 * @param rows the distribution of each row
	 * @param joint the belief in each row and bin together, not normalized: for row r and bin k at r * (number of bins) + k
	 * @param mayBeWide whether evidence below the node uses its value and not only its bins
	 * @param jumpsAtEdges whether evidence below the node uses its bins, through a table that has a column for each
	 * @param precision of the probabilities of its bins
	 */
	NumericSummary(BinEdges bins, NumericDistribution[] rows, double[] joint, boolean mayBeWide, boolean jumpsAtEdges,
			AnswerPrecision precision) {
		int count = bins.getBinCount();
		this.value = null;
		this.whole = bins.getType().isWhole();
		this.edges = new double[count + 1];
		for (int k = 0; k <= count; k++) {
			edges[k] = bins.getEdge(k);
		}
		this.rows = new NumericDistribution[count][];
		this.beliefs = new double[count][];
		this.below = new double[count + 1];
		double total = Arrays.stream(joint).sum();
		boolean known = true;
		for (int k = 0; k < count; k++) {
			int size = 0;
			for (int r = 0; r < rows.length; r++) {
				size += joint[r * count + k] > 0 ? 1 : 0;
			}
			this.rows[k] = new NumericDistribution[size];
			this.beliefs[k] = new double[size];
			double sum = 0;
			int i = 0;
			for (int r = 0; r < rows.length; r++) {
				double each = joint[r * count + k] / total;
				if (each > 0) {
					this.rows[k][i] = rows[r];
					this.beliefs[k][i++] = each;
					sum += each;
					known &= !(rows[r] instanceof BinsDistribution);
				}
			}
			below[k + 1] = below[k] + sum;
		}
		this.knownInside = known;
		double[] wide = null;
		for (int k = 0; k < count && mayBeWide; k++) {
			if (below[k + 1] - below[k] > 0.5 && !(whole && edges[k + 1] - edges[k] == 1)) {
				wide = new double[] { edges[k], edges[k + 1] };
			}
		}
		this.wideStep = wide;
		this.precision = precision;
		this.allRows = rows;
		this.joint = Arrays.stream(joint).map(each -> each / total).toArray();
		this.jumps = new boolean[count + 1];
		for (int k = 0; k <= count; k++) {
			// an edge that somebody asked for makes the calculation finer and changes nothing about the number
			jumps[k] = jumpsAtEdges || bins.getOrigin(k) == BinEdges.Origin.RANGE || bins.getOrigin(k) == BinEdges.Origin.THRESHOLD;
		}
	}

	/**
	 * @return false if a possible row was written as <code>bins { ... }</code>, which gives only the probability of each bin. Then
	 *         {@link #below} and {@link #chanceFrom} answer only at the edges, and there is no average
	 */
	public boolean isKnownInside() {
		return knownInside;
	}

	/** @return the probability of a value less than this one, which isn't included itself; NaN if it isn't known */
	public double below(double limit) {
		return value != null ? value < limit ? 1 : 0 : side(limit, true);
	}

	/** @return the probability of this value or a larger one; NaN if it isn't known. A small one keeps its digits */
	public double chanceFrom(double limit) {
		return value != null ? value >= limit ? 1 : 0 : side(limit, false);
	}

	private double side(double limit, boolean isBelow) {
		if (Double.isNaN(limit)) {
			return limit;
		}
		double at = whole ? Math.ceil(limit) : limit; // less than 3.5 is less than 4
		int last = edges.length - 1;
		if (at <= edges[0]) {
			return isBelow ? 0 : 1;
		}
		if (at >= edges[last]) {
			return isBelow ? 1 : 0;
		}
		int k = Arrays.binarySearch(edges, at);
		if (k < 0) {
			k = -k - 2;
		}
		double sum = 0;
		if (isBelow) {
			sum = below[k];
		} else {
			for (int i = last - 1; i > k; i--) { // the small ones first
				sum += Arrays.stream(beliefs[i]).sum();
			}
		}
		if (at == edges[k]) {
			return isBelow ? sum : Math.min(1, sum + Arrays.stream(beliefs[k]).sum());
		}
		for (int i = 0; i < rows[k].length; i++) {
			if (rows[k][i] instanceof BinsDistribution) {
				return Double.NaN;
			}
			sum += beliefs[k][i] * share(rows[k][i], isBelow ? edges[k] : at, isBelow ? at : edges[k + 1], k);
		}
		return Math.min(1, sum);
	}

	/** @return how much of a row's probability in a bin is from low up to high, not included */
	private double share(NumericDistribution row, double low, double high, int bin) {
		double all = row.probability(edges[bin], edges[bin + 1]);
		return all > LEAST_SAFE ? row.probability(low, high) / all
				: Math.exp(row.logProbability(low, high) - row.logProbability(edges[bin], edges[bin + 1]));
	}

	/**
	 * For a picture only: how much is between each two neighbours of these values, drawn without the jumps that {@link #below} has at
	 * the edges. There, evidence gives a row one weight in a whole bin and another one in the next. Here, the weight of a row follows a
	 * straight line between the averages of the row in the bins. The line stops and a new one starts where a jump can be real: at a limit
	 * in a formula, at the ends of an observed range, and at every edge if there is evidence below a table that has a column for each
	 * bin. Without evidence it is the same as with {@link #below}.
	 * @param at rising and finite; for whole numbers, whole
	 * @return one number less than there are values; NaN if nothing is known inside a bin, see {@link #isKnownInside()}
	 */
	public double[] drawnBetween(double[] at) {
		double[] result = new double[Math.max(0, at.length - 1)];
		if (value != null || !knownInside) {
			for (int i = 0; i < result.length; i++) {
				result[i] = value == null ? Double.NaN : value >= at[i] && value < at[i + 1] ? 1 : 0;
			}
			return result;
		}
		int count = edges.length - 1;
		for (int from = 0, to; from < count; from = to) {
			to = from + 1;
			while (!jumps[to]) { // the last edge is an end of the range, and counts as one
				to++;
			}
			List<double[]> pieces = pieces(at, from, to);
			for (int r = 0; r < allRows.length && !pieces.isEmpty(); r++) {
				drawRow(allRows[r], r * count, from, to, pieces, result);
			}
		}
		return result;
	}

	/** @return low end, high end and index of each piece of the picture in these bins; no piece goes over an edge */
	private List<double[]> pieces(double[] at, int from, int to) {
		List<double[]> pieces = new ArrayList<double[]>();
		int k = from;
		for (int i = 0; i < at.length - 1; i++) {
			double low = Math.max(at[i], edges[from]);
			double end = Math.min(at[i + 1], edges[to]);
			while (low < end) {
				while (edges[k + 1] <= low) {
					k++;
				}
				double high = Math.min(end, edges[k + 1]);
				pieces.add(new double[] { low, high, i });
				low = high;
			}
		}
		return pieces;
	}

	/** Adds one row in the bins between two edges where the line stops. @param first where the row begins in {@link #joint} */
	private void drawRow(NumericDistribution row, int first, int from, int to, List<double[]> pieces, double[] result) {
		double[] x = new double[to - from]; // the points of the line
		double[] log = new double[to - from]; // the logarithm of the weight there: it can be too large for a double
		int points = 0;
		double most = Double.NEGATIVE_INFINITY;
		double rowBelief = 0;
		for (int k = from; k < to; k++) {
			rowBelief += joint[first + k];
		}
		for (int k = from; k < to && rowBelief > 0; k++) {
			double belief = joint[first + k];
			double all = row.probability(edges[k], edges[k + 1]);
			if (belief < LEAST_IN_TABLE && all * Math.min(1, rowBelief) < LEAST_IN_TABLE) {
				continue; // a float has few digits left here, or none: the weight would be wrong, and the line takes it into the next bin
			}
			double high = whole ? edges[k + 1] - 1 : edges[k + 1];
			x[points] = edges[k] == high ? high : row.meanBetween(edges[k], high);
			log[points] = Math.log(belief) - (all > LEAST_SAFE ? Math.log(all) : row.logProbability(edges[k], edges[k + 1]));
			most = Math.max(most, log[points++]);
		}
		if (points == 0) {
			return;
		}
		double[] weight = new double[points]; // the largest is 1
		for (int i = 0; i < points; i++) {
			weight[i] = Math.exp(log[i] - most);
		}
		boolean tiny = most > 600;
		double factor = tiny ? 0 : Math.exp(most);
		int i = 0;
		for (double[] piece : pieces) {
			double middle = (piece[0] + (whole ? piece[1] - 1 : piece[1])) / 2;
			while (i < points - 2 && x[i + 1] < middle) {
				i++;
			}
			double each = weight[i];
			if (points > 1 && x[i + 1] > x[i]) { // it goes on beyond the first and the last point
				each = Math.max(0, each + (weight[i + 1] - each) * (middle - x[i]) / (x[i + 1] - x[i]));
			}
			if (each > 0) {
				result[(int) piece[2]] += each * (tiny ? Math.exp(row.logProbability(piece[0], piece[1]) + most)
						: factor * row.probability(piece[0], piece[1]));
			}
		}
	}

	/** @return the average, or NaN if it isn't known: see {@link #isKnownInside()} */
	public double average() {
		if (value != null) {
			return value;
		}
		if (!knownInside) {
			return Double.NaN;
		}
		double sum = 0;
		for (int k = 0; k < rows.length; k++) {
			for (int i = 0; i < rows[k].length; i++) {
				double high = whole ? edges[k + 1] - 1 : edges[k + 1];
				sum += beliefs[k][i] * (edges[k] == high ? high : rows[k][i].meanBetween(edges[k], high));
			}
		}
		return sum;
	}

	/**
	 * @param share for example 0.9, for where 9 of 10 cases are; with 1, the ends are those of the first and last bin that is possible
	 * @return the lower and the upper end; the same probability is left out on each side. For whole numbers, the smallest ones with
	 *         at least that much probability up to them. Null if nothing is known inside a bin: see {@link #isKnownInside()}
	 */
	public End[] between(double share) {
		Families.checkProbability(share);
		if (value != null) {
			End end = new End(value, value, value, true, true);
			return new End[] { end, end };
		}
		if (!knownInside) {
			return null;
		}
		double[][] ends = new double[2][];
		for (int side = 0; side < 2; side++) {
			double p = side == 0 ? (1 - share) / 2 : (1 + share) / 2;
			ends[side] = new double[] { quantile(p), quantile(Math.max(0, p - NEAR)), quantile(Math.min(1, p + NEAR)) };
		}
		double most = whole ? 0 : (share == 0.9 ? ends[1][0] - ends[0][0] : quantile(0.95) - quantile(0.05)) / 100;
		End[] result = new End[2];
		for (int side = 0; side < 2; side++) {
			double[] each = ends[side];
			result[side] = new End(each[0], each[1], each[2], each[2] - each[1] <= most, precision.isExact());
		}
		return result;
	}

	/**
	 * @return whether the average and the chances are exact, or a formula used only the average of each bin of some number. For an end
	 *         of {@link #between}, ask {@link End#isExact()}
	 */
	public AnswerPrecision getPrecision() {
		return precision;
	}

	/**
	 * One end of where most values are. A probability in the tables isn't more precise than a float. Usually that changes nothing. But
	 * where hardly any value is probable, such as between two separate groups, a tiny difference moves the end very far. Then the end
	 * isn't firm. More bins don't help.
	 */
	public static final class End {
		private final double value;
		private final double lowest;
		private final double highest;
		private final boolean firm;
		private final boolean exact;

		private End(double value, double lowest, double highest, boolean firm, boolean exact) {
			this.value = value;
			this.lowest = lowest;
			this.highest = highest;
			this.firm = firm;
			this.exact = exact;
		}

		public double getValue() {
			return value;
		}

		/** @return where the end is if a millionth less probability is below it */
		public double getLowest() {
			return lowest;
		}

		/** @return where the end is if a millionth more probability is below it */
		public double getHighest() {
			return highest;
		}

		/**
		 * @return whether {@link #getLowest()} and {@link #getHighest()} differ by at most 1 % of the distance between the two ends of
		 *         <i>9 of 10</i>, whatever share was asked for; for whole numbers, whether they are the same
		 */
		public boolean isFirm() {
			return firm;
		}

		/** @return whether the end is firm and the answer is exact, see {@link NumericSummary#getPrecision()} */
		public boolean isExact() {
			return firm && exact;
		}
	}

	private double quantile(double p) {
		int first = 0;
		while (rows[first].length == 0) {
			first++;
		}
		int k = rows.length - 1;
		while (k > first && (rows[k].length == 0 || below[k] >= p)) {
			k--;
		}
		// for whole numbers, the smallest n with below(n + 1) >= p; low + 1 and high are such an n + 1
		double low = edges[k];
		double high = edges[k + 1];
		// a bin without an end: go twice as far each time
		for (double step = 1; Double.isInfinite(low); step *= 2) {
			double next = (Double.isInfinite(high) ? 0 : high) - step;
			if (Double.isInfinite(next) || below(next) < p) {
				low = Math.max(next, -Double.MAX_VALUE);
			}
		}
		for (double step = 1; Double.isInfinite(high); step *= 2) {
			double next = low + step;
			if (Double.isInfinite(next) || below(next) >= p) {
				high = Math.min(next, Double.MAX_VALUE);
			}
		}
		if (!whole) {
			return realQuantile(p, low, high);
		}
		while (high - low > 1) {
			double middle = Math.floor(low + (high - low) / 2);
			if (below(middle) >= p) {
				high = middle;
			} else {
				low = middle;
			}
		}
		return high - 1;
	}

	/**
	 * Brent's method: it needs about a third of the calls of {@link #below} that halving would. It stops when the end is known to 10
	 * digits, whatever the unit, or next to 0, when the probability below it is right to 13 decimals.
	 */
	private double realQuantile(double p, double low, double high) {
		double atLow = below(low) - p;
		double atHigh = below(high) - p;
		if (atLow >= 0 || atHigh <= 0) {
			return atLow >= 0 ? low : high;
		}
		return new BrentSolver(1e-10, Double.MIN_NORMAL, 1e-13).solve(5000, x -> below(x) - p, low, high);
	}

	/**
	 * A child's formula sees only the average of each bin. If evidence below a number falls in a wide bin, the answers can be far
	 * off, and more bins there make them closer.
	 * @return the ends of the bin that holds more than half of the belief, while a child with evidence on it or below it uses this
	 *         number's value; for whole numbers, the second end isn't in the bin. Null if there is no such bin. A comparison with
	 *         a constant doesn't use the value, because the constant is an edge
	 */
	public double[] getWideStep() {
		return wideStep == null ? null : wideStep.clone();
	}
}
