package unbbayes.learning.mebn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.SSBNTableBudget;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;

/**
 * #3684: how large and how slow the most common value (MODE) of several related rows is as a parent, before anything offers it. A node Y reads the mode of
 * n rows with r states each, whose values aren't known, in three ways:
 * <ol>
 * <li><b>table:</b> a script in LPD 2 that compares the counts, as the export could write it today. UnBBayes fills one table over all rows.</li>
 * <li><b>counts:</b> a chain that reads one row after the other and remembers all the counts. UnBBayes has no such chain for LPD 2 yet, so it is built here.</li>
 * <li><b>smallest:</b> the same chain, where two states are one when no later row can tell them apart. No chain that remembers a definite state is smaller.</li>
 * </ol>
 * The tie rule is the learner's: the first state wins. The tests check that all three give the right answer. {@link #measure} runs only with
 * {@code -Dmode.size.out=FILE.md}.
 */
public class ModeSizeTest {

	private static final int[] ROWS = { 5, 20, 50 }, STATES = { 2, 3, 5 };
	private static final int TIMES = 3;

	// ---- the chains

	/** The states after each number of rows, and where each value of the next row leads. */
	private static final class Chain {
		final int r;
		/** how many states there are after i rows; the last ones are the modes */
		final int[] sizes;
		/** {@code next[i][s * r + v]}: the state after i + 1 rows, from state s after i rows and the value v */
		final int[][] next;

		Chain(int n, int r, boolean smallest) {
			this.r = r;
			sizes = new int[n + 1];
			next = new int[n][];
			Map<Long, Integer> after = new HashMap<Long, Integer>(); // the state of each vector of counts, one row further
			for (int[] counts : vectors(n, r)) {
				after.put(code(counts), mode(counts));
			}
			sizes[n] = r;
			for (int i = n - 1; i >= 0; i--) {
				Map<Long, Integer> here = new HashMap<Long, Integer>();
				Map<List<Integer>, Integer> known = new HashMap<List<Integer>, Integer>();
				List<Integer> steps = new ArrayList<Integer>();
				for (int[] counts : vectors(i, r)) {
					List<Integer> to = new ArrayList<Integer>(r);
					for (int v = 0; v < r; v++) {
						counts[v]++;
						to.add(after.get(code(counts)));
						counts[v]--;
					}
					Integer state = smallest ? known.get(to) : null;
					if (state == null) {
						state = steps.size() / r;
						known.put(to, state);
						steps.addAll(to);
					}
					here.put(code(counts), state);
				}
				sizes[i] = steps.size() / r;
				next[i] = new int[steps.size()];
				for (int k = 0; k < next[i].length; k++) {
					next[i][k] = steps.get(k);
				}
				after = here;
			}
		}

		/** @return the cells of its largest table: a state before, a row's value and a state after. The first row is its own state */
		long largestTable() {
			long largest = 0;
			for (int i = 1; i < next.length; i++) {
				largest = Math.max(largest, (long) (i == 1 ? r : sizes[i]) * r * sizes[i + 1]);
			}
			return largest;
		}

		/** @return the cells of all its tables, without the rows' own and Y's */
		long allTables() {
			long all = 0;
			for (int i = 1; i < next.length; i++) {
				all += (long) (i == 1 ? r : sizes[i]) * r * sizes[i + 1];
			}
			return all;
		}

		/** @return a network with the rows, the chain and Y */
		ProbabilisticNetwork network() {
			ProbabilisticNetwork net = new ProbabilisticNetwork("mode");
			int n = next.length;
			ProbabilisticNode[] rows = new ProbabilisticNode[n];
			for (int i = 0; i < n; i++) {
				rows[i] = node(net, "Row" + i, r);
				PotentialTable t = rows[i].getProbabilityFunction();
				for (int v = 0; v < r; v++) {
					t.setValue(v, (float) prior(v, r));
				}
			}
			ProbabilisticNode last = rows[0];
			for (int i = 1; i < n; i++) {
				ProbabilisticNode node = node(net, "Chain" + i, sizes[i + 1]);
				edge(net, last, node);
				edge(net, rows[i], node);
				PotentialTable t = node.getProbabilityFunction();
				int before = i == 1 ? r : sizes[i];
				for (int v = 0, k = 0; v < r; v++) {
					for (int s = 0; s < before; s++, k += sizes[i + 1]) {
						for (int to = 0; to < sizes[i + 1]; to++) {
							t.setValue(k + to, 0f);
						}
						t.setValue(k + next[i][(i == 1 ? next[0][s] : s) * r + v], 1f);
					}
				}
				last = node;
			}
			ProbabilisticNode y = node(net, "Y", 2);
			edge(net, last, y);
			for (int m = 0; m < r; m++) {
				y.getProbabilityFunction().setValue(2 * m, (float) first(m, r));
				y.getProbabilityFunction().setValue(2 * m + 1, (float) (1 - first(m, r)));
			}
			return net;
		}
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int s = 0; s < states; s++) {
			node.appendState("s" + s);
		}
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void edge(ProbabilisticNetwork net, Node from, Node to) {
		try {
			net.addEdge(new Edge(from, to));
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** @return how likely a row has the state: not equally, so that mixed-up states show */
	private static double prior(int state, int r) {
		return 2.0 * (state + 1) / (r * (r + 1));
	}

	/** @return every way to spread n rows over r states */
	private static List<int[]> vectors(int n, int r) {
		List<int[]> all = new ArrayList<int[]>();
		spread(n, 0, new int[r], all);
		return all;
	}

	private static void spread(int left, int state, int[] counts, List<int[]> all) {
		if (state == counts.length - 1) {
			counts[state] = left;
			all.add(counts.clone());
			return;
		}
		for (int k = 0; k <= left; k++) {
			counts[state] = k;
			spread(left - k, state + 1, counts, all);
		}
	}

	private static long code(int[] counts) {
		long code = 0;
		for (int c : counts) {
			code = Math.addExact(Math.multiplyExact(code, 128), c); // up to 100 rows are tried
		}
		return code;
	}

	/** @return the first of the most common states, as the learner's argmax */
	private static int mode(int[] counts) {
		int best = 0;
		for (int v = 1; v < counts.length; v++) {
			best = counts[v] > counts[best] ? v : best;
		}
		return best;
	}

	// ---- the script

	/** @return the probability of Y's first state when the mode is m */
	private static double first(int m, int r) {
		return (m + 1.0) / (r + 2);
	}

	/** Each state wins against those before it only with more, and against those after it also with as many. No row at all is a case of its own. */
	private static String script(int r) {
		StringBuilder s = new StringBuilder("lpd2\n");
		for (int v = 0; v < r; v++) {
			s.append("let n").append(v).append(" = count { oC : Cause(oC) = Cause_s").append(v).append(" };\n");
		}
		s.append("case {\n  count { oC } = 0 -> { Y_s0: 0.5, rest };\n");
		for (int m = 0; m < r; m++) {
			List<String> wins = new ArrayList<String>();
			for (int v = 0; v < r; v++) {
				if (v != m) {
					wins.add("n" + m + (v < m ? " > n" : " >= n") + v);
				}
			}
			s.append("  ").append(m < r - 1 ? String.join(" and ", wins) : "else").append(" -> { Y_s0: ").append(first(m, r)).append(", rest }").append(m < r - 1 ? ";\n" : "\n");
		}
		return s.append("}").toString();
	}

	private static double[] ask(int n, int r, long[] largest) throws Exception {
		TheoryExporter ex = new TheoryExporter();
		ex.anyHelpers = false; // Y reads the rows itself
		MultiEntityBayesianNetwork mebn = ex.export(new JSONObject(AnyChainTest.theory(r)), "S");
		mebn.getDomainResidentNode("Y").setTableFunction(script(r));
		List<String> states = new ArrayList<String>();
		double[] priors = new double[r];
		for (int v = 0; v < r; v++) {
			states.add("Cause_s" + v);
			priors[v] = prior(v, r);
		}
		mebn.getDomainResidentNode("Cause").setTableFunction(LpdScript.table(states, priors));
		Findings.load(mebn, AnyChainTest.findings(new int[n]), Collections.<String>emptyList()); // the rows are there, and their values aren't known
		RoundTrip.Result found = RoundTrip.queryWithEngineBudgets(mebn, RoundTrip.nativeGates(ex), "Y", "p1");
		largest[0] = found.largestCliqueCells;
		return found.marginals;
	}

	/** @return the probabilities of Y, from every way to spread the rows */
	private static double[] right(int n, int r) {
		double first = 0;
		for (int[] counts : vectors(n, r)) {
			double log = 0;
			for (int k = 2; k <= n; k++) {
				log += Math.log(k);
			}
			for (int v = 0; v < r; v++) {
				log += counts[v] * Math.log(prior(v, r));
				for (int k = 2; k <= counts[v]; k++) {
					log -= Math.log(k);
				}
			}
			first += Math.exp(log) * first(mode(counts), r);
		}
		return new double[] { first, 1 - first };
	}

	private static double[] compile(ProbabilisticNetwork net) throws Exception {
		new JunctionTreeAlgorithm(net).run();
		ProbabilisticNode y = (ProbabilisticNode) net.getNode("Y");
		return new double[] { y.getMarginalAt(0), y.getMarginalAt(1) };
	}

	// ---- the tests

	@Test
	public void allThreeWaysGiveTheRightAnswer() throws Exception {
		for (int r : STATES) {
			for (int n : new int[] { 1, 2, 3, 4 }) {
				String at = r + " states, " + n + " rows";
				double[] want = right(n, r);
				assertArrayEquals("table, " + at, want, ask(n, r, new long[1]), 1e-6);
				assertArrayEquals("counts, " + at, want, compile(new Chain(n, r, false).network()), 1e-6);
				assertArrayEquals("smallest, " + at, want, compile(new Chain(n, r, true).network()), 1e-6);
			}
		}
	}

	@Test
	public void theChainRemembersEveryCountOrOnlyWhatMatters() {
		Chain counts = new Chain(6, 3, false), smallest = new Chain(6, 3, true);
		assertArrayEquals("(i + 1)(i + 2) / 2 ways to spread i rows over 3 states, and 3 modes", new int[] { 1, 3, 6, 10, 15, 21, 3 }, counts.sizes);
		for (int i = 0; i < counts.sizes.length; i++) {
			assertTrue(smallest.sizes[i] <= counts.sizes[i]);
		}
		assertEquals("more than 64 rows", 1482624, new Chain(66, 3, true).largestTable());
		// of two states, one is ahead for good with 3 of 5 rows: the second state needs 3, the first one 3 as well
		assertArrayEquals(new int[] { 1, 2, 3, 4, 3, 2 }, new Chain(5, 2, true).sizes);
	}

	// ---- the measurement

	/** The limit on a table is the one of a Java with 2 GB or less, so that the result doesn't depend on the computer's memory. */
	@Test
	public void measure() throws Exception {
		String out = System.getProperty("mode.size.out");
		assumeTrue("measurement: set -Dmode.size.out=FILE.md", out != null);
		String before = System.getProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY);
		System.setProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY, String.valueOf(SSBNTableBudget.DEFAULT_MAX_TABLE_CELLS));
		try {
			Files.write(new File(out).toPath(), measured().getBytes(StandardCharsets.UTF_8));
		} finally {
			if (before == null) {
				System.clearProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY);
			} else {
				System.setProperty(SSBNTableBudget.MAX_TABLE_CELLS_PROPERTY, before);
			}
		}
	}

	private static String measured() throws Exception {
		long budget = SSBNTableBudget.DEFAULT_MAX_TABLE_CELLS;
		compile(new Chain(5, 3, true).network()); // Java has warmed up before the first number
		ask(5, 3, new long[1]);
		StringBuilder t = new StringBuilder("| states | rows | way | states kept | largest table (cells) | all tables (cells) | largest clique (cells) | time (ms) | difference |\n|---|---|---|---|---|---|---|---|---|\n");
		for (int r : STATES) {
			int last = mostInATable(r, budget);
			t.append(table(last, r, right(last, r))); // the largest table that UnBBayes still builds
			for (int n : ROWS) {
				double[] want = right(n, r);
				t.append(table(n, r, want));
				for (boolean smallest : new boolean[] { false, true }) {
					Chain chain = new Chain(n, r, smallest);
					long cells = chain.largestTable();
					int most = 0;
					for (int s : chain.sizes) {
						most = Math.max(most, s);
					}
					String line = "| " + r + " | " + n + " | " + (smallest ? "smallest" : "counts") + " | " + grouped(most) + " | " + grouped(cells) + " | " + grouped(chain.allTables()) + " | ";
					if (cells > budget) {
						t.append(line).append("– | over the table budget | – |\n");
						continue;
					}
					long[] ms = new long[TIMES];
					long clique = 0;
					double[] got = null;
					for (int k = 0; k < TIMES; k++) {
						clique = RoundTrip.largestClique(chain.network());
						ProbabilisticNetwork net = chain.network();
						long start = System.nanoTime();
						got = compile(net);
						ms[k] = (System.nanoTime() - start) / 1000000;
					}
					Arrays.sort(ms);
					t.append(line).append(grouped(clique)).append(" | ").append(ms[TIMES / 2]).append(" | ").append(String.format(Locale.ROOT, "%.1e", Math.abs(got[0] - want[0]))).append(" |\n");
				}
			}
		}
		for (long limit : new long[] { budget, SSBNTableBudget.heapTableCells(8L << 30) }) {
			t.append("\nThe most rows whose largest table has at most ").append(grouped(limit))
					.append(" cells (searched up to 100 rows):\n\n| states | table | counts | smallest |\n|---|---|---|---|\n");
			for (int r = 2; r <= 5; r++) {
				t.append("| ").append(r).append(" | ").append(mostInATable(r, limit)).append(" | ").append(most(r, false, limit)).append(" | ").append(most(r, true, limit)).append(" |\n");
			}
		}
		return t.toString();
	}

	private static int mostInATable(int r, long budget) {
		int rows = 0;
		for (long cells = 2L * r; cells <= budget; cells *= r) {
			rows++;
		}
		return rows;
	}

	private static String table(int n, int r, double[] want) throws Exception {
		String cells = n * Math.log(r) < 40 ? grouped(2 * Math.round(Math.pow(r, n))) : String.format(Locale.ROOT, "%.1e", 2 * Math.pow(r, n));
		String line = "| " + r + " | " + n + " | table | – | " + cells + " | " + cells + " | ";
		long[] ms = new long[TIMES], largest = new long[1];
		double[] got = null;
		for (int k = 0; k < TIMES; k++) {
			long start = System.nanoTime();
			try {
				got = ask(n, r, largest);
			} catch (Exception e) {
				Throwable why = e;
				while (why != null && !(why instanceof SSBNTableTooLargeException)) {
					why = why.getCause();
				}
				if (why == null) {
					throw e;
				}
				return line + "– | refused by UnBBayes: over the table budget | – |\n";
			}
			ms[k] = (System.nanoTime() - start) / 1000000;
		}
		Arrays.sort(ms);
		return line + grouped(largest[0]) + " | " + ms[TIMES / 2] + " | " + String.format(Locale.ROOT, "%.1e", Math.abs(got[0] - want[0])) + " |\n";
	}

	/** @return the most rows whose chain fits the budget; more rows never need less */
	private static String most(int r, boolean smallest, long budget) {
		for (int n = 2; n <= 100; n++) {
			if (new Chain(n, r, smallest).largestTable() > budget) {
				return String.valueOf(n - 1);
			}
		}
		return "100 or more";
	}

	private static String grouped(long cells) {
		return String.format(Locale.ROOT, "%,d", cells);
	}
}
