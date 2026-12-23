package unbbayes.learning.bench;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.learning.constraint.ContingencyTest;
import unbbayes.learning.constraint.PCStable;
import unbbayes.prs.bn.ProbabilisticNetwork;

public class PCStableBoundTest {

	private static PCStable pc() {
		ContingencyTest test = new ContingencyTest(new int[][] { { 0, 0 } }, new int[] { 2, 2 }, null,
				ContingencyTest.Statistic.G_SQUARED);
		return new PCStable(test, java.util.Arrays.asList("x", "y"));
	}

	@Test
	public void variantsSetTheBound() {
		assertEquals(-1, PCStableBound.configure(pc(), "none").getMaxConditioningSize());
		assertEquals(3, PCStableBound.configure(pc(), "max3").getMaxConditioningSize());
		assertEquals(5, PCStableBound.configure(pc(), "rows5").getMinRowsPerDegreeOfFreedom(), 0);
	}

	@Test(expected = IllegalArgumentException.class)
	public void anUnknownVariantIsRejected() {
		PCStableBound.configure(pc(), "depth3");
	}

	/** The harness reproduces the sachs row of learning-benchmark.md's table (#884). */
	@Test
	public void reproducesSachsAt1000Rows() throws Exception {
		File file = new File("../../examples/gallery/bnlearn/sachs.net");
		assertTrue("missing " + file.getAbsolutePath(), file.isFile());
		DiscreteBayesNet bn = DiscreteBayesNet.fromNetwork((ProbabilisticNetwork) new NetIO().load(file));
		long tests = 0;
		double recall = 0;
		for (long seed = 1; seed <= 3; seed++) {
			PCStableBound.Run run = PCStableBound.run(
					bn.sample(PCStableBound.SAMPLE_ROWS, new Random(seed)).head(1000), bn.getDag(), "none");
			tests += run.tests;
			recall += run.recall();
			assertEquals(1.0, run.precision(), 0);
		}
		assertEquals(837, Math.round(tests / 3.0));
		assertEquals(0.94, recall / 3, 0.005);
	}
}
