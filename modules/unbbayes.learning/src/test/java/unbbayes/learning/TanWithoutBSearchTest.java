package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * TAN no longer runs a B search before the Chow-Liu tree (#366). The tree step clears every parent
 * and child, so running B first (as {@link AlgorithmController} did) must not change the network.
 */
public class TanWithoutBSearchTest {

	private static final int VARIABLES = 6;
	private static final int ROWS = 3000;
	private static final int CLASS_INDEX = 0;

	private static final String[] TAN = {
			AlgorithmController.PARADIGMS.TreeAugmented.name(),
			AlgorithmController.SCORING_ALGORITHMS.B.name(),
			AlgorithmController.METRICS.MDL.name(),
			"" };

	/** Data with real dependencies: class -> x1 -> x2 -> x3, class -> x4, x5 noisy copy of x1. */
	private static int[][] data(long seed) {
		Random random = new Random(seed);
		int[][] m = new int[ROWS][VARIABLES];
		for (int r = 0; r < ROWS; r++) {
			int c = random.nextInt(2);
			int x1 = random.nextDouble() < 0.8 ? c : 1 - c;
			int x2 = random.nextDouble() < 0.75 ? x1 : 1 - x1;
			int x3 = random.nextDouble() < 0.7 ? x2 : 1 - x2;
			int x4 = random.nextDouble() < 0.65 ? c : 1 - c;
			int x5 = random.nextDouble() < 0.9 ? x1 : 1 - x1;
			m[r] = new int[] { c, x1, x2, x3, x4, x5 };
		}
		return m;
	}

	private static List<Node> variables() {
		List<Node> list = new ArrayList<Node>();
		for (int i = 0; i < VARIABLES; i++) {
			LearningNode node = new LearningNode(i == CLASS_INDEX ? "C" : ("X" + i), i);
			node.setPos(i);
			node.setParticipa(true);
			node.adicionaEstado("s0");
			node.adicionaEstado("s1");
			list.add(node);
		}
		return list;
	}

	/** Node name to the sorted names of its parents. */
	private static TreeMap<String, TreeSet<String>> structure(List<Node> nodes) {
		TreeMap<String, TreeSet<String>> map = new TreeMap<String, TreeSet<String>>();
		for (Node node : nodes) {
			TreeSet<String> parents = new TreeSet<String>();
			for (Node parent : node.getParents()) {
				parents.add(parent.getName());
			}
			map.put(node.getName(), parents);
		}
		return map;
	}

	@Test
	public void bSearchBeforeTanDoesNotChangeTheNetwork() {
		for (long seed = 1; seed <= 5; seed++) {
			int[][] matrix = data(seed);

			List<Node> withoutB = variables();
			new AlgorithmController(withoutB, matrix, null, ROWS, TAN, false, CLASS_INDEX);

			// what AlgorithmController did before #366: a B search with MDL, then the tree
			List<Node> withB = variables();
			new B(withB, matrix, null, ROWS, AlgorithmController.METRICS.MDL.name(), "", false);
			new AlgorithmController(withB, matrix, null, ROWS, TAN, false, CLASS_INDEX);

			TreeMap<String, TreeSet<String>> expected = structure(withB);
			TreeMap<String, TreeSet<String>> actual = structure(withoutB);
			assertEquals("seed " + seed, expected, actual);

			// sanity: a TAN, i.e. the class has no parents and is a parent of every other variable,
			// and every other variable has at most one parent besides the class
			assertTrue(actual.get("C").isEmpty());
			for (String name : actual.keySet()) {
				if (!name.equals("C")) {
					assertTrue(name + " " + actual.get(name), actual.get(name).contains("C"));
					assertTrue(name + " " + actual.get(name), actual.get(name).size() <= 2);
				}
			}
			assertFalse(actual.get("X2").size() < 2 && actual.get("X3").size() < 2);
		}
	}
}
