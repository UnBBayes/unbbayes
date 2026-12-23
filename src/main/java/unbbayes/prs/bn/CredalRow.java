package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.List;

/**
 * One table row that carries a range: the local credal set the range stands for (issue #2587,
 * design: {@code docs/design/interval-answers.md}, "Semantics"), its vertices, and the smallest and
 * largest value each entry takes over it.
 * <ul>
 * <li><b>Per-state ranges</b>: {@code {p : low_i <= p_i <= high_i, sum p = 1}}, after tightening
 * each end to what the sum allows. Empty if some tightened low exceeds its high.</li>
 * <li><b>A first-state range</b>: {@code p_1 in [low, high]}, the other states sharing the rest in
 * the ratios of the row's own numbers (equally if those are all 0): a segment with two vertices.</li>
 * </ul>
 */
final class CredalRow {

	/** Two vertices that differ by less than this in every coordinate are one vertex. */
	private static final double SAME_VERTEX = 1e-12;
	/** A tightened low may exceed its high by this much (rounding) before the set counts as empty. */
	private static final double EMPTY_TOLERANCE = 1e-12;

	private final List<double[]> vertices;
	private final double[] entryLow;
	private final double[] entryHigh;

	/**
	 * @param point the row's own numbers (used by a first-state range for the ratios)
	 * @param range the row's range
	 * @param where how to name the row in a refusal, e.g. {@code "D row 0"}
	 * @throws BoundsRefusedException if the set is empty
	 */
	CredalRow(double[] point, RowRanges.Range range, String where) {
		int k = point.length;
		vertices = new ArrayList<double[]>();
		if (range.firstStateOnly) {
			double rest = 0;
			for (int i = 1; i < k; i++) {
				rest += point[i];
			}
			for (double p1 : new double[] { range.low[0], range.high[0] }) {
				double[] v = new double[k];
				v[0] = p1;
				for (int i = 1; i < k; i++) {
					v[i] = rest > 0 ? (1 - p1) * point[i] / rest : (1 - p1) / (k - 1);
				}
				addVertex(v);
			}
		} else {
			double sumLow = 0;
			double sumHigh = 0;
			for (int i = 0; i < k; i++) {
				sumLow += range.low[i];
				sumHigh += range.high[i];
			}
			double[] lo = new double[k];
			double[] hi = new double[k];
			for (int i = 0; i < k; i++) {
				// each end is tightened to what the others allow: the row must sum to 1
				lo[i] = Math.max(range.low[i], 1 - (sumHigh - range.high[i]));
				hi[i] = Math.min(range.high[i], 1 - (sumLow - range.low[i]));
				if (lo[i] > hi[i] + EMPTY_TOLERANCE) {
					throw new BoundsRefusedException(BoundsRefusedException.Reason.EMPTY_RANGE_SET,
							"the ranges of " + where + " cannot sum to 1 (state " + i + ": " + lo[i] + " > " + hi[i]
									+ "); fix the ranges of that row");
				}
			}
			// a vertex has every coordinate but one at a bound; the free one takes what is left
			for (int free = 0; free < k; free++) {
				int others = k - 1;
				for (int bits = 0; bits < (1 << others); bits++) {
					double[] v = new double[k];
					double sum = 0;
					int b = 0;
					for (int i = 0; i < k; i++) {
						if (i == free) {
							continue;
						}
						v[i] = ((bits >> b) & 1) == 1 ? hi[i] : lo[i];
						sum += v[i];
						b++;
					}
					v[free] = 1 - sum;
					if (v[free] >= lo[free] - EMPTY_TOLERANCE && v[free] <= hi[free] + EMPTY_TOLERANCE) {
						addVertex(v);
					}
				}
			}
			if (vertices.isEmpty()) {
				throw new BoundsRefusedException(BoundsRefusedException.Reason.EMPTY_RANGE_SET,
						"the ranges of " + where + " cannot sum to 1; fix the ranges of that row");
			}
		}
		entryLow = new double[k];
		entryHigh = new double[k];
		for (int i = 0; i < k; i++) {
			double mn = Double.POSITIVE_INFINITY;
			double mx = Double.NEGATIVE_INFINITY;
			for (double[] v : vertices) {
				mn = Math.min(mn, v[i]);
				mx = Math.max(mx, v[i]);
			}
			entryLow[i] = mn;
			entryHigh[i] = mx;
		}
	}

	private void addVertex(double[] v) {
		for (double[] w : vertices) {
			boolean same = true;
			for (int i = 0; i < v.length && same; i++) {
				same = Math.abs(v[i] - w[i]) <= SAME_VERTEX;
			}
			if (same) {
				return;
			}
		}
		vertices.add(v);
	}

	/** @return the number of distinct vertices */
	int vertexCount() {
		return vertices.size();
	}

	/** @return the i-th vertex (do not modify) */
	double[] vertex(int i) {
		return vertices.get(i);
	}

	/** @return the smallest value of each entry over the set (the "low end" row; it need not sum to 1) */
	double[] entryLow() {
		return entryLow;
	}

	/** @return the largest value of each entry over the set (the "high end" row) */
	double[] entryHigh() {
		return entryHigh;
	}
}
