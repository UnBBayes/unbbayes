package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;

/**
 * Issue #2109: the junction tree is triangulated with min-fill (ties broken by clique weight) instead of
 * min-weight. The order changes the cliques, never the posteriors.
 *
 * <p>The old rule stays available here as {@link MinWeight}, so each test compares the two on the same
 * network: equal marginals, and the clique sizes before and after.</p>
 */
public class MinFillTriangulationTest {

	/** The triangulation used before #2109: {@link JunctionTreeAlgorithm#getMinWeightNode(List)}. */
	static class MinWeight extends JunctionTreeAlgorithm {
		MinWeight(ProbabilisticNetwork net) {
			super(net);
		}

		@Override
		protected Node getEliminationNode(List<Node> nodes) {
			return getMinWeightNode(nodes);
		}
	}

	/** Networks that every way of running UnBBayes agrees on (the parity corpus) and the bundled examples. */
	private static final String[] GOLDEN = { "examples/bn/net/asia.net", "examples/bn/net/alarm.net",
			"examples/bn/net/Pathfinder.net", "examples/bn/net/ChestClinic.net", "examples/bn/net/mildew3.net",
			"examples/bn/net/Cardio7Final4.net", "testdata/parity/networks/two-components.net" };

	/** Largest clique and total cells of the compiled junction tree. */
	private static long[] cliqueCells(ProbabilisticNetwork net) {
		long largest = 0;
		long total = 0;
		for (Clique clique : net.getJunctionTree().getCliques()) {
			long cells = clique.getProbabilityFunction().tableSize();
			largest = Math.max(largest, cells);
			total += cells;
		}
		return new long[] { largest, total };
	}

	private static ProbabilisticNetwork load(String path) throws Exception {
		File root = new File(".");
		return (ProbabilisticNetwork) new NetIO().load(new File(root, path));
	}

	/** A random DAG: node i takes up to maxParents parents among the earlier nodes. */
	static ProbabilisticNetwork randomNet(long seed, int nodes, int maxParents, int maxStates) throws Exception {
		Random random = new Random(seed);
		ProbabilisticNetwork net = new ProbabilisticNetwork("random-" + seed);
		List<ProbabilisticNode> made = new ArrayList<ProbabilisticNode>();
		for (int i = 0; i < nodes; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("N" + i);
			int states = 2 + random.nextInt(maxStates - 1);
			for (int s = 0; s < states; s++) {
				node.appendState("s" + s);
			}
			PotentialTable table = node.getProbabilityFunction();
			table.addVariable(node);
			net.addNode(node);
			made.add(node);
		}
		for (int i = 1; i < nodes; i++) {
			int parents = random.nextInt(maxParents + 1);
			for (int p = 0; p < parents; p++) {
				ProbabilisticNode parent = made.get(random.nextInt(i));
				ProbabilisticNode child = made.get(i);
				if (!child.getParentNodes().contains(parent)) {
					net.addEdge(new unbbayes.prs.Edge(parent, child));
				}
			}
		}
		for (ProbabilisticNode node : made) {
			PotentialTable table = node.getProbabilityFunction();
			int states = node.getStatesSize();
			int cells = table.tableSize();
			float[] values = new float[cells];
			for (int c = 0; c < cells; c += states) {
				float sum = 0;
				for (int s = 0; s < states; s++) {
					values[c + s] = 0.1f + random.nextFloat();
					sum += values[c + s];
				}
				for (int s = 0; s < states; s++) {
					values[c + s] /= sum;
				}
			}
			for (int c = 0; c < cells; c++) {
				table.setValue(c, values[c]);
			}
		}
		return net;
	}

	/** All marginals of a compiled network, in node order then state order. */
	private static List<Float> marginals(ProbabilisticNetwork net) {
		List<Float> all = new ArrayList<Float>();
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				TreeVariable variable = (TreeVariable) node;
				for (int s = 0; s < variable.getStatesSize(); s++) {
					all.add(variable.getMarginalAt(s));
				}
			}
		}
		return all;
	}

	/** Compiles with both rules, propagates one finding, and compares every marginal. */
	private static void assertSamePosteriors(String label, ProbabilisticNetwork old, ProbabilisticNetwork now)
			throws Exception {
		JunctionTreeAlgorithm oldAlgorithm = new MinWeight(old);
		oldAlgorithm.run();
		JunctionTreeAlgorithm newAlgorithm = new JunctionTreeAlgorithm(now);
		newAlgorithm.run();
		assertSameMarginals(label + " prior", marginals(old), marginals(now));

		// one finding on the last node that is not a utility or decision node
		String name = null;
		for (Node node : old.getNodes()) {
			if (node instanceof ProbabilisticNode) {
				name = node.getName();
			}
		}
		((TreeVariable) old.getNode(name)).addFinding(0);
		oldAlgorithm.propagate();
		((TreeVariable) now.getNode(name)).addFinding(0);
		newAlgorithm.propagate();
		assertSameMarginals(label + " with " + name + "=0", marginals(old), marginals(now));
		System.out.println("MINFILL " + label + " largest/total cells: min-weight "
				+ Arrays.toString(cliqueCells(old)) + ", min-fill " + Arrays.toString(cliqueCells(now)));
	}

	/**
	 * Marginals are float (about 7 digits), so two elimination orders agree to a few units of the last
	 * place, not to 1e-9; the check is 1e-6 absolute.
	 */
	private static void assertSameMarginals(String label, List<Float> expected, List<Float> actual) {
		assertEquals(label, expected.size(), actual.size());
		for (int i = 0; i < expected.size(); i++) {
			assertEquals(label + " value " + i, expected.get(i), actual.get(i), 1e-6);
		}
	}

	/** The golden networks give the same marginals, prior and with a finding, under both rules. */
	@Test
	public void goldenNetworksKeepTheirPosteriors() throws Exception {
		for (String path : GOLDEN) {
			assertSamePosteriors(path, load(path), load(path));
		}
	}

	/** The same holds on random networks with up to 4 states and 4 parents. */
	@Test
	public void randomNetworksKeepTheirPosteriors() throws Exception {
		for (long seed = 1; seed <= 25; seed++) {
			assertSamePosteriors("random-" + seed, randomNet(seed, 30, 4, 4), randomNet(seed, 30, 4, 4));
		}
	}

	/**
	 * Fixture where the old rule is far worse: random network seed 98 (30 nodes, up to 4 parents, 2 to 4
	 * states). Min-weight gives a largest clique of 3072 cells, min-fill 512.
	 */
	@Test
	public void minFillMakesTheLargestCliqueMuchSmallerWhereMinWeightDoesNot() throws Exception {
		ProbabilisticNetwork old = randomNet(98, 30, 4, 4);
		new MinWeight(old).run();
		ProbabilisticNetwork now = randomNet(98, 30, 4, 4);
		new JunctionTreeAlgorithm(now).run();
		long[] before = cliqueCells(old);
		long[] after = cliqueCells(now);
		assertEquals(3072, before[0]);
		assertEquals(512, after[0]);
		assertTrue("total cells " + after[1] + " vs " + before[1], after[1] < before[1]);
	}
}
