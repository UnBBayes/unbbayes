package unbbayes.learning.constraint;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;

/**
 * A network from {@code examples/bn/net}, its true structure, and data sampled from it with a fixed
 * seed. Test helper for the structure learners (PC-stable, GES).
 */
public final class SampledNetwork {

	public final List<String> names = new ArrayList<String>();
	public final int[] arities;
	/** parents[i]: indices of the true parents of variable i */
	public final List<Set<Integer>> parents = new ArrayList<Set<Integer>>();
	public final ProbabilisticNetwork net;

	private SampledNetwork(ProbabilisticNetwork net) {
		this.net = net;
		for (Node node : net.getNodes()) {
			names.add(node.getName());
		}
		arities = new int[names.size()];
		for (int i = 0; i < names.size(); i++) {
			Node node = net.getNode(names.get(i));
			arities[i] = node.getStatesSize();
			Set<Integer> set = new HashSet<Integer>();
			for (Node parent : node.getParents()) {
				set.add(names.indexOf(parent.getName()));
			}
			parents.add(set);
		}
	}

	/** Loads {@code examples/bn/net/<file>} (tests run in the module directory). */
	public static SampledNetwork load(String file) throws Exception {
		File path = new File("../../examples/bn/net/" + file);
		assertTrue("missing " + path.getAbsolutePath(), path.isFile());
		return new SampledNetwork((ProbabilisticNetwork) new NetIO().load(path));
	}

	/** @return {@code rows} rows sampled with {@code seed}; column i is {@code names.get(i)} */
	public int[][] sample(int rows, long seed) {
		MatrixMonteCarloSampling sampler = new MatrixMonteCarloSampling();
		sampler.setRandom(new Random(seed));
		sampler.start(net, rows, Long.MAX_VALUE);
		byte[][] sampled = sampler.getSampledStatesMatrix();
		List<Node> queue = sampler.getSamplingNodeOrderQueue();
		int[][] data = new int[rows][names.size()];
		for (int c = 0; c < names.size(); c++) {
			int column = queue.indexOf(net.getNode(names.get(c)));
			for (int r = 0; r < rows; r++) {
				data[r][c] = sampled[r][column] & 0xFF;
			}
		}
		return data;
	}

	/** @return the true DAG as a {@link Pdag} with every edge directed */
	public Pdag trueDag() {
		Pdag dag = new Pdag(names);
		for (int child = 0; child < names.size(); child++) {
			for (int parent : parents.get(child)) {
				dag.addDirected(parent, child);
			}
		}
		return dag;
	}

	/** @return a perfect test: d-separation in the true DAG */
	ConditionalIndependenceTest oracle() {
		return new DSeparationOracle(parents);
	}

	/** Answers independence queries by d-separation: p = 1 if separated, 0 otherwise. */
	static final class DSeparationOracle implements ConditionalIndependenceTest {
		private final List<Set<Integer>> parents;
		private long count;

		DSeparationOracle(List<Set<Integer>> parents) {
			this.parents = parents;
		}

		@Override
		public IndependenceTestResult test(int x, int y, int[] z) {
			count++;
			boolean separated = dSeparated(x, y, z);
			return new IndependenceTestResult(0, 1, separated ? 1 : 0, 0, true);
		}

		@Override
		public int getVariableCount() {
			return parents.size();
		}

		@Override
		public long getTestCount() {
			return count;
		}

		/** Moralize the ancestral graph of {x, y} and z, remove z, check connectivity. */
		boolean dSeparated(int x, int y, int[] z) {
			int n = parents.size();
			boolean[] ancestral = new boolean[n];
			List<Integer> stack = new ArrayList<Integer>();
			stack.add(x);
			stack.add(y);
			for (int v : z) {
				stack.add(v);
			}
			while (!stack.isEmpty()) {
				int v = stack.remove(stack.size() - 1);
				if (!ancestral[v]) {
					ancestral[v] = true;
					stack.addAll(parents.get(v));
				}
			}
			boolean[][] moral = new boolean[n][n];
			for (int child = 0; child < n; child++) {
				if (!ancestral[child]) {
					continue;
				}
				List<Integer> ps = new ArrayList<Integer>(parents.get(child));
				for (int i = 0; i < ps.size(); i++) {
					moral[ps.get(i)][child] = moral[child][ps.get(i)] = true;
					for (int j = i + 1; j < ps.size(); j++) {
						moral[ps.get(i)][ps.get(j)] = moral[ps.get(j)][ps.get(i)] = true;
					}
				}
			}
			boolean[] blocked = new boolean[n];
			for (int v : z) {
				blocked[v] = true;
			}
			boolean[] seen = new boolean[n];
			stack.add(x);
			seen[x] = true;
			while (!stack.isEmpty()) {
				int v = stack.remove(stack.size() - 1);
				if (v == y) {
					return false;
				}
				for (int w = 0; w < n; w++) {
					if (moral[v][w] && ancestral[w] && !blocked[w] && !seen[w]) {
						seen[w] = true;
						stack.add(w);
					}
				}
			}
			return true;
		}
	}
}
