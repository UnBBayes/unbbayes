package unbbayes.prs.bn;

import java.util.Collections;
import java.util.List;

/**
 * The answer of {@link PosteriorBounds}: for every state of the query node, a lower and an upper
 * posterior, and whether the interval is {@link Method#EXACT exact} or only an
 * {@link Method#OUTER outer} bound (issue #2587, design: {@code docs/design/interval-answers.md}).
 * <p>
 * Numbers are reported to about 1e-6: the tables are {@code float}, so a vertex row set into a
 * table is rounded to float, and "exact" means exact for the rows as rounded. Instances are
 * immutable.
 */
public final class BoundsResult {

	/** How the interval was computed. */
	public enum Method {
		/** Every vertex combination of the ranged rows was tried: the interval is the true range. */
		EXACT,
		/** The interval contains the true range, and may be wider (too many vertex combinations). */
		OUTER
	}

	private final ProbabilisticNode query;
	private final double[] lower;
	private final double[] upper;
	private final Method method;
	private final long vertexCombinations;
	private final List<RowRanges.RangedRow> usedRows;
	private final List<RowRanges.RangedRow> droppedRows;

	BoundsResult(ProbabilisticNode query, double[] lower, double[] upper, Method method, long vertexCombinations,
			List<RowRanges.RangedRow> usedRows, List<RowRanges.RangedRow> droppedRows) {
		this.query = query;
		this.lower = lower.clone();
		this.upper = upper.clone();
		this.method = method;
		this.vertexCombinations = vertexCombinations;
		this.usedRows = Collections.unmodifiableList(usedRows);
		this.droppedRows = Collections.unmodifiableList(droppedRows);
	}

	/** @return the node whose states the bounds are for */
	public ProbabilisticNode getQuery() {
		return query;
	}

	/** @return the lower posterior of a state, given the evidence */
	public double getLower(int state) {
		return lower[state];
	}

	/** @return the upper posterior of a state, given the evidence */
	public double getUpper(int state) {
		return upper[state];
	}

	/** @return how the interval was computed */
	public Method getMethod() {
		return method;
	}

	/**
	 * @return the number of vertex combinations of the ranged rows that matter (the product of
	 *         the vertex counts); 1 when no ranged row matters. For {@link Method#OUTER} it is the
	 *         number that was too large to try.
	 */
	public long getVertexCombinations() {
		return vertexCombinations;
	}

	/** @return the ranged rows the answer depends on (what the bounds used) */
	public List<RowRanges.RangedRow> getUsedRows() {
		return usedRows;
	}

	/**
	 * @return the ranged rows left out because their table cannot change the answer (barren, or
	 *         cut off from the query by the evidence); they were treated as irrelevant, not as points
	 */
	public List<RowRanges.RangedRow> getDroppedRows() {
		return droppedRows;
	}

	@Override
	public String toString() {
		StringBuilder sb = new StringBuilder(method + " " + query.getName() + " {");
		for (int i = 0; i < lower.length; i++) {
			sb.append(i == 0 ? "" : ", ").append(query.getStateAt(i)).append(": [").append(lower[i]).append(", ")
					.append(upper[i]).append(']');
		}
		return sb.append("} combinations=").append(vertexCombinations).toString();
	}
}
