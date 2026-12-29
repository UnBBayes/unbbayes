package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Random;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;

/**
 * Junction Tree compiles with the core's tree also after this module's algorithm compiled the same network (issue #4434).
 * Its numbers are compared with all combinations of states.
 */
public class TreeOfTheNextAlgorithmTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** Four nodes with two states, in a diamond: N0 to N1 and N2, both to N3. */
	private static class Sample {
		final ProbabilisticNetwork net = new ProbabilisticNetwork("n");
		final int[][] parents = { {}, { 0 }, { 0 }, { 1, 2 } };
		final float[][] tables = new float[4][];

		Sample(int seed) throws Exception {
			Random random = new Random(seed);
			for (int n = 0; n < parents.length; n++) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName("N" + n);
				node.appendState("s0");
				node.appendState("s1");
				node.getProbabilityFunction().addVariable(node);
				net.addNode(node);
				for (int p : parents[n]) {
					net.addEdge(new Edge(net.getNodes().get(p), node));
				}
				tables[n] = new float[2 << parents[n].length];
				for (int c = 0; c < tables[n].length; c += 2) {
					tables[n][c] = .05f + .9f * random.nextFloat();
					tables[n][c + 1] = 1 - tables[n][c];
					node.getProbabilityFunction().setValue(c, tables[n][c]);
					node.getProbabilityFunction().setValue(c + 1, tables[n][c + 1]);
				}
			}
		}

		/** The probability of N0 = s0, given N3 = s1, from all combinations. */
		double expected() {
			double with = 0, all = 0;
			for (int c = 0; c < 1 << parents.length; c++) {
				double p = 1;
				for (int n = 0; n < parents.length; n++) {
					int cell = c >> n & 1, step = 2;
					for (int parent : parents[n]) {
						cell += step * (c >> parent & 1);
						step *= 2;
					}
					p *= tables[n][cell];
				}
				if ((c >> 3 & 1) == 1) {
					all += p;
					with += (c & 1) == 0 ? p : 0;
				}
			}
			return with / all;
		}
	}

	private static void check(String where, ProbabilisticNetwork net, double expected) throws Exception {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		assertEquals(where, JunctionTree.class, net.getJunctionTree().getClass());
		((TreeVariable) net.getNode("N3")).addFinding(1);
		algorithm.propagate();
		assertEquals(where, expected, ((TreeVariable) net.getNode("N0")).getMarginalAt(0), 1e-5);
		algorithm.reset();
	}

	@Test
	public void junctionTreeAfterTheIncrementalOne() throws Exception {
		for (int seed = 0; seed < 20; seed++) {
			Sample sample = new Sample(seed);
			IncrementalJunctionTreeAlgorithm incremental = new IncrementalJunctionTreeAlgorithm(sample.net);
			incremental.run();
			assertEquals(LoopyJunctionTree.class, sample.net.getJunctionTree().getClass());
			ProbabilisticNetwork copy = incremental.cloneProbabilisticNetwork(sample.net);
			assertEquals("the incremental one's own copy", LoopyJunctionTree.class, copy.getJunctionTree().getClass());

			check("compiled", sample.net, sample.expected());
			check("compiled again, as after edit mode", sample.net, sample.expected());
			check("a copy", copy, sample.expected());

			File file = folder.newFile("n" + seed + ".net");
			new NetIO().save(file, sample.net);
			check("saved and opened", (ProbabilisticNetwork) new NetIO().load(file), sample.expected());

			// and the other order: the incremental one still has its tree
			incremental.setNet(sample.net);
			incremental.run();
			assertEquals(LoopyJunctionTree.class, sample.net.getJunctionTree().getClass());
		}
	}
}
