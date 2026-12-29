package unbbayes.prs.bn.inference.extension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

import unbbayes.prs.INode;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.Separator;

/**
 * Maximum a posteriori over some of the nodes (issue #3105): the maximum over the selected nodes of the sum over the
 * others. A maximum and a sum can't change places, and a junction tree takes them in the order of its cliques, so its
 * numbers were wrong. Here all sums are done first, then the maxima (variable elimination).
 * <p>
 * The factors are the tables of the tree: the product of the clique tables divided by the product of the separator tables
 * is the joint probability, with the findings in it, whatever a propagation took through the separators.
 */
class ExactMap {

	/** A table of more cells than this isn't built: the memory and the time would be too much. */
	static final int MAXIMUM_CELLS = 1 << 22;

	/** A table over some nodes; the first node changes fastest. */
	private static class Factor {
		final INode[] nodes;
		final double[] values;

		Factor(INode[] nodes, double[] values) {
			this.nodes = nodes;
			this.values = values;
		}

		boolean has(INode node) {
			for (INode mine : nodes) {
				if (mine == node) {
					return true;
				}
			}
			return false;
		}

		/** The cell for these states, which have all nodes of this factor. */
		int cell(Map<INode, Integer> states) {
			int cell = 0, step = 1;
			for (INode node : nodes) {
				cell += step * states.get(node);
				step *= node.getStatesSize();
			}
			return cell;
		}
	}

	/** What a node's elimination used and built, for the way back. */
	private static class Bucket {
		/** The factors that had the node. */
		final List<Factor> factors;
		/** Their product; the node is the first. */
		final Factor product;
		/** The product without the node. */
		final Factor message;
		final boolean isMaximum;
		/** What the nodes that were taken out later know, set on the way back; null for the last of a part. */
		Factor back;

		Bucket(List<Factor> factors, Factor product, Factor message, boolean isMaximum) {
			this.factors = factors;
			this.product = product;
			this.message = message;
			this.isMaximum = isMaximum;
		}
	}

	/** True when the user wants to stop. */
	private final BooleanSupplier canceled;

	private final List<Factor> factors = new ArrayList<>();

	/** Every node of the factors, in the order of the tables. */
	private final Set<INode> all = new LinkedHashSet<>();

	/** The nodes to sum out. */
	private final Collection<INode> ignored;

	/** The nodes to maximize, of those that have several possible states. All others are summed out. */
	private final Set<INode> selected = new LinkedHashSet<>();

	/** The nodes of which only one state is possible: they are in no table, so that the tables are smaller. */
	private final Map<INode, Integer> fixed = new LinkedHashMap<>();

	/**
	 * @param cliques : the tree's cliques
	 * @param separators : the tree's separators
	 * @param ignored : the nodes to sum out
	 * @param isPrior : true to take the tables as they were before the findings
	 * @param findings : for each node with something known, 1 for each state that is possible and 0 for each that isn't
	 */
	ExactMap(Collection<Clique> cliques, Collection<Separator> separators, Collection<INode> ignored, boolean isPrior,
			Map<INode, double[]> findings) {
		this(cliques, separators, ignored, isPrior, findings, () -> false);
	}

	/**
	 * As the constructor above, for a calculation that the user can stop.
	 * @param canceled : true when the user wants to stop; then the calculations throw {@link CancellationException}
	 */
	ExactMap(Collection<Clique> cliques, Collection<Separator> separators, Collection<INode> ignored, boolean isPrior,
			Map<INode, double[]> findings, BooleanSupplier canceled) {
		this.canceled = canceled;
		this.ignored = ignored;
		for (Clique clique : cliques) {
			add(clique.getProbabilityFunction(), isPrior, false);
		}
		for (Separator separator : separators) {
			add(separator.getProbabilityFunction(), isPrior, true);
		}
		for (INode node : all) {
			if (!ignored.contains(node)) {
				selected.add(node);
			}
			double[] weights = findings.get(node);
			if (weights == null) {
				continue;
			}
			int possible = 0, state = 0;
			for (int s = 0; s < weights.length; s++) {
				if (weights[s] != 0) {
					possible++;
					state = s;
				}
			}
			if (possible == 1) {
				fixed.put(node, state);
				for (int f = 0; f < factors.size(); f++) {
					factors.set(f, slice(factors.get(f), node, state));
				}
			} else {
				factors.add(new Factor(new INode[] { node }, weights));
			}
		}
		all.removeAll(fixed.keySet());
		selected.removeAll(fixed.keySet());
	}

	/** @return the part of the factor where the node has this state, as a factor without the node */
	private static Factor slice(Factor factor, INode node, int state) {
		if (!factor.has(node)) {
			return factor;
		}
		INode[] nodes = new INode[factor.nodes.length - 1];
		int step = 1, i = 0;
		boolean isBefore = true;
		for (INode mine : factor.nodes) {
			if (mine == node) {
				isBefore = false;
				continue;
			}
			nodes[i++] = mine;
			step *= isBefore ? mine.getStatesSize() : 1;
		}
		double[] values = new double[factor.values.length / node.getStatesSize()];
		for (int c = 0; c < values.length; c++) {
			values[c] = factor.values[c % step + step * (state + node.getStatesSize() * (c / step))];
		}
		return new Factor(nodes, values);
	}

	private void add(PotentialTable table, boolean isPrior, boolean isDivisor) {
		if (table.getVariablesSize() == 0) {
			return; // a separator between parts that aren't connected
		}
		if (isPrior) {
			table = (PotentialTable) table.clone(); // the original keeps its numbers
			table.restoreData();
		}
		INode[] nodes = new INode[table.getVariablesSize()];
		for (int i = 0; i < nodes.length; i++) {
			nodes[i] = table.getVariableAt(i);
			all.add(nodes[i]);
		}
		double[] values = new double[table.tableSize()];
		for (int i = 0; i < values.length; i++) {
			double value = table.getValue(i);
			values[i] = !isDivisor ? value : value == 0 ? 0 : 1 / value;
		}
		factors.add(new Factor(nodes, values));
	}

	/** @return the nodes that are maximized */
	Set<INode> getSelected() {
		return selected;
	}

	/**
	 * How probable each state of each node is, to a factor that is the same for all states of the node: for a selected node
	 * the most probable combination of the selected nodes that has the state, for another node the state's own probability.
	 * <p>
	 * All nodes are calculated together (#4649), with one pass there and one back for the sums, and one of each for the
	 * maxima. One elimination for each node took a minute in a network of 400 nodes.
	 */
	Map<INode, double[]> of(Collection<INode> nodes) {
		Map<INode, double[]> sums = new HashMap<>(), maxima = new HashMap<>();
		boolean isSumPossible = marginals(new LinkedHashSet<>(), sums);
		boolean isMaximumPossible = selected.isEmpty() || marginals(selected, maxima);
		Map<INode, double[]> ret = new HashMap<>();
		for (INode node : nodes) {
			double[] values = new double[node.getStatesSize()];
			if (fixed.containsKey(node)) {
				values[fixed.get(node)] = 1;
			} else if (selected.contains(node)) {
				if (isMaximumPossible) {
					values = maxima.get(node);
				}
			} else if (isSumPossible) {
				if (sums.containsKey(node)) {
					values = sums.get(node);
				} else {
					Arrays.fill(values, 1); // in no table
				}
			}
			ret.put(node, values);
		}
		return ret;
	}

	/**
	 * Takes all nodes out (the way there), and then goes back from the last to the first, so that each node's table gets what
	 * the tables after it know.
	 * @param maximized : empty for ordinary probabilities; else the nodes to calculate, by maxima, after the others are
	 *        summed out
	 * @param marginals : gets the values of the states of the maximized nodes, or of all nodes if that is empty
	 * @return false if the findings leave no combination possible
	 */
	private boolean marginals(Set<INode> maximized, Map<INode, double[]> marginals) {
		boolean isMaximum = !maximized.isEmpty();
		List<Factor> left = new ArrayList<>(factors);
		List<Bucket> buckets = new ArrayList<>();
		eliminate(left, new LinkedHashSet<>(all), maximized, buckets, new double[1]);
		for (Factor constant : left) {
			if (constant.values[0] == 0) {
				return false;
			}
		}
		Map<Factor, Bucket> source = new IdentityHashMap<>();
		for (Bucket bucket : buckets) {
			source.put(bucket.message, bucket);
		}
		for (int i = buckets.size() - 1; i >= 0; i--) {
			Bucket bucket = buckets.get(i);
			if (bucket.isMaximum != isMaximum) {
				continue; // a node that is summed out before the maxima: not asked for
			}
			Factor belief = bucket.product;
			if (bucket.back != null) {
				belief = multiply(Arrays.asList(belief, bucket.back), belief.nodes);
			}
			INode node = belief.nodes[0];
			marginals.put(node, project(belief, new INode[] { node }, isMaximum).values);
			for (Factor incoming : bucket.factors) {
				Bucket before = source.get(incoming);
				if (before == null || before.isMaximum != isMaximum) {
					continue;
				}
				double[] back = project(belief, incoming.nodes, isMaximum).values;
				double largest = 0;
				for (int c = 0; c < back.length; c++) {
					back[c] = incoming.values[c] == 0 ? 0 : back[c] / incoming.values[c]; // it has the message already
					largest = Math.max(largest, back[c]);
				}
				for (int c = 0; largest > 0 && c < back.length; c++) {
					back[c] /= largest;
				}
				before.back = new Factor(incoming.nodes, back);
			}
		}
		return true;
	}

	/** @return the sum, or the maximum, of the factor over the nodes that aren't in the list; its nodes include the list */
	private Factor project(Factor factor, INode[] onto, boolean isMaximum) {
		int cells = 1;
		int[] step = new int[factor.nodes.length];
		for (INode node : onto) {
			for (int n = 0; n < factor.nodes.length; n++) {
				if (factor.nodes[n] == node) {
					step[n] = cells;
				}
			}
			cells *= node.getStatesSize();
		}
		double[] values = new double[cells];
		int[] states = new int[factor.nodes.length];
		for (int i = 0, cell = 0; i < factor.values.length; i++) {
			stopIfCanceled(i);
			values[cell] = isMaximum ? Math.max(values[cell], factor.values[i]) : values[cell] + factor.values[i];
			for (int n = 0; n < states.length; n++) { // the next cell of the factor: the first node changes fastest
				cell += step[n];
				if (++states[n] < factor.nodes[n].getStatesSize()) {
					break;
				}
				cell -= step[n] * states[n];
				states[n] = 0;
			}
		}
		return new Factor(onto, values);
	}

	/** Every so many cells, and before each node, the user's <i>Cancel</i> is looked at. */
	private void stopIfCanceled(int cell) {
		if ((cell & 0xfff) == 0 && canceled.getAsBoolean()) {
			throw new CancellationException();
		}
	}

	/** @return the state of each selected node, in one most probable combination */
	Map<INode, Integer> explanation() {
		List<Factor> left = new ArrayList<>(factors);
		List<Bucket> buckets = new ArrayList<>();
		eliminate(left, new LinkedHashSet<>(all), selected, buckets, new double[1]);
		// backwards: each node's table only has nodes that were taken out after it
		Map<INode, Integer> states = new HashMap<>();
		for (int i = buckets.size() - 1; i >= 0; i--) {
			if (!buckets.get(i).isMaximum) {
				continue;
			}
			Factor factor = buckets.get(i).product;
			INode node = factor.nodes[0];
			int best = 0;
			double value = -1;
			for (int s = 0; s < node.getStatesSize(); s++) {
				states.put(node, s);
				if (factor.values[factor.cell(states)] > value) {
					value = factor.values[factor.cell(states)];
					best = s;
				}
			}
			states.put(node, best);
		}
		for (Map.Entry<INode, Integer> each : fixed.entrySet()) {
			if (!ignored.contains(each.getKey())) {
				states.put(each.getKey(), each.getValue());
			}
		}
		return states;
	}

	/** @return the sum of the joint probability over the states that the findings leave possible */
	double probability() {
		List<Factor> left = new ArrayList<>(factors);
		double[] logScale = { 0 };
		eliminate(left, new LinkedHashSet<>(all), new LinkedHashSet<>(), new ArrayList<>(), logScale);
		return multiply(left, new INode[0]).values[0] * Math.exp(logScale[0]);
	}

	/** Takes the nodes out of the factors: first by sums those that are not maximized, then the others by maxima. */
	private void eliminate(List<Factor> factors, Set<INode> nodes, Set<INode> maximized, List<Bucket> buckets,
			double[] logScale) {
		for (boolean isMaximum : new boolean[] { false, true }) {
			Set<INode> now = new LinkedHashSet<>(nodes);
			now.removeIf(node -> maximized.contains(node) != isMaximum);
			while (!now.isEmpty()) {
				stopIfCanceled(0);
				INode next = smallest(factors, now);
				now.remove(next);
				List<Factor> withIt = new ArrayList<>();
				for (Factor factor : factors) {
					if (factor.has(next)) {
						withIt.add(factor);
					}
				}
				factors.removeAll(withIt);
				Set<INode> scope = scope(withIt);
				scope.remove(next);
				List<INode> ordered = new ArrayList<>();
				ordered.add(next); // fastest, so its cells are next to each other
				ordered.addAll(scope);
				Factor product = multiply(withIt, ordered.toArray(new INode[0]));
				double[] values = new double[product.values.length / next.getStatesSize()];
				double largest = 0;
				for (int i = 0; i < values.length; i++) {
					for (int s = 0; s < next.getStatesSize(); s++) {
						double value = product.values[i * next.getStatesSize() + s];
						values[i] = isMaximum ? Math.max(values[i], value) : values[i] + value;
					}
					largest = Math.max(largest, values[i]);
				}
				if (largest > 0) { // so that many small numbers don't become 0
					for (int i = 0; i < values.length; i++) {
						values[i] /= largest;
					}
					logScale[0] += Math.log(largest);
				}
				Factor message = new Factor(scope.toArray(new INode[0]), values);
				factors.add(message);
				buckets.add(new Bucket(withIt, product, message, isMaximum));
			}
		}
	}

	private static Set<INode> scope(List<Factor> factors) {
		Set<INode> scope = new LinkedHashSet<>();
		for (Factor factor : factors) {
			for (INode node : factor.nodes) {
				scope.add(node);
			}
		}
		return scope;
	}

	/** @return the node whose elimination builds the smallest table */
	private static INode smallest(List<Factor> factors, Set<INode> nodes) {
		INode best = null;
		double size = Double.MAX_VALUE;
		for (INode node : nodes) {
			List<Factor> withIt = new ArrayList<>();
			for (Factor factor : factors) {
				if (factor.has(node)) {
					withIt.add(factor);
				}
			}
			double cells = 1;
			for (INode other : scope(withIt)) {
				cells *= other.getStatesSize();
			}
			if (cells < size) {
				size = cells;
				best = node;
			}
		}
		return best;
	}

	/** @return the product of the factors over these nodes, which have all nodes of the factors */
	private Factor multiply(List<Factor> factors, INode[] nodes) {
		long cells = 1;
		for (INode node : nodes) {
			cells *= node.getStatesSize();
			if (cells > MAXIMUM_CELLS) {
				throw new IllegalStateException(LPEText.get("mapTooLarge"));
			}
		}
		double[] values = new double[(int) cells];
		Map<INode, Integer> states = new HashMap<>();
		for (int i = 0; i < values.length; i++) {
			stopIfCanceled(i);
			int rest = i;
			for (INode node : nodes) {
				states.put(node, rest % node.getStatesSize());
				rest /= node.getStatesSize();
			}
			double value = 1;
			for (Factor factor : factors) {
				value *= factor.values[factor.cell(states)];
			}
			values[i] = value;
		}
		return new Factor(nodes, values);
	}
}
