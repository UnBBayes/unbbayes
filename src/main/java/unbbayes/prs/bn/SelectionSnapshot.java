package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.id.UtilityNode;

/**
 * What copy and cut put on the clipboard: the selected nodes, plus a frozen copy of each
 * node's parents (in table order) and table values, taken <em>before</em> anything changes.
 * <p>
 * Why a snapshot: the clipboard used to hold the live nodes. Cut deletes them right after
 * copying, and deleting a node removes its arcs and shrinks its table, so a later paste saw
 * nodes without parents and a table that no longer matched (issue #9). Copy had the same
 * problem whenever the network was edited between copy and paste.
 * <p>
 * Node attributes that deletion does not touch (name, description, states, position) are
 * still read from the original {@link Node} objects when pasting.
 * <p>
 * The table helpers ({@link #marginalizeOut}, {@link #parentWeights}) are pure functions on
 * arrays, so the paste logic that uses them can be tested without a GUI.
 */
public final class SelectionSnapshot {

	/** One copied node: the node itself, its parents in table order and its table values. */
	public static final class Entry {
		private final Node node;
		private final List<Node> parents;
		private final int[] tableSizes;
		private final float[] tableValues;
		private final NumericPart numericPart;
		private final List<String> states;
		private final List<String> parentNames = new ArrayList<String>();
		private final List<List<String>> parentStates = new ArrayList<List<String>>();
		private final List<NumericPart> parentParts = new ArrayList<NumericPart>();
		private final List<float[]> parentWeights = new ArrayList<float[]>();

		Entry(Node node, List<Node> parents, int[] tableSizes, float[] tableValues) {
			this.node = node;
			this.parents = Collections.unmodifiableList(parents);
			this.tableSizes = tableSizes;
			this.tableValues = tableValues;
			this.numericPart = partOf(node);
			this.states = statesOf(node);
			for (Node parent : parents) {
				parentNames.add(parent.getName());
				parentStates.add(statesOf(parent));
				parentParts.add(partOf(parent));
				parentWeights.add(SelectionSnapshot.parentWeights(parent));
			}
		}

		private static NumericPart partOf(Node node) {
			return node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getNumericPart() : null;
		}

		private static List<String> statesOf(Node node) {
			List<String> states = new ArrayList<String>();
			for (int i = 0; i < node.getStatesSize(); i++) {
				states.add(node.getStateAt(i));
			}
			return states;
		}

		/** The copied node (read its name, states and position from here). */
		public Node getNode() {
			return node;
		}

		/** The node's parents when it was copied, in the order its table lists them. */
		public List<Node> getParents() {
			return parents;
		}

		/**
		 * What the node's table was calculated from when it was copied, or null for an ordinary node (issue #3483). It uses the names
		 * from then: {@link #getParentNames()}, {@link #getParentStates()} and {@link #getStates()}.
		 */
		public NumericPart getNumericPart() {
			return numericPart;
		}

		/** The names of the node's states when it was copied. */
		public List<String> getStates() {
			return Collections.unmodifiableList(states);
		}

		/** The name of each parent when the node was copied, in {@link #getParents()} order. */
		public List<String> getParentNames() {
			return Collections.unmodifiableList(parentNames);
		}

		/** The names of each parent's states when the node was copied, in {@link #getParents()} order. */
		public List<List<String>> getParentStates() {
			return Collections.unmodifiableList(parentStates);
		}

		/** What each parent's table was calculated from when the node was copied, in {@link #getParents()} order; null for an ordinary one. */
		public List<NumericPart> getParentParts() {
			return Collections.unmodifiableList(parentParts);
		}

		/**
		 * Whether the numbers of the copied table still mean the same for this parent: it has the states from when the node was copied,
		 * and if it is a number, also the same bins.
		 * @param i index into {@link #getParents()}
		 */
		public boolean isParentAsCopied(int i) {
			NumericPart then = parentParts.get(i);
			NumericPart now = partOf(parents.get(i));
			return statesOf(parents.get(i)).equals(parentStates.get(i))
					&& (then == null || now == null || then.getEdges() == null || then.getEdges().hasSameBins(now.getEdges()));
		}

		/**
		 * The weights to average the copied table over a parent that the copy isn't linked to: how probable its states are now, or were
		 * when the node was copied if it has other states since.
		 * @param i index into {@link #getParents()}
		 */
		public float[] getParentWeights(int i) {
			return isParentAsCopied(i) ? SelectionSnapshot.parentWeights(parents.get(i)) : parentWeights.get(i).clone();
		}

		/**
		 * Number of states of each table variable when copied: index 0 is the node itself,
		 * then one per parent, in {@link #getParents()} order. Null if the node had no table.
		 */
		public int[] getTableSizes() {
			return tableSizes == null ? null : tableSizes.clone();
		}

		/**
		 * A copy of the node's table values (first variable varies fastest, as in
		 * {@link PotentialTable}). Null if the node had no table we could copy.
		 */
		public float[] getTableValues() {
			return tableValues == null ? null : tableValues.clone();
		}
	}

	private final Graph source;
	private final List<Entry> entries;
	private final String learnedFromFile;

	private SelectionSnapshot(Graph source, List<Entry> entries) {
		this.source = source;
		this.entries = Collections.unmodifiableList(entries);
		this.learnedFromFile = LearnedFromFile.textOf(source);
	}

	/**
	 * Freezes {@code nodes} as they are now. Call it before deleting anything.
	 *
	 * @param source the network the nodes belong to; paste compares it with the target
	 *               network to decide whether links to outside parents can be kept
	 * @param nodes  the selected nodes, in selection order; nulls are skipped
	 */
	public static SelectionSnapshot capture(Graph source, List<? extends Node> nodes) {
		List<Entry> entries = new ArrayList<Entry>();
		if (nodes != null) {
			for (Node node : nodes) {
				if (node != null) {
					entries.add(captureNode(node));
				}
			}
		}
		return new SelectionSnapshot(source, entries);
	}

	private static Entry captureNode(Node node) {
		PotentialTable table = tableOf(node);
		if (table == null) {
			// no usable table: keep parents in the order the arcs were added
			List<Node> parents = new ArrayList<Node>(node.getParents());
			return new Entry(node, parents, null, null);
		}
		// table variable 0 is the node itself; the others are its parents, in the order
		// the values are laid out, which is the order arcs must be re-added in on paste
		List<Node> parents = new ArrayList<Node>();
		int[] sizes = new int[table.variableCount()];
		sizes[0] = node.getStatesSize();
		for (int i = 1; i < table.variableCount(); i++) {
			INode variable = table.getVariableAt(i);
			parents.add((Node) variable);
			sizes[i] = variable.getStatesSize();
		}
		float[] values = new float[table.tableSize()];
		for (int i = 0; i < values.length; i++) {
			values[i] = table.getValue(i);
		}
		return new Entry(node, parents, sizes, values);
	}

	/**
	 * The node's table if we know how to copy it: a {@link PotentialTable} whose first
	 * variable is the node and whose other variables are all {@link Node}s. Null otherwise.
	 */
	static PotentialTable tableOf(Node node) {
		if (!(node instanceof IRandomVariable)) {
			return null;
		}
		IProbabilityFunction function = ((IRandomVariable) node).getProbabilityFunction();
		if (!(function instanceof PotentialTable)) {
			return null;
		}
		PotentialTable table = (PotentialTable) function;
		if (table.variableCount() == 0 || table.getVariableAt(0) != node) {
			return null;
		}
		for (int i = 1; i < table.variableCount(); i++) {
			if (!(table.getVariableAt(i) instanceof Node)) {
				return null;
			}
		}
		return table;
	}

	/** The network the nodes were copied from; may be null if unknown. */
	public Graph getSource() {
		return source;
	}

	/** The note of the network the nodes come from ({@link LearnedFromFile#textOf}), when they were copied; null for none (issue #3408). */
	public String getLearnedFromFile() {
		return learnedFromFile;
	}

	/** The copied nodes, in selection order. */
	public List<Entry> getEntries() {
		return entries;
	}

	/** True if nothing was copied. */
	public boolean isEmpty() {
		return entries.isEmpty();
	}

	/**
	 * Removes one variable from a table by taking the weighted average over its states:
	 * {@code out[c] = sum_s weights[s] * values[c with variable = s]}.
	 * <p>
	 * For a conditional table P(X | A, B) and weights P(B), the result is
	 * P(X | A) = sum_b P(X | A, b) P(b), which is exact when B is independent of A, and a
	 * reasonable starting point otherwise. Columns stay normalised when the weights sum to 1.
	 *
	 * @param sizes    number of states of each variable; the first varies fastest
	 * @param values   the table, {@code product(sizes)} long
	 * @param variable index into {@code sizes} of the variable to remove (not 0 if 0 is the
	 *                 table's owner, but the arithmetic works for any index)
	 * @param weights  one weight per state of the removed variable
	 * @return the smaller table; {@code sizes} without {@code variable} describes its layout
	 * @throws IllegalArgumentException if the lengths do not match
	 */
	public static float[] marginalizeOut(int[] sizes, float[] values, int variable, float[] weights) {
		int total = 1;
		for (int size : sizes) {
			total *= size;
		}
		if (values.length != total) {
			throw new IllegalArgumentException("table has " + values.length + " values, expected " + total);
		}
		if (variable < 0 || variable >= sizes.length || weights.length != sizes[variable]) {
			throw new IllegalArgumentException("bad variable or weights for variable " + variable);
		}
		// stride: how far apart two consecutive states of the removed variable are
		int stride = 1;
		for (int i = 0; i < variable; i++) {
			stride *= sizes[i];
		}
		int states = sizes[variable];
		float[] out = new float[total / states];
		for (int i = 0; i < values.length; i++) {
			int state = (i / stride) % states;
			// index in the smaller table: drop this variable's digit from i
			int low = i % stride;
			int high = i / (stride * states);
			out[high * stride + low] += weights[state] * values[i];
		}
		return out;
	}

	/** {@code sizes} without the entry at {@code index}. */
	public static int[] without(int[] sizes, int index) {
		int[] out = new int[sizes.length - 1];
		for (int i = 0, j = 0; i < sizes.length; i++) {
			if (i != index) {
				out[j++] = sizes[i];
			}
		}
		return out;
	}

	/**
	 * Weights to average a child's table over a missing parent: the parent's marginal if it
	 * has a valid one (the network was compiled), otherwise uniform.
	 * <p>
	 * For a utility node the result is an expected utility over the parent instead.
	 *
	 * @param parent the parent that will not be linked to the pasted child
	 */
	public static float[] parentWeights(Node parent) {
		int n = parent.getStatesSize();
		if (parent instanceof TreeVariable && !(parent instanceof UtilityNode)) {
			float[] marginal = new float[n];
			double sum = 0;
			boolean valid = true;
			for (int i = 0; i < n && valid; i++) {
				try {
					marginal[i] = ((TreeVariable) parent).getMarginalAt(i);
				} catch (RuntimeException e) {
					valid = false; // marginals not initialised
					break;
				}
				valid = !Float.isNaN(marginal[i]) && marginal[i] >= 0;
				sum += marginal[i];
			}
			if (valid && Math.abs(sum - 1) < 1e-3) {
				return marginal;
			}
		}
		return uniform(n);
	}

	/** n equal weights summing to 1. */
	public static float[] uniform(int n) {
		float[] weights = new float[n];
		for (int i = 0; i < n; i++) {
			weights[i] = 1f / n;
		}
		return weights;
	}
}
