package unbbayes.learning.constraint;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.junit.Test;

import unbbayes.learning.constraint.ContingencyTest.Statistic;

/**
 * PC-stable never returns a directed cycle (#1444). With perfect independence tests the
 * v-structures and Meek's rules give a CPDAG, which is acyclic; with the errors of finite data
 * they could close a cycle (10 of 45 runs of the learning benchmark of #1080). These tests build
 * such inputs by hand, and use one Alarm sample that produced a cycle before the fix.
 */
public class PCStableAcyclicTest {

	// ------------------------------------------------------------------ Pdag path queries

	@Test
	public void directedPathFollowsArcsOnly() {
		Pdag g = new Pdag(Arrays.asList("A", "B", "C", "D"));
		g.addDirected("A", "B");
		g.addDirected("B", "C");
		g.addUndirected("C", "D");
		assertTrue(g.hasDirectedPath(0, 2));
		assertFalse("arcs point the other way", g.hasDirectedPath(2, 0));
		assertFalse("undirected edges are not followed", g.hasDirectedPath(0, 3));
		assertFalse(g.hasDirectedCycle());
		g.addDirected("C", "A");
		assertTrue(g.hasDirectedCycle());
	}

	// ------------------------------------------------------------------ Meek's rules

	/**
	 * P -&gt; A - B with P and B not adjacent: R1 wants A -&gt; B. But B -&gt; D -&gt; P is already
	 * there, so A -&gt; B would close the cycle A -&gt; B -&gt; D -&gt; P -&gt; A. Before #1444, R1
	 * oriented it anyway.
	 */
	@Test
	public void meekRulesDoNotCloseACycle() {
		Pdag g = new Pdag(Arrays.asList("A", "B", "D", "P"));
		g.addDirected("P", "A");
		g.addUndirected("A", "B");
		g.addDirected("B", "D");
		g.addDirected("D", "P");
		PCStable.applyMeekRules(g);
		assertTrue("A - B must stay undirected: " + g, g.isUndirected("A", "B"));
		assertFalse(g.hasDirectedCycle());
	}

	/** The guard changes nothing when no cycle is at stake: R1 still orients the chain. */
	@Test
	public void meekRulesStillOrientWhenNoCycleIsAtStake() {
		Pdag g = new Pdag(Arrays.asList("A", "B", "P"));
		g.addDirected("P", "A");
		g.addUndirected("A", "B");
		PCStable.applyMeekRules(g);
		assertTrue(g.isDirected("A", "B"));
	}

	// ------------------------------------------------------------------ v-structures

	/**
	 * A faulty test whose separating sets make three v-structures, X -&gt; B &lt;- A,
	 * Y -&gt; C &lt;- B and Z -&gt; A &lt;- C, whose arcs A -&gt; B -&gt; C -&gt; A form a cycle. No
	 * edge is pointed both ways, so before #1444 nothing stopped it. Now arcs are placed in name
	 * order of their pair (A,B), (A,C), (B,C): A -&gt; B and C -&gt; A go in, B -&gt; C would close
	 * the cycle and is reported instead. Meek's R1 then orients that edge from Y -&gt; C as
	 * C -&gt; B (no cycle), and refuses B -&gt; C from X -&gt; B (that would close it).
	 */
	@Test
	public void vStructuresThatCloseACycleLeaveOneArcOut() {
		List<String> names = Arrays.asList("A", "B", "C", "X", "Y", "Z");
		ScriptedTest test = new ScriptedTest(names);
		// skeleton: the triangle A - B - C, plus X - B, Y - C, Z - A
		test.separate("A", "X"); // v-structure at B
		test.separate("B", "Y"); // v-structure at C
		test.separate("C", "Z"); // v-structure at A
		// the other non-adjacent pairs are separated through their common neighbour, so that
		// they make no v-structure
		test.separate("X", "C", "B");
		test.separate("Y", "A", "C");
		test.separate("Z", "B", "A");
		test.separate("X", "Y");
		test.separate("X", "Z");
		test.separate("Y", "Z");

		PCStable pc = new PCStable(test, names).setAlpha(0.05);
		Pdag g = pc.learn();

		assertFalse("cyclic: " + g, g.hasDirectedCycle());
		assertEquals(Arrays.asList("A -> B", "C -> A", "C -> B", "X -> B", "Y -> C", "Z -> A"),
				g.getEdges());
		assertEquals(Arrays.asList("B -> C (would close a directed cycle)"), pc.getConflicts());
	}

	// ------------------------------------------------------------------ data

	/**
	 * 1,000 rows of Alarm sampled with seed 4: before #1444 PC-stable (G-squared, alpha 0.01)
	 * returned a CPDAG whose arcs formed a directed cycle. Both the CPDAG and its DAG extension
	 * must now be acyclic.
	 */
	@Test
	public void alarmSampleThatUsedToCycleIsAcyclic() throws Exception {
		SampledNetwork alarm = SampledNetwork.load("alarm.net");
		int[][] data = alarm.sample(1000, 4L);
		PCStable pc = new PCStable(new ContingencyTest(data, alarm.arities, null, Statistic.G_SQUARED),
				alarm.names).setAlpha(0.01);
		Pdag cpdag = pc.learn();
		assertFalse("cyclic CPDAG: " + cpdag, cpdag.hasDirectedCycle());
		assertFalse(cpdag.toDag().getDag().hasDirectedCycle());
		assertFalse("the conflicts are still reported", pc.getConflicts().isEmpty());
	}

	/**
	 * An independence test that answers from a script: x and y are independent exactly when the
	 * conditioning set equals the separating set given for the pair; every other pair is always
	 * dependent. It stands for a data test that made errors.
	 */
	private static final class ScriptedTest implements ConditionalIndependenceTest {
		private final List<String> names;
		private final Map<String, TreeSet<Integer>> sepsets = new HashMap<String, TreeSet<Integer>>();
		private long count;

		ScriptedTest(List<String> names) {
			this.names = names;
		}

		void separate(String a, String b, String... given) {
			TreeSet<Integer> set = new TreeSet<Integer>();
			for (String g : given) {
				set.add(names.indexOf(g));
			}
			sepsets.put(key(names.indexOf(a), names.indexOf(b)), set);
		}

		private static String key(int x, int y) {
			return Math.min(x, y) + "," + Math.max(x, y);
		}

		@Override
		public IndependenceTestResult test(int x, int y, int[] z) {
			count++;
			TreeSet<Integer> wanted = sepsets.get(key(x, y));
			TreeSet<Integer> given = new TreeSet<Integer>();
			for (int v : z) {
				given.add(v);
			}
			boolean independent = wanted != null && wanted.equals(given);
			return new IndependenceTestResult(0, 1, independent ? 1 : 0, 0, true);
		}

		@Override
		public int getVariableCount() {
			return names.size();
		}

		@Override
		public long getTestCount() {
			return count;
		}
	}
}
