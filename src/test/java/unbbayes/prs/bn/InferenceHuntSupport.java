package unbbayes.prs.bn;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import unbbayes.prs.Edge;

/**
 * Helpers for the *HuntTest classes: seeded random Bayesian networks and a brute-force
 * enumeration oracle over the full joint distribution.
 */
class InferenceHuntSupport {

	static ProbabilisticNetwork randomNet(long seed, int nodes, int maxParents, int minStates, int maxStates) {
		Random r = new Random(seed);
		ProbabilisticNetwork net = new ProbabilisticNetwork("hunt" + seed);
		List<ProbabilisticNode> list = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < nodes; i++) {
			ProbabilisticNode n = new ProbabilisticNode();
			n.setName("N" + i);
			int s = minStates + r.nextInt(maxStates - minStates + 1);
			for (int k = 0; k < s; k++) {
				n.appendState("s" + k);
			}
			PotentialTable t = n.getProbabilityFunction();
			t.addVariable(n);
			net.addNode(n);
			list.add(n);
		}
		for (int i = 1; i < nodes; i++) {
			int np = r.nextInt(maxParents + 1);
			List<Integer> cand = new ArrayList<Integer>();
			for (int j = 0; j < i; j++) cand.add(j);
			java.util.Collections.shuffle(cand, r);
			for (int p = 0; p < np && p < cand.size(); p++) {
				try {
					net.addEdge(new Edge(list.get(cand.get(p)), list.get(i)));
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}
		}
		for (ProbabilisticNode n : list) {
			PotentialTable t = n.getProbabilityFunction();
			int ns = n.getStatesSize();
			// variable 0 is the node itself, cells vary fastest in the last variable?
			// fill a random distribution per parent configuration (node state index is fastest)
			int size = t.tableSize();
			int idxNode = t.indexOfVariable(n);
			int[] coord;
			double[] vals = new double[size];
			// group by parent configuration
			java.util.Map<String, List<Integer>> groups = new java.util.LinkedHashMap<String, List<Integer>>();
			for (int c = 0; c < size; c++) {
				coord = t.getMultidimensionalCoord(c);
				StringBuilder sb = new StringBuilder();
				for (int v = 0; v < coord.length; v++) if (v != idxNode) sb.append(coord[v]).append(',');
				List<Integer> g = groups.get(sb.toString());
				if (g == null) { g = new ArrayList<Integer>(); groups.put(sb.toString(), g); }
				g.add(c);
			}
			for (List<Integer> g : groups.values()) {
				double sum = 0;
				for (int c : g) { vals[c] = 0.05 + r.nextDouble(); sum += vals[c]; }
				for (int c : g) t.setValue(c, (float) (vals[c] / sum));
			}
		}
		return net;
	}

	/** Joint distribution as a flat array; index = mixed radix of node states in net.getNodes() order. */
	static double[] joint(ProbabilisticNetwork net) {
		List<unbbayes.prs.Node> nodes = net.getNodes();
		int n = nodes.size();
		int[] card = new int[n];
		long total = 1;
		for (int i = 0; i < n; i++) { card[i] = ((ProbabilisticNode) nodes.get(i)).getStatesSize(); total *= card[i]; }
		double[] out = new double[(int) total];
		int[] st = new int[n];
		int[][] varIdx = new int[n][];
		PotentialTable[] tabs = new PotentialTable[n];
		for (int i = 0; i < n; i++) {
			tabs[i] = ((ProbabilisticNode) nodes.get(i)).getProbabilityFunction();
			varIdx[i] = new int[tabs[i].variableCount()];
			for (int v = 0; v < varIdx[i].length; v++) varIdx[i][v] = nodes.indexOf(tabs[i].getVariableAt(v));
		}
		int[][] coords = new int[n][];
		for (int i = 0; i < n; i++) coords[i] = new int[varIdx[i].length];
		for (int idx = 0; idx < total; idx++) {
			int rem = idx;
			for (int i = n - 1; i >= 0; i--) { st[i] = rem % card[i]; rem /= card[i]; }
			double p = 1;
			for (int i = 0; i < n && p > 0; i++) {
				int[] coord = coords[i];
				for (int v = 0; v < coord.length; v++) coord[v] = st[varIdx[i][v]];
				p *= tabs[i].getValue(coord);
			}
			out[idx] = p;
		}
		return out;
	}

	static int[] states(ProbabilisticNetwork net) {
		List<unbbayes.prs.Node> nodes = net.getNodes();
		int[] card = new int[nodes.size()];
		for (int i = 0; i < card.length; i++) card[i] = ((ProbabilisticNode) nodes.get(i)).getStatesSize();
		return card;
	}

	/**
	 * Posterior marginals given per-node likelihood weights (null = no evidence), by enumeration.
	 * Returns [node][state]; returns null if evidence has probability zero. weights may be hard evidence (0/1).
	 */
	static double[][] posterior(ProbabilisticNetwork net, double[] joint, double[][] weights) {
		int[] card = states(net);
		int n = card.length;
		double[][] m = new double[n][];
		for (int i = 0; i < n; i++) m[i] = new double[card[i]];
		int[] st = new int[n];
		double z = 0;
		for (int idx = 0; idx < joint.length; idx++) {
			int rem = idx;
			for (int i = n - 1; i >= 0; i--) { st[i] = rem % card[i]; rem /= card[i]; }
			double p = joint[idx];
			for (int i = 0; i < n; i++) if (weights[i] != null) p *= weights[i][st[i]];
			if (p == 0) continue;
			z += p;
			for (int i = 0; i < n; i++) m[i][st[i]] += p;
		}
		if (z == 0) return null;
		for (int i = 0; i < n; i++) for (int k = 0; k < card[i]; k++) m[i][k] /= z;
		return m;
	}

	/** P(evidence), un-normalized joint mass consistent with weights. */
	static double evidenceProb(ProbabilisticNetwork net, double[] joint, double[][] weights) {
		int[] card = states(net);
		int n = card.length;
		int[] st = new int[n];
		double z = 0;
		for (int idx = 0; idx < joint.length; idx++) {
			int rem = idx;
			for (int i = n - 1; i >= 0; i--) { st[i] = rem % card[i]; rem /= card[i]; }
			double p = joint[idx];
			for (int i = 0; i < n; i++) if (weights[i] != null) p *= weights[i][st[i]];
			z += p;
		}
		return z;
	}
}
