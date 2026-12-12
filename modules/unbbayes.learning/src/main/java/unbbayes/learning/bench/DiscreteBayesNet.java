package unbbayes.learning.bench;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * A discrete Bayesian network kept as plain arrays, for the benchmark (issue #828): forward
 * sampling, fitting the tables of a structure to data, log-likelihood and BIC. It is independent
 * of the learners, so every learner's structure is scored the same way.
 * <p>
 * Each node's table maps a parent configuration to a distribution over the node's states. The
 * parents are taken in increasing node index, the last one changing fastest. Configurations
 * that the data never showed are left out of fitted tables and read as uniform.
 */
public class DiscreteBayesNet {

	private final Dag dag;
	private final String[][] states;
	/** per node: configuration key -&gt; distribution over the node's states */
	private final Map<Long, double[]>[] tables;

	@SuppressWarnings("unchecked")
	private DiscreteBayesNet(Dag dag, String[][] states) {
		this.dag = dag;
		this.states = states;
		this.tables = new Map[dag.size()];
		for (int i = 0; i < tables.length; i++) {
			tables[i] = new HashMap<Long, double[]>();
		}
	}

	/** @return the structure. */
	public Dag getDag() {
		return dag;
	}

	/** @return the states of every node, by node index. */
	public String[][] getStates() {
		return states.clone();
	}

	/**
	 * Copies a network of UnBBayes (every node a {@link ProbabilisticNode}), keeping its node order.
	 *
	 * @throws IllegalArgumentException if the network has a cycle or a node of another kind.
	 */
	public static DiscreteBayesNet fromNetwork(ProbabilisticNetwork net) {
		int n = net.getNodeCount();
		String[] names = new String[n];
		String[][] states = new String[n][];
		for (int i = 0; i < n; i++) {
			Node node = net.getNodeAt(i);
			if (!(node instanceof ProbabilisticNode)) {
				throw new IllegalArgumentException(node.getName() + " is not a probabilistic node");
			}
			names[i] = node.getName();
			states[i] = new String[node.getStatesSize()];
			for (int s = 0; s < states[i].length; s++) {
				states[i][s] = node.getStateAt(s);
			}
		}
		Dag dag = new Dag(names);
		for (int i = 0; i < n; i++) {
			PotentialTable table = ((ProbabilisticNode) net.getNodeAt(i)).getProbabilityFunction();
			for (int v = 1; v < table.getVariablesSize(); v++) {
				dag.addArc(net.getNodeIndex(table.getVariableAt(v).getName()), i);
			}
		}
		if (!dag.isAcyclic()) {
			throw new IllegalArgumentException("the network has a cycle");
		}
		DiscreteBayesNet ret = new DiscreteBayesNet(dag, states);
		for (int i = 0; i < n; i++) {
			PotentialTable table = ((ProbabilisticNode) net.getNodeAt(i)).getProbabilityFunction();
			int[] parents = dag.parents(i);
			// position in the CPT's coordinates of each parent (in our sorted order)
			int[] slot = new int[parents.length];
			for (int p = 0; p < parents.length; p++) {
				for (int v = 1; v < table.getVariablesSize(); v++) {
					INode variable = table.getVariableAt(v);
					if (variable.getName().equals(names[parents[p]])) {
						slot[p] = v;
					}
				}
			}
			int[] config = new int[parents.length];
			int[] coord = new int[table.getVariablesSize()];
			long configurations = ret.configurationCount(i);
			for (long key = 0; key < configurations; key++) {
				ret.decode(i, key, config);
				for (int p = 0; p < parents.length; p++) {
					coord[slot[p]] = config[p];
				}
				double[] row = new double[states[i].length];
				double total = 0;
				for (int s = 0; s < row.length; s++) {
					coord[0] = s;
					row[s] = table.getValue(table.getLinearCoord(coord));
					total += row[s];
				}
				for (int s = 0; s < row.length; s++) {
					row[s] = total > 0 ? row[s] / total : 1.0 / row.length;
				}
				ret.tables[i].put(key, row);
			}
		}
		return ret;
	}

	/** @return the number of parent configurations of node {@code i}. */
	public long configurationCount(int i) {
		long q = 1;
		for (int p : dag.parents(i)) {
			q = Math.multiplyExact(q, states[p].length);
		}
		return q;
	}

	/** @return the key of the parent configuration of node {@code i} in this case. */
	long key(int i, int[] row) {
		long key = 0;
		for (int p : dag.parents(i)) {
			key = Math.addExact(Math.multiplyExact(key, states[p].length), row[p]);
		}
		return key;
	}

	/** Writes the parent states of configuration {@code key} of node {@code i} into {@code out}. */
	void decode(int i, long key, int[] out) {
		int[] parents = dag.parents(i);
		for (int p = parents.length - 1; p >= 0; p--) {
			int arity = states[parents[p]].length;
			out[p] = (int) (key % arity);
			key /= arity;
		}
	}

	/** @return P(node i | its parents' states in {@code row}), uniform for an unseen configuration. */
	public double[] distribution(int i, int[] row) {
		double[] p = tables[i].get(key(i, row));
		if (p == null) {
			p = new double[states[i].length];
			Arrays.fill(p, 1.0 / p.length);
		}
		return p;
	}

	/**
	 * Draws {@code n} independent cases by forward sampling.
	 *
	 * @param random the source of randomness (seeded, for reproducible data).
	 */
	public Dataset sample(int n, Random random) {
		int[] order = dag.topologicalOrder();
		int[][] rows = new int[n][];
		for (int c = 0; c < n; c++) {
			int[] row = new int[dag.size()];
			for (int i : order) {
				double[] p = distribution(i, row);
				double u = random.nextDouble();
				int s = 0;
				double cumulative = p[0];
				while (u >= cumulative && s < p.length - 1) {
					cumulative += p[++s];
				}
				row[i] = s;
			}
			rows[c] = row;
		}
		return new Dataset(dag.getNames(), states, rows);
	}

	/**
	 * Fits the tables of a structure to complete data.
	 *
	 * @param dag  the structure; must be acyclic and over the variables of {@code data}.
	 * @param data the training cases.
	 * @param ess  the equivalent sample size of a BDeu prior: each cell gets
	 *             {@code ess / (states * configurations)} pseudo-counts, so the result is the
	 *             posterior mean. 0 gives maximum likelihood (as BIC needs).
	 */
	public static DiscreteBayesNet fit(Dag dag, Dataset data, double ess) {
		if (!dag.isAcyclic()) {
			throw new IllegalArgumentException("cannot fit a cyclic graph " + dag);
		}
		String[][] states = new String[data.getVariableCount()][];
		for (int i = 0; i < states.length; i++) {
			states[i] = data.getStates(i);
		}
		DiscreteBayesNet ret = new DiscreteBayesNet(dag, states);
		for (int i = 0; i < dag.size(); i++) {
			int arity = states[i].length;
			Map<Long, double[]> counts = ret.tables[i];
			for (int[] row : data.getRows()) {
				long key = ret.key(i, row);
				double[] cell = counts.get(key);
				if (cell == null) {
					cell = new double[arity];
					counts.put(key, cell);
				}
				cell[row[i]]++;
			}
			double alpha = ess / (arity * (double) ret.configurationCount(i));
			for (double[] cell : counts.values()) {
				double total = 0;
				for (int s = 0; s < arity; s++) {
					cell[s] += alpha;
					total += cell[s];
				}
				for (int s = 0; s < arity; s++) {
					cell[s] /= total;
				}
			}
		}
		return ret;
	}

	/** @return the natural-log likelihood of the cases (the sum over cases). */
	public double logLikelihood(Dataset data) {
		double total = 0;
		for (int[] row : data.getRows()) {
			for (int i = 0; i < dag.size(); i++) {
				total += Math.log(distribution(i, row)[row[i]]);
			}
		}
		return total;
	}

	/** @return the number of free parameters: the sum of (states - 1) * configurations. */
	public double parameterCount() {
		double count = 0;
		for (int i = 0; i < dag.size(); i++) {
			count += (states[i].length - 1) * (double) configurationCount(i);
		}
		return count;
	}

	/**
	 * The BIC score of a structure on data, with maximum-likelihood tables:
	 * {@code log L - (ln N / 2) * parameters}. Higher is better.
	 */
	public static double bic(Dag dag, Dataset data) {
		DiscreteBayesNet mle = fit(dag, data, 0);
		return mle.logLikelihood(data) - 0.5 * Math.log(data.size()) * mle.parameterCount();
	}
}
