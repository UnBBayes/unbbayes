package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.Node;

/**
 * The ranges that make some rows of some chance nodes' tables <em>credal sets</em> (issue #2587,
 * design: {@code docs/design/interval-answers.md}). This is a plain value: it knows nothing about
 * provenance, sources or files. The action layer builds it from a table's provenance; any other
 * caller may build it by hand.
 * <p>
 * <b>Rows.</b> A row is one configuration of a node's parents, numbered the way the node's
 * {@link PotentialTable} stores them: the row of a cell is {@code cellIndex / statesOfTheNode}
 * (the node is the table's first variable and varies fastest; the first parent after it varies
 * fastest from row to row). {@link #rowOf(ProbabilisticNode, int...)} turns parent states into a
 * row number so that a caller does not have to repeat that arithmetic.
 * <p>
 * <b>Two forms of range</b>, as in a table's provenance:
 * <ul>
 * <li>{@link Builder#firstState one {@code [low, high]}} for the probability of the node's
 * <em>first</em> state; the other states share what is left in the ratios of the table's own
 * row (equally if those are all 0). For a two-state node that is the whole row.</li>
 * <li>{@link Builder#perState one pair per state}: every state's probability lies in its own
 * interval, and the row sums to 1.</li>
 * </ul>
 * A row that has no entry here is a point: the table's own numbers.
 * <p>
 * Instances are immutable.
 */
public final class RowRanges {

	/** A row of a node, as a key for the used and dropped lists. */
	public static final class RangedRow {
		private final ProbabilisticNode node;
		private final int row;

		RangedRow(ProbabilisticNode node, int row) {
			this.node = node;
			this.row = row;
		}

		/** @return the node whose table holds the row */
		public ProbabilisticNode getNode() {
			return node;
		}

		/** @return the row number, as {@link RowRanges#rowOf} counts it */
		public int getRow() {
			return row;
		}

		@Override
		public boolean equals(Object o) {
			return o instanceof RangedRow && ((RangedRow) o).node == node && ((RangedRow) o).row == row;
		}

		@Override
		public int hashCode() {
			return System.identityHashCode(node) * 31 + row;
		}

		@Override
		public String toString() {
			return node.getName() + " row " + row;
		}
	}

	/** One row's range: {@code low[i]..high[i]} for state i, or only index 0 for a first-state range. */
	static final class Range {
		final boolean firstStateOnly;
		final double[] low;
		final double[] high;

		Range(boolean firstStateOnly, double[] low, double[] high) {
			this.firstStateOnly = firstStateOnly;
			this.low = low;
			this.high = high;
		}
	}

	private final Map<ProbabilisticNode, Map<Integer, Range>> ranges;

	private RowRanges(Map<ProbabilisticNode, Map<Integer, Range>> ranges) {
		this.ranges = ranges;
	}

	/** @return an empty set of ranges: every row is a point */
	public static RowRanges none() {
		return new RowRanges(new LinkedHashMap<ProbabilisticNode, Map<Integer, Range>>());
	}

	/** @return a builder */
	public static Builder builder() {
		return new Builder();
	}

	/**
	 * The row of a node's table that a parent configuration lives in.
	 *
	 * @param node         a chance node with its table
	 * @param parentStates one state index per parent, in the order of the table's variables after
	 *                     the node itself ({@code node.getProbabilityFunction().getVariableAt(1..)})
	 * @return the row number
	 * @throws IllegalArgumentException if the count or a state is wrong
	 */
	public static int rowOf(ProbabilisticNode node, int... parentStates) {
		PotentialTable t = node.getProbabilityFunction();
		if (parentStates.length != t.variableCount() - 1) {
			throw new IllegalArgumentException(node.getName() + " has " + (t.variableCount() - 1)
					+ " parents, not " + parentStates.length);
		}
		int row = 0;
		int factor = 1;
		for (int i = 0; i < parentStates.length; i++) {
			int size = ((Node) t.getVariableAt(i + 1)).getStatesSize();
			if (parentStates[i] < 0 || parentStates[i] >= size) {
				throw new IllegalArgumentException("state " + parentStates[i] + " is outside the "
						+ size + " states of " + t.getVariableAt(i + 1).getName());
			}
			row += parentStates[i] * factor;
			factor *= size;
		}
		return row;
	}

	/** @return the number of rows that have a range */
	public int size() {
		int n = 0;
		for (Map<Integer, Range> m : ranges.values()) {
			n += m.size();
		}
		return n;
	}

	/** @return true if no row has a range */
	public boolean isEmpty() {
		return size() == 0;
	}

	/** @return every row that has a range, nodes in insertion order, rows ascending */
	public List<RangedRow> rows() {
		List<RangedRow> out = new ArrayList<RangedRow>();
		for (Map.Entry<ProbabilisticNode, Map<Integer, Range>> e : ranges.entrySet()) {
			List<Integer> rows = new ArrayList<Integer>(e.getValue().keySet());
			Collections.sort(rows);
			for (Integer r : rows) {
				out.add(new RangedRow(e.getKey(), r));
			}
		}
		return out;
	}

	/** @return the range of a row, or null if the row is a point */
	Range get(ProbabilisticNode node, int row) {
		Map<Integer, Range> m = ranges.get(node);
		return m == null ? null : m.get(row);
	}

	/** Collects ranges, then {@link #build()}s an immutable {@link RowRanges}. */
	public static final class Builder {
		private final Map<ProbabilisticNode, Map<Integer, Range>> ranges = new LinkedHashMap<ProbabilisticNode, Map<Integer, Range>>();

		private Builder() {
		}

		/**
		 * The probability of the node's first state lies in {@code [low, high]} in this row.
		 *
		 * @param node a chance node of at least two states
		 * @param row  the row, see {@link RowRanges#rowOf}
		 */
		public Builder firstState(ProbabilisticNode node, int row, double low, double high) {
			check(node, row, 1);
			checkInterval(node, row, low, high);
			put(node, row, new Range(true, new double[] { low }, new double[] { high }));
			return this;
		}

		/**
		 * Every state's probability lies in its own interval in this row.
		 *
		 * @param node a chance node
		 * @param row  the row, see {@link RowRanges#rowOf}
		 * @param low  one lower end per state
		 * @param high one upper end per state
		 */
		public Builder perState(ProbabilisticNode node, int row, double[] low, double[] high) {
			check(node, row, node.getStatesSize());
			if (low.length != node.getStatesSize() || high.length != node.getStatesSize()) {
				throw new IllegalArgumentException(node.getName() + " has " + node.getStatesSize()
						+ " states: give one interval per state");
			}
			for (int i = 0; i < low.length; i++) {
				checkInterval(node, row, low[i], high[i]);
			}
			put(node, row, new Range(false, low.clone(), high.clone()));
			return this;
		}

		/** @return the immutable ranges */
		public RowRanges build() {
			Map<ProbabilisticNode, Map<Integer, Range>> copy = new LinkedHashMap<ProbabilisticNode, Map<Integer, Range>>();
			for (Map.Entry<ProbabilisticNode, Map<Integer, Range>> e : ranges.entrySet()) {
				copy.put(e.getKey(), new LinkedHashMap<Integer, Range>(e.getValue()));
			}
			return new RowRanges(copy);
		}

		private void put(ProbabilisticNode node, int row, Range r) {
			Map<Integer, Range> m = ranges.get(node);
			if (m == null) {
				m = new LinkedHashMap<Integer, Range>();
				ranges.put(node, m);
			}
			m.put(row, r);
		}

		private static void check(ProbabilisticNode node, int row, int needed) {
			if (node == null) {
				throw new IllegalArgumentException("a range needs a node");
			}
			PotentialTable t = node.getProbabilityFunction();
			if (t == null || t.variableCount() == 0 || t.getVariableAt(0) != node) {
				throw new IllegalArgumentException(node.getName() + " has no table in the expected form");
			}
			if (node.getStatesSize() < 2) {
				throw new IllegalArgumentException(node.getName() + " has fewer than two states");
			}
			int rows = t.tableSize() / node.getStatesSize();
			if (row < 0 || row >= rows) {
				throw new IllegalArgumentException(node.getName() + " has " + rows + " rows, not row " + row);
			}
		}

		private static void checkInterval(ProbabilisticNode node, int row, double low, double high) {
			if (!(low >= 0) || !(high <= 1) || !(low <= high)) {
				throw new IllegalArgumentException("the range [" + low + ", " + high + "] of " + node.getName()
						+ " row " + row + " is not an interval inside [0, 1]");
			}
		}
	}
}
