package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Sum-product over a Bayesian network's tables, returning <em>unnormalised masses</em> (issue
 * #2587, design: {@code docs/design/interval-answers.md}, "Outer bound" and "C2's duty").
 * <p>
 * For hard evidence {@code e} and a query node {@code X}, {@link #masses} returns the vector
 * {@code m[x] = sum over every other variable of the product of the tables, with e fixed and X = x},
 * i.e. {@code P(x, e)}. Nothing is normalised: not the input tables (they may be the "end tables" of
 * the outer bound, whose rows do not sum to 1), and not the result. The ordinary junction tree cannot
 * give this: it normalises every clique as it goes and discards the constants, so the mass of a
 * network whose rows do not sum to 1 is lost. Everything here is {@code double}.
 * <p>
 * The structure (which nodes matter, the elimination order) is fixed when the engine is built; only
 * the table values change between calls, through {@code overrides}, which is what makes trying
 * thousands of vertex combinations cheap.
 * <p>
 * <b>Method:</b> variable elimination (sum-product) with a greedy min-fill order (ties broken by the
 * smaller product), never an enumeration of the joint. The largest product factor is bounded by a
 * cell budget ({@link #DEFAULT_MAX_CELLS}, 2^25 cells = 256 MiB of doubles); a larger one is refused
 * with {@link BoundsRefusedException.Reason#TOO_LARGE} before it is allocated. {@link #lastWidth()}
 * and {@link #lastLargestFactor()} report what the last call needed.
 */
final class MassEngine {

	/** The default cap on a factor's cells; a larger one is refused (2^25 doubles are 256 MiB). */
	static final long DEFAULT_MAX_CELLS = 1L << 25;

	/** A dense table over some variables, the first varying fastest (the layout of a {@link PotentialTable}). */
	private static final class Factor {
		final int[] vars;
		final double[] vals;

		Factor(int[] vars, double[] vals) {
			this.vars = vars;
			this.vals = vals;
		}
	}

	private final int[] card;
	/** Per node, the variables of its table: the node first, then its parents in table order. */
	private final int[][] scope;
	/** Per node, its table's cells as doubles. */
	private final double[][] base;
	/** Per node, whether its table is part of the sum (requisite for the query). */
	private final boolean[] kept;
	private final int query;
	/** Per node, the observed state or -1. */
	private final int[] observed;
	/** The order the unobserved variables other than the query are summed out. */
	private final int[] order;
	private final long maxCells;
	/** Elimination width of the last {@link #masses} call: the most variables in a product, minus the one summed out. */
	private int width;
	/** Cells of the largest product the last {@link #masses} call built. */
	private int largestFactor;

	/**
	 * @param nodes     the network's nodes, in a fixed order; every node must be a chance node
	 * @param query     index into {@code nodes}
	 * @param observed  per node, the observed state or -1
	 * @param keptNodes per node, whether the node's table is used (requisite); other tables are left out
	 */
	MassEngine(List<ProbabilisticNode> nodes, int query, int[] observed, boolean[] keptNodes) {
		this(nodes, query, observed, keptNodes, DEFAULT_MAX_CELLS);
	}

	/** As above, with the cap on a factor's cells (a test passes a small one). */
	MassEngine(List<ProbabilisticNode> nodes, int query, int[] observed, boolean[] keptNodes, long maxCells) {
		this.maxCells = maxCells;
		int n = nodes.size();
		this.card = new int[n];
		this.scope = new int[n][];
		this.base = new double[n][];
		this.kept = keptNodes.clone();
		this.query = query;
		this.observed = observed.clone();
		java.util.Map<Object, Integer> index = new java.util.IdentityHashMap<Object, Integer>();
		for (int i = 0; i < n; i++) {
			index.put(nodes.get(i), i);
			card[i] = nodes.get(i).getStatesSize();
		}
		for (int i = 0; i < n; i++) {
			PotentialTable t = nodes.get(i).getProbabilityFunction();
			scope[i] = new int[t.variableCount()];
			for (int v = 0; v < scope[i].length; v++) {
				Integer idx = index.get(t.getVariableAt(v));
				if (idx == null) {
					throw new BoundsRefusedException(BoundsRefusedException.Reason.BAD_ARGUMENT,
							"the table of " + nodes.get(i).getName() + " mentions " + t.getVariableAt(v).getName()
									+ ", which is not in the network");
				}
				scope[i][v] = idx;
			}
			base[i] = new double[t.tableSize()];
			for (int c = 0; c < base[i].length; c++) {
				base[i][c] = t.getValue(c);
			}
		}
		this.order = eliminationOrder();
	}

	/** @return the number of nodes */
	/** @return the elimination width seen by the last {@link #masses} call (0 before any call) */
	int lastWidth() {
		return width;
	}

	/** @return the cells of the largest product factor of the last {@link #masses} call */
	int lastLargestFactor() {
		return largestFactor;
	}

	int nodeCount() {
		return card.length;
	}

	/** @return the number of states of a node */
	int states(int node) {
		return card[node];
	}

	/** @return the table of a node as the engine reads it (do not modify) */
	double[] table(int node) {
		return base[node];
	}

	/** @return the variables of a node's table, the node first */
	int[] scope(int node) {
		return scope[node];
	}

	/**
	 * Computes {@code m[x] = P(x, e)} for every state x of the query node.
	 *
	 * @param overrides per node, a replacement for the node's table (same layout), or null to use the
	 *                  network's own table; may itself be null for "no replacement anywhere"
	 * @return one unnormalised mass per state of the query node
	 */
	double[] masses(double[][] overrides) {
		return eliminate(overrides, false);
	}

	/**
	 * Whether {@code P(e)} is above 0 at these tables, answered from which of their cells are above 0 and not from the
	 * numbers: a product of many small probabilities rounds to 0, and this can't (issue #4626).
	 *
	 * @param overrides as for {@link #masses}
	 */
	boolean possible(double[][] overrides) {
		double[][] marks = new double[kept.length][];
		for (int v = 0; v < kept.length; v++) {
			if (kept[v]) {
				double[] vals = overrides != null && overrides[v] != null ? overrides[v] : base[v];
				marks[v] = new double[vals.length];
				for (int c = 0; c < vals.length; c++) {
					marks[v][c] = vals[c] > 0 ? 1 : 0;
				}
			}
		}
		for (double mark : eliminate(marks, true)) {
			if (mark > 0) {
				return true;
			}
		}
		return false;
	}

	/** The elimination; {@code largest} keeps the largest term where a mass would be the sum of the terms. */
	private double[] eliminate(double[][] overrides, boolean largest) {
		width = 0;
		largestFactor = 0;
		List<Factor> factors = new ArrayList<Factor>();
		for (int v = 0; v < kept.length; v++) {
			if (kept[v]) {
				double[] vals = overrides != null && overrides[v] != null ? overrides[v] : base[v];
				factors.add(restrict(scope[v], vals));
			}
		}
		for (int v : order) {
			List<Factor> with = new ArrayList<Factor>();
			List<Factor> without = new ArrayList<Factor>();
			for (Factor f : factors) {
				(contains(f.vars, v) ? with : without).add(f);
			}
			if (with.isEmpty()) {
				continue;
			}
			Factor prod = product(with);
			width = Math.max(width, prod.vars.length - 1);
			largestFactor = Math.max(largestFactor, prod.vals.length);
			without.add(sumOut(prod, v, largest));
			factors = without;
		}
		// what is left depends on the query variable only (or on nothing): multiply it out
		double[] out = new double[card[query]];
		Arrays.fill(out, 1.0);
		for (Factor f : factors) {
			if (f.vars.length == 0) {
				for (int x = 0; x < out.length; x++) {
					out[x] *= f.vals[0];
				}
			} else {
				// the only variable left is the query node
				for (int x = 0; x < out.length; x++) {
					out[x] *= f.vals[x];
				}
			}
		}
		return out;
	}

	/** Fixes the observed variables of a table, leaving a factor over the unobserved ones. */
	private Factor restrict(int[] vars, double[] vals) {
		int k = vars.length;
		int[] stride = new int[k];
		int s = 1;
		for (int i = 0; i < k; i++) {
			stride[i] = s;
			s *= card[vars[i]];
		}
		int offset = 0;
		List<Integer> free = new ArrayList<Integer>();
		for (int i = 0; i < k; i++) {
			if (observed[vars[i]] >= 0) {
				offset += observed[vars[i]] * stride[i];
			} else {
				free.add(i);
			}
		}
		int[] outVars = new int[free.size()];
		int[] outStride = new int[free.size()];
		int size = 1;
		for (int j = 0; j < outVars.length; j++) {
			outVars[j] = vars[free.get(j)];
			outStride[j] = stride[free.get(j)];
			size *= card[outVars[j]];
		}
		double[] out = new double[size];
		int[] coord = new int[outVars.length];
		int at = offset;
		for (int c = 0; c < size; c++) {
			out[c] = vals[at];
			// advance the odometer, first variable fastest
			for (int j = 0; j < coord.length; j++) {
				coord[j]++;
				at += outStride[j];
				if (coord[j] < card[outVars[j]]) {
					break;
				}
				at -= outStride[j] * card[outVars[j]];
				coord[j] = 0;
			}
		}
		return new Factor(outVars, out);
	}

	/** Multiplies factors into one over the union of their variables. */
	private Factor product(List<Factor> fs) {
		if (fs.size() == 1) {
			return fs.get(0);
		}
		List<Integer> union = new ArrayList<Integer>();
		for (Factor f : fs) {
			for (int v : f.vars) {
				if (!union.contains(v)) {
					union.add(v);
				}
			}
		}
		int k = union.size();
		long size = 1;
		for (int v : union) {
			size *= card[v];
			if (size > maxCells) {
				throw new BoundsRefusedException(BoundsRefusedException.Reason.TOO_LARGE,
						"an intermediate table would need more than " + maxCells
								+ " cells: the network is too large for bounds on this query");
			}
		}
		// the stride of each result variable inside each factor (0 if the factor lacks it)
		int[][] strides = new int[fs.size()][k];
		for (int f = 0; f < fs.size(); f++) {
			int s = 1;
			for (int v : fs.get(f).vars) {
				strides[f][union.indexOf(v)] = s;
				s *= card[v];
			}
		}
		double[] out = new double[(int) size];
		int[] coord = new int[k];
		int[] at = new int[fs.size()];
		for (int c = 0; c < out.length; c++) {
			double p = 1;
			for (int f = 0; f < fs.size(); f++) {
				p *= fs.get(f).vals[at[f]];
			}
			out[c] = p;
			for (int j = 0; j < k; j++) {
				coord[j]++;
				for (int f = 0; f < fs.size(); f++) {
					at[f] += strides[f][j];
				}
				if (coord[j] < card[union.get(j)]) {
					break;
				}
				for (int f = 0; f < fs.size(); f++) {
					at[f] -= strides[f][j] * card[union.get(j)];
				}
				coord[j] = 0;
			}
		}
		int[] vars = new int[k];
		for (int j = 0; j < k; j++) {
			vars[j] = union.get(j);
		}
		return new Factor(vars, out);
	}

	/** Sums a variable out of a factor, or takes the largest of its terms. */
	private Factor sumOut(Factor f, int v, boolean largest) {
		int pos = -1;
		for (int i = 0; i < f.vars.length; i++) {
			if (f.vars[i] == v) {
				pos = i;
			}
		}
		int inner = 1;
		for (int i = 0; i < pos; i++) {
			inner *= card[f.vars[i]];
		}
		int c = card[v];
		int[] vars = new int[f.vars.length - 1];
		for (int i = 0, j = 0; i < f.vars.length; i++) {
			if (i != pos) {
				vars[j++] = f.vars[i];
			}
		}
		double[] out = new double[f.vals.length / c];
		// cell = low + inner * (state + c * high)
		for (int cell = 0; cell < f.vals.length; cell++) {
			int low = cell % inner;
			int high = cell / (inner * c);
			int to = low + inner * high;
			out[to] = largest ? Math.max(out[to], f.vals[cell]) : out[to] + f.vals[cell];
		}
		return new Factor(vars, out);
	}

	private static boolean contains(int[] a, int v) {
		for (int x : a) {
			if (x == v) {
				return true;
			}
		}
		return false;
	}

	/** Greedy min-fill order over the unobserved variables of the kept tables, never the query. */
	private int[] eliminationOrder() {
		int n = card.length;
		List<Set<Integer>> adj = new ArrayList<Set<Integer>>();
		for (int i = 0; i < n; i++) {
			adj.add(new HashSet<Integer>());
		}
		Set<Integer> alive = new HashSet<Integer>();
		for (int v = 0; v < n; v++) {
			if (!kept[v]) {
				continue;
			}
			List<Integer> free = new ArrayList<Integer>();
			for (int u : scope[v]) {
				if (observed[u] < 0) {
					free.add(u);
					alive.add(u);
				}
			}
			for (int a : free) {
				for (int b : free) {
					if (a != b) {
						adj.get(a).add(b);
					}
				}
			}
		}
		List<Integer> order = new ArrayList<Integer>();
		Set<Integer> todo = new HashSet<Integer>(alive);
		todo.remove(query);
		while (!todo.isEmpty()) {
			int best = -1;
			long bestFill = Long.MAX_VALUE;
			long bestCells = Long.MAX_VALUE;
			for (int v : todo) {
				List<Integer> nb = new ArrayList<Integer>(adj.get(v));
				long fill = 0;
				for (int i = 0; i < nb.size(); i++) {
					for (int j = i + 1; j < nb.size(); j++) {
						if (!adj.get(nb.get(i)).contains(nb.get(j))) {
							fill++;
						}
					}
				}
				long cells = card[v];
				for (int u : nb) {
					cells *= card[u];
				}
				if (fill < bestFill || (fill == bestFill && cells < bestCells)) {
					best = v;
					bestFill = fill;
					bestCells = cells;
				}
			}
			List<Integer> nb = new ArrayList<Integer>(adj.get(best));
			for (int a : nb) {
				for (int b : nb) {
					if (a != b) {
						adj.get(a).add(b);
					}
				}
				adj.get(a).remove(best);
			}
			adj.get(best).clear();
			todo.remove(best);
			order.add(best);
		}
		int[] out = new int[order.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = order.get(i);
		}
		return out;
	}
}
