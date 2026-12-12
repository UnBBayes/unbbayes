package unbbayes.learning;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;

/**
 * Known networks from {@code examples/bn/net} and data sampled from them, for the tests of issue
 * #737 (structure constraints and parameter fitting).
 */
final class KnownNetworks {

	private KnownNetworks() {
	}

	/** Loads {@code examples/bn/net/<name>.net}. */
	static ProbabilisticNetwork load(String name) throws Exception {
		File file = new File("../../examples/bn/net/" + name + ".net");
		assertTrue("missing " + file.getAbsolutePath(), file.isFile());
		return (ProbabilisticNetwork) new NetIO().load(file);
	}

	/**
	 * Samples a network with a fixed seed.
	 *
	 * @return state indexes, one row per case, one column per node in the network's node order.
	 */
	static int[][] sample(ProbabilisticNetwork net, int rows, long seed) {
		MatrixMonteCarloSampling sampler = new MatrixMonteCarloSampling();
		sampler.setRandom(new Random(seed));
		sampler.start(net, rows, Long.MAX_VALUE);
		byte[][] sampled = sampler.getSampledStatesMatrix();
		List<Node> queue = sampler.getSamplingNodeOrderQueue();
		List<Node> nodes = net.getNodes();
		int[][] data = new int[rows][nodes.size()];
		for (int c = 0; c < nodes.size(); c++) {
			int column = queue.indexOf(nodes.get(c));
			for (int r = 0; r < rows; r++) {
				data[r][c] = sampled[r][column] & 0xFF;
			}
		}
		return data;
	}

	/** The node names, in the network's node order: the column names of {@link #sample}. */
	static String[] columns(ProbabilisticNetwork net) {
		String[] names = new String[net.getNodeCount()];
		for (int i = 0; i < names.length; i++) {
			names[i] = net.getNodeAt(i).getName();
		}
		return names;
	}

	/** Rows of state names; -1 becomes null (a missing value). */
	static List<String[]> named(ProbabilisticNetwork net, int[][] data) {
		List<String[]> rows = new ArrayList<String[]>(data.length);
		for (int[] line : data) {
			String[] row = new String[line.length];
			for (int c = 0; c < line.length; c++) {
				row[c] = line[c] < 0 ? null : net.getNodeAt(c).getStateAt(line[c]);
			}
			rows.add(row);
		}
		return rows;
	}

	/** Learning variables with the network's names and states, in its node order, without arcs. */
	static List<Node> learningVariables(ProbabilisticNetwork net) {
		List<Node> list = new ArrayList<Node>();
		for (int i = 0; i < net.getNodeCount(); i++) {
			Node node = net.getNodeAt(i);
			LearningNode variable = new LearningNode(node.getName(), i);
			variable.setPos(i);
			variable.setParticipa(true);
			for (int s = 0; s < node.getStatesSize(); s++) {
				variable.appendState(node.getStateAt(s));
			}
			list.add(variable);
		}
		return list;
	}

	/** Parent names of each node. */
	static Map<String, TreeSet<String>> structure(List<? extends Node> nodes) {
		Map<String, TreeSet<String>> map = new HashMap<String, TreeSet<String>>();
		for (Node node : nodes) {
			TreeSet<String> parents = new TreeSet<String>();
			for (Node parent : node.getParents()) {
				parents.add(parent.getName());
			}
			map.put(node.getName(), parents);
		}
		return map;
	}

	/** Whether the parent lists have no directed cycle. */
	static boolean isAcyclic(List<? extends Node> nodes) {
		Map<String, TreeSet<String>> dag = structure(nodes);
		List<String> remaining = new ArrayList<String>(dag.keySet());
		boolean removed = true;
		while (removed) {
			removed = false;
			for (String name : new ArrayList<String>(remaining)) {
				boolean hasRemainingParent = false;
				for (String parent : dag.get(name)) {
					hasRemainingParent |= remaining.contains(parent);
				}
				if (!hasRemainingParent) {
					remaining.remove(name);
					removed = true;
				}
			}
		}
		return remaining.isEmpty();
	}

	/** Mean absolute difference between the tables of two networks with the same structure. */
	static double meanTableDistance(ProbabilisticNetwork a, ProbabilisticNetwork b) {
		double sum = 0;
		int cells = 0;
		for (Node node : a.getNodes()) {
			float[] first = ((ProbabilisticNode) node).getProbabilityFunction().getValues();
			float[] second = ((ProbabilisticNode) b.getNode(node.getName())).getProbabilityFunction().getValues();
			for (int i = 0; i < first.length; i++) {
				sum += Math.abs(first[i] - second[i]);
			}
			cells += first.length;
		}
		return sum / cells;
	}
}
