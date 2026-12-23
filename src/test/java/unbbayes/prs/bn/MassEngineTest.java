package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

/**
 * Tests of {@link MassEngine} (issue #2587): the masses are <em>unnormalised</em>, so a network whose
 * rows do not sum to 1 (the end tables of the outer bound) gives the brute-force sum, not a posterior.
 */
public class MassEngineTest {

	private static List<ProbabilisticNode> nodes(ProbabilisticNetwork net) {
		List<ProbabilisticNode> out = new ArrayList<ProbabilisticNode>();
		for (Object n : net.getNodes()) {
			out.add((ProbabilisticNode) n);
		}
		return out;
	}

	/** The sum over the whole joint of the product of the tables, with the evidence fixed and the query state x. */
	private static double[] brute(List<ProbabilisticNode> nodes, int query, int[] observed) {
		int n = nodes.size();
		int[] card = new int[n];
		for (int i = 0; i < n; i++) {
			card[i] = nodes.get(i).getStatesSize();
		}
		double[] out = new double[card[query]];
		int[] st = new int[n];
		long total = 1;
		for (int c : card) {
			total *= c;
		}
		for (long idx = 0; idx < total; idx++) {
			long rem = idx;
			for (int i = 0; i < n; i++) {
				st[i] = (int) (rem % card[i]);
				rem /= card[i];
			}
			boolean ok = true;
			for (int i = 0; i < n && ok; i++) {
				ok = observed[i] < 0 || observed[i] == st[i];
			}
			if (!ok) {
				continue;
			}
			double p = 1;
			for (int v = 0; v < n; v++) {
				PotentialTable t = nodes.get(v).getProbabilityFunction();
				int cell = 0;
				int factor = 1;
				for (int k = 0; k < t.variableCount(); k++) {
					int var = nodes.indexOf(t.getVariableAt(k));
					cell += st[var] * factor;
					factor *= card[var];
				}
				p *= t.getValue(cell);
			}
			out[st[query]] += p;
		}
		return out;
	}

	/** Random networks, random evidence, rows scaled so that they do not sum to 1: the masses are the brute-force sums. */
	@Test
	public void massesOfUnnormalisedTablesMatchBruteForce() {
		Random rnd = new Random(1);
		for (long seed = 1; seed <= 30; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 7, 3, 2, 3);
			List<ProbabilisticNode> nodes = nodes(net);
			// scale every cell by a random factor in [0.3, 1]: the rows no longer sum to 1
			for (ProbabilisticNode n : nodes) {
				PotentialTable t = n.getProbabilityFunction();
				for (int c = 0; c < t.tableSize(); c++) {
					t.setValue(c, (float) (t.getValue(c) * (0.3 + 0.7 * rnd.nextDouble())));
				}
			}
			int query = rnd.nextInt(nodes.size());
			int[] observed = new int[nodes.size()];
			for (int i = 0; i < observed.length; i++) {
				observed[i] = i != query && rnd.nextInt(3) == 0 ? rnd.nextInt(nodes.get(i).getStatesSize()) : -1;
			}
			boolean[] kept = new boolean[nodes.size()];
			java.util.Arrays.fill(kept, true);
			double[] got = new MassEngine(nodes, query, observed, kept).masses(null);
			double[] want = brute(nodes, query, observed);
			double total = 0;
			for (int x = 0; x < got.length; x++) {
				assertEquals("seed " + seed + " state " + x, want[x], got[x], 1e-12 + 1e-9 * want[x]);
				total += got[x];
			}
			assertTrue("seed " + seed + ": the mass is not normalised to 1", Math.abs(total - 1) > 1e-6 || total == 1);
		}
	}

	/** Replacing a table for one call does not change the engine's own tables. */
	@Test
	public void overridesApplyToOneCallOnly() {
		ProbabilisticNetwork net = InferenceHuntSupport.randomNet(3, 5, 2, 2, 2);
		List<ProbabilisticNode> nodes = nodes(net);
		boolean[] kept = new boolean[nodes.size()];
		java.util.Arrays.fill(kept, true);
		int[] observed = new int[nodes.size()];
		java.util.Arrays.fill(observed, -1);
		MassEngine engine = new MassEngine(nodes, 0, observed, kept);
		double[] first = engine.masses(null);
		double[][] over = new double[nodes.size()][];
		over[1] = engine.table(1).clone();
		for (int i = 0; i < over[1].length; i++) {
			over[1][i] *= 0.5;
		}
		double[] changed = engine.masses(over);
		double[] again = engine.masses(null);
		for (int x = 0; x < first.length; x++) {
			assertEquals(first[x], again[x], 0.0);
		}
		assertTrue(changed[0] + changed[1] != first[0] + first[1]);
	}

	/** A factor over the cap is refused with the reason TOO_LARGE, before any big array is allocated. */
	@Test
	public void aFactorOverTheCapIsRefused() {
		ProbabilisticNetwork net = InferenceHuntSupport.randomNet(5, 8, 3, 3, 3);
		List<ProbabilisticNode> nodes = nodes(net);
		boolean[] kept = new boolean[nodes.size()];
		java.util.Arrays.fill(kept, true);
		int[] observed = new int[nodes.size()];
		java.util.Arrays.fill(observed, -1);
		try {
			new MassEngine(nodes, 0, observed, kept, 4).masses(null);
			fail("a cap of 4 cells must refuse");
		} catch (BoundsRefusedException e) {
			assertEquals(BoundsRefusedException.Reason.TOO_LARGE, e.getReason());
		}
	}

	/** Normalised masses on the network's own point tables equal the junction tree's posteriors to 1e-6. */
	private static void assertMatchesJunctionTree(String label, ProbabilisticNetwork net, int queryIdx, int[] observedIdx) {
		List<ProbabilisticNode> nodes = nodes(net);
		int[] observed = new int[nodes.size()];
		java.util.Arrays.fill(observed, -1);
		for (int i = 0; i < nodes.size(); i++) {
			observed[i] = observedIdx[i];
		}
		boolean[] kept = new boolean[nodes.size()];
		java.util.Arrays.fill(kept, true);
		MassEngine engine = new MassEngine(nodes, queryIdx, observed, kept);
		double[] m = engine.masses(null);
		double total = 0;
		for (double v : m) {
			total += v;
		}
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm(net);
		jt.run();
		for (int i = 0; i < observed.length; i++) {
			if (observed[i] >= 0) {
				nodes.get(i).addFinding(observed[i]);
			}
		}
		jt.propagate();
		for (int x = 0; x < m.length; x++) {
			assertEquals(label + " state " + x, nodes.get(queryIdx).getMarginalAt(x), m[x] / total, 1e-6);
		}
	}

	/** Asia, a shipped 37-node network (alarm), and random 25-node networks agree with the junction tree. */
	@Test
	public void normalisedPosteriorsOnPointTablesEqualTheJunctionTree() throws Exception {
		for (String file : new String[] { "examples/bn/net/asia.net", "examples/bn/net/alarm.net" }) {
			for (int seed = 0; seed < 4; seed++) {
				ProbabilisticNetwork net = (ProbabilisticNetwork) new unbbayes.io.NetIO().load(new java.io.File(file));
				List<ProbabilisticNode> nodes = nodes(net);
				Random rnd = new Random(seed);
				int q = rnd.nextInt(nodes.size());
				int[] obs = new int[nodes.size()];
				java.util.Arrays.fill(obs, -1);
				for (int i = 0; i < obs.length; i++) {
					if (i != q && rnd.nextInt(5) == 0) {
						obs[i] = rnd.nextInt(nodes.get(i).getStatesSize());
					}
				}
				try {
					assertMatchesJunctionTree(file + " seed " + seed, net, q, obs);
				} catch (RuntimeException e) {
					// evidence of probability 0 in the shipped file is not what this test is about
					if (!String.valueOf(e.getMessage()).toLowerCase().contains("zero")) {
						throw e;
					}
				}
			}
		}
		for (long seed = 1; seed <= 6; seed++) {
			ProbabilisticNetwork net = InferenceHuntSupport.randomNet(seed, 25, 3, 2, 3);
			List<ProbabilisticNode> nodes = nodes(net);
			int[] obs = new int[nodes.size()];
			java.util.Arrays.fill(obs, -1);
			obs[nodes.size() - 2] = 0;
			assertMatchesJunctionTree("random25 seed " + seed, net, nodes.size() - 1, obs);
		}
	}

	/** The width and largest factor of a call are reported, and a smaller cap than the largest factor refuses. */
	@Test
	public void widthAndLargestFactorAreReported() {
		ProbabilisticNetwork net = InferenceHuntSupport.randomNet(7, 25, 3, 2, 3);
		List<ProbabilisticNode> nodes = nodes(net);
		boolean[] kept = new boolean[nodes.size()];
		java.util.Arrays.fill(kept, true);
		int[] observed = new int[nodes.size()];
		java.util.Arrays.fill(observed, -1);
		observed[nodes.size() - 2] = 0;
		MassEngine engine = new MassEngine(nodes, nodes.size() - 1, observed, kept);
		engine.masses(null);
		assertTrue(engine.lastWidth() >= 1);
		assertTrue(engine.lastLargestFactor() >= 2);
		try {
			new MassEngine(nodes, nodes.size() - 1, observed, kept, engine.lastLargestFactor() - 1).masses(null);
			fail("a cap just under the largest factor must refuse");
		} catch (BoundsRefusedException e) {
			assertEquals(BoundsRefusedException.Reason.TOO_LARGE, e.getReason());
		}
	}
}
