package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Tree search of TAN ({@link CL}): a maximum spanning tree over the attributes (LEARN-02, issue
 * #360), in which every attribute except the root gets a parent (LEARN-03, issue #361).
 */
public class CLTest {

	/** Variables named V0..V(n-1), column i of the data = variable i. */
	private static List<Node> variables(int n, int states) {
		List<Node> list = new ArrayList<Node>();
		for (int i = 0; i < n; i++) {
			LearningNode node = new LearningNode("V" + i, i);
			for (int s = 0; s < states; s++) {
				node.appendState("s" + s);
			}
			list.add(node);
		}
		return list;
	}

	/**
	 * Samples cases from a TAN: the class (variable 0) is uniform; attribute i copies the state of
	 * its tree parent {@code treeParent[i]} (or of the class when -1) with probability
	 * {@code strength}, else takes a uniform state.
	 */
	private static int[][] sample(int[] treeParent, int states, double strength, int cases, long seed) {
		Random random = new Random(seed);
		int[][] data = new int[cases][treeParent.length];
		for (int c = 0; c < cases; c++) {
			data[c][0] = random.nextInt(states);
			for (int i = 1; i < treeParent.length; i++) { // parents come before children
				int source = treeParent[i] < 0 ? 0 : treeParent[i];
				data[c][i] = random.nextDouble() < strength ? data[c][source] : random.nextInt(states);
			}
		}
		return data;
	}

	private static CL run(List<Node> vars, int[][] data) {
		CL cl = new CL();
		cl.preparar(vars, 0, data.length, null, false, data);
		return cl;
	}

	/** Undirected arcs between attributes, as "i-j" with i < j. */
	private static Set<String> arcs(List<Node> vars) {
		Set<String> arcs = new HashSet<String>();
		for (int i = 0; i < vars.size(); i++) {
			for (Node parent : vars.get(i).getParents()) {
				int j = vars.indexOf(parent);
				arcs.add(Math.min(i, j) + "-" + Math.max(i, j));
			}
		}
		return arcs;
	}

	/** Checks the shape: the root has no parent, every other attribute one, no cycle, class untouched. */
	private static void assertTree(CL cl, List<Node> vars) {
		for (int i = 0; i < vars.size(); i++) {
			Node node = vars.get(i);
			if (i == cl.classe) {
				assertTrue("class has no tree arc", node.getParents().isEmpty() && node.getChildren().isEmpty());
			} else if (i == cl.raiz) {
				assertTrue("root " + node + " has parents " + node.getParents(), node.getParents().isEmpty());
			} else {
				assertEquals("parents of " + node, 1, node.getParents().size());
				// follow the parents up to the root: no cycle, never the class
				Set<Node> seen = new HashSet<Node>();
				Node current = node;
				while (!current.getParents().isEmpty()) {
					assertTrue("cycle through " + current, seen.add(current));
					current = current.getParents().get(0);
				}
				assertEquals("path from " + node + " ends at the root", vars.get(cl.raiz), current);
			}
		}
	}

	/** Weight of the best tree rooted at {@code cl.raiz}, by trying every parent assignment. */
	private static double bruteForceBest(CL cl) {
		int n = cl.nvar;
		List<Integer> attributes = new ArrayList<Integer>();
		for (int i = 0; i < n; i++) {
			if (i != cl.classe && i != cl.raiz) {
				attributes.add(i);
			}
		}
		int[] choice = new int[attributes.size()]; // index into candidates of each attribute's parent
		List<Integer> candidates = new ArrayList<Integer>(attributes);
		candidates.add(cl.raiz);
		double best = Double.NEGATIVE_INFINITY;
		while (true) {
			int[] parent = new int[n];
			boolean valid = true;
			double weight = 0;
			for (int a = 0; a < attributes.size(); a++) {
				int p = candidates.get(choice[a]);
				if (p == attributes.get(a)) {
					valid = false;
					break;
				}
				parent[attributes.get(a)] = p;
				weight += cl.matrizinfo[p][attributes.get(a)];
			}
			for (int a = 0; valid && a < attributes.size(); a++) { // every path must reach the root
				int current = attributes.get(a);
				for (int steps = 0; current != cl.raiz && valid; steps++) {
					current = parent[current];
					valid = steps < n;
				}
			}
			if (valid && weight > best) {
				best = weight;
			}
			int a = 0;
			while (a < choice.length && ++choice[a] == candidates.size()) {
				choice[a++] = 0;
			}
			if (a == choice.length) {
				return best;
			}
		}
	}

	@Test
	public void testRecoversTheTreeTheDataCameFrom() {
		// class V0; attributes V1..V6; tree V1 -> V2 -> V3, V1 -> V4 -> V5, V2 -> V6
		int[] treeParent = { -1, -1, 1, 2, 1, 4, 2 };
		List<Node> vars = variables(treeParent.length, 3);
		CL cl = run(vars, sample(treeParent, 3, 0.8, 3000, 42));

		assertTree(cl, vars);
		Set<String> expected = new HashSet<String>();
		for (int i = 2; i < treeParent.length; i++) {
			expected.add(Math.min(i, treeParent[i]) + "-" + Math.max(i, treeParent[i]));
		}
		assertEquals(expected, arcs(vars));
	}

	@Test
	public void testTreeWeightIsTheBruteForceMaximum() {
		Random seeds = new Random(7);
		for (int n = 3; n <= 7; n++) {
			for (int round = 0; round < 5; round++) {
				// random tree over the attributes, random strength
				int[] treeParent = new int[n];
				treeParent[0] = -1;
				treeParent[1] = -1;
				for (int i = 2; i < n; i++) {
					treeParent[i] = 1 + seeds.nextInt(i - 1);
				}
				List<Node> vars = variables(n, 2 + seeds.nextInt(2));
				int states = ((LearningNode) vars.get(0)).getEstadoTamanho();
				long seed = seeds.nextLong();
				CL cl = run(vars, sample(treeParent, states, 0.3 + 0.5 * seeds.nextDouble(), 500, seed));

				assertTree(cl, vars);
				double tree = 0;
				for (int i = 0; i < n; i++) {
					for (Node parent : vars.get(i).getParents()) {
						tree += cl.matrizinfo[vars.indexOf(parent)][i];
					}
				}
				assertEquals("n=" + n + " seed=" + seed, bruteForceBest(cl), tree, 1e-9);
				assertEquals("melhorinfo, n=" + n + " seed=" + seed, tree, cl.melhorinfo, 1e-9);
			}
		}
	}

	@Test(timeout = 20000)
	public void testManyAttributesFinishQuickly() {
		// 25 attributes: the old enumeration would visit about 23^22 trees
		int n = 26;
		int[] treeParent = new int[n];
		treeParent[0] = -1;
		treeParent[1] = -1;
		for (int i = 2; i < n; i++) {
			treeParent[i] = i - 1;
		}
		List<Node> vars = variables(n, 2);
		CL cl = run(vars, sample(treeParent, 2, 0.9, 2000, 3));
		assertTree(cl, vars);
		assertEquals(n - 2, arcs(vars).size()); // one arc per attribute except the root
	}

	@Test(timeout = 20000)
	public void testClassAndOneAttribute() {
		// the old enumeration never ended with a single attribute
		List<Node> vars = variables(2, 2);
		CL cl = run(vars, sample(new int[] { -1, -1 }, 2, 0.5, 100, 1));
		assertEquals(1, cl.raiz);
		assertTrue(arcs(vars).isEmpty());
	}
}
