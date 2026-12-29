package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;

/**
 * Tells whether the columns of a table are distributions (#4250). Compiling, the window's table editor and the actions all ask
 * here, so that they refuse the same tables.
 * <p>
 * Numbers that were rounded, such as 0.333 three times, are fine: compiling divides such a column by its sum. Any other column
 * that doesn't add up to 1 is refused, because it is more likely a typing mistake than rounding.
 */
public final class TableCheck {

	/** how far a column may be from 1 for each of its states: a number with three decimals is rounded by no more than this */
	private static final double ROUNDING_PER_STATE = 0.0005;
	/** how far a column may be from 1, however many states it has */
	private static final double MOST_ROUNDING = 0.01;
	/** the sum of numbers that are stored as float is itself a little off, so that a column at the limit still passes */
	private static final double FLOAT_NOISE = 1e-6;
	/** a number that is less than this below 0 is a 0 with float noise (#844) */
	private static final float NEGATIVE_NOISE = 1e-6f;

	/** What is wrong with a column. */
	public enum Kind {
		/** its numbers are probabilities, but they don't add up to 1 */
		SUM,
		/** it has only zeros */
		ZEROS,
		/** one of its numbers is negative */
		NEGATIVE,
		/** one of its cells has no finite number */
		NOT_A_NUMBER;

		/** @return whether dividing the column by its sum, or giving each state the same probability, makes a distribution of it */
		public boolean canBeScaled() {
			return this == SUM || this == ZEROS;
		}
	}

	/** A column that isn't a distribution. */
	public static final class Column {
		private final Node node;
		private final PotentialTable table;
		private final int index;
		private final Kind kind;
		private final double sum;

		private Column(Node node, PotentialTable table, int index, Kind kind, double sum) {
			this.node = node;
			this.table = table;
			this.index = index;
			this.kind = kind;
			this.sum = sum;
		}

		/** @return the node whose table it is in */
		public Node getNode() {
			return node;
		}

		/** @return its number in the table, from 0 */
		public int getIndex() {
			return index;
		}

		public Kind getKind() {
			return kind;
		}

		/** @return what its numbers add up to */
		public double getSum() {
			return sum;
		}

		/**
		 * Divides the numbers of this column by their sum, or gives each state the same probability if they are zeros.
		 * @throws IllegalStateException if one of them isn't a probability: only the user knows the right number
		 */
		public void makeAddUpTo1() {
			if (!kind.canBeScaled()) {
				throw new IllegalStateException(kind.toString());
			}
			int states = node.getStatesSize();
			for (int i = index * states; i < (index + 1) * states; i++) {
				table.setValue(i, kind == Kind.ZEROS ? 1f / states : (float) (table.getValue(i) / sum));
			}
		}

		/** @return the state of each parent in this column, such as "Rain = yes, Sprinkler = no"; empty if the node has no parents */
		public String getParentStates() {
			StringBuilder ret = new StringBuilder();
			int rest = index;
			for (int i = 1; i < table.getVariablesSize(); i++) { // the states of the first parent change fastest
				Node parent = (Node) table.getVariableAt(i);
				int states = parent.getStatesSize();
				ret.append(i == 1 ? "" : ", ").append(nameOf(parent)).append(" = ").append(parent.getStateAt(rest % states));
				rest /= states;
			}
			return ret.toString();
		}
	}

	private TableCheck() {
	}

	/** @return the name of a node on the canvas: its label, or its short name when it has none */
	static String nameOf(Node node) {
		String label = node.getLabel();
		return label == null || label.trim().isEmpty() ? node.getName() : label;
	}

	/** @return whether a column of this many states adds up to 1, but for rounding */
	public static boolean addsUpTo1(double sum, int states) {
		return Math.abs(sum - 1) <= Math.min(states * ROUNDING_PER_STATE, MOST_ROUNDING) + FLOAT_NOISE;
	}

	/** @return whether the number can stand in a distribution: it is finite, and not negative but for float noise */
	public static boolean isProbability(float value) {
		return value >= -NEGATIVE_NOISE && value <= Float.MAX_VALUE; // false for NaN
	}

	/**
	 * @param column the numbers of one column
	 * @return what is wrong with it, or null if it is a distribution
	 */
	public static Kind kindOf(float... column) {
		double sum = 0;
		boolean negative = false;
		boolean zeros = true;
		for (float value : column) {
			if (Float.isNaN(value) || Float.isInfinite(value)) {
				return Kind.NOT_A_NUMBER;
			}
			negative |= !isProbability(value);
			zeros &= Math.abs(value) <= NEGATIVE_NOISE;
			sum += value;
		}
		return negative ? Kind.NEGATIVE : addsUpTo1(sum, column.length) ? null : zeros ? Kind.ZEROS : Kind.SUM;
	}

	/** @return the columns of this table that aren't distributions, in their order; empty if all of them are */
	public static List<Column> wrongColumnsOf(PotentialTable table) {
		return columnsOf(table);
	}

	/** @return the columns of this table that aren't distributions, in their order */
	static List<Column> columnsOf(PotentialTable table) {
		if (table instanceof ProbabilisticTableProxy && !((ProbabilisticTableProxy) table).isInitialized()
				|| table.getVariablesSize() == 0) {
			return Collections.emptyList(); // nobody has filled it yet
		}
		Node node = (Node) table.getVariableAt(0);
		int states = node.getStatesSize();
		int size = table.tableSize();
		List<Column> ret = Collections.emptyList();
		if (states == 0) {
			return ret;
		}
		for (int start = 0; start + states <= size; start += states) {
			double sum = 0;
			boolean good = true;
			for (int i = 0; i < states; i++) {
				float value = table.getValue(start + i);
				good &= value >= -NEGATIVE_NOISE; // false for NaN
				sum += value;
			}
			if (good && addsUpTo1(sum, states)) {
				continue; // almost always, so it is quick
			}
			float[] column = new float[states];
			for (int i = 0; i < states; i++) {
				column[i] = table.getValue(start + i);
			}
			Kind kind = kindOf(column);
			if (kind != null) {
				if (ret.isEmpty()) {
					ret = new ArrayList<Column>();
				}
				ret.add(new Column(node, table, start / states, kind, sum));
			}
		}
		return ret;
	}

	/**
	 * Refuses the tables of this network if a column isn't a distribution. It changes nothing.
	 * @throws TablesRefusedException it names the first such column, and has them all
	 */
	public static void check(Graph net) throws TablesRefusedException {
		List<Column> refused = new ArrayList<Column>();
		for (PotentialTable table : tablesOf(net)) {
			refused.addAll(columnsOf(table));
		}
		if (!refused.isEmpty()) {
			throw new TablesRefusedException(refused);
		}
	}

	/**
	 * {@link #check Checks} the tables of this network, and then divides each column by its sum, which takes rounding away. A refused
	 * network keeps every number.
	 */
	static void prepare(Graph net) throws TablesRefusedException {
		check(net);
		NormalizeTableFunction scale = new NormalizeTableFunction(true);
		for (PotentialTable table : tablesOf(net)) {
			scale.applyFunction(table);
		}
	}

	/**
	 * Without the nodes that an algorithm added for likelihood evidence: they aren't the user's, and they have a ratio such as 3 : 1
	 * as 3 and -2.
	 */
	private static List<PotentialTable> tablesOf(Graph net) {
		List<PotentialTable> ret = new ArrayList<PotentialTable>();
		for (Node node : net.getNodes()) {
			if (node instanceof ProbabilisticNode && ((ProbabilisticNode) node).getProbabilityFunction() != null
					&& !(net instanceof SingleEntityNetwork && ((SingleEntityNetwork) net).isEvidenceNode(node))) {
				ret.add(((ProbabilisticNode) node).getProbabilityFunction());
			}
		}
		return ret;
	}
}
