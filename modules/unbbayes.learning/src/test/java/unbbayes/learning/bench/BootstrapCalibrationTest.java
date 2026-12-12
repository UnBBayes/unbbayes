package unbbayes.learning.bench;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.learning.bootstrap.ArcStrengths;
import unbbayes.learning.bootstrap.BootstrapArcStrength;

/** Tests of the bootstrap calibration tally (issue #833). */
public class BootstrapCalibrationTest {

	@Test
	public void bandsHaveClosedUpperBounds() {
		assertEquals(0, BootstrapCalibration.band(0));
		assertEquals(1, BootstrapCalibration.band(0.02));
		assertEquals(1, BootstrapCalibration.band(0.2));
		assertEquals(2, BootstrapCalibration.band(0.5));
		assertEquals(3, BootstrapCalibration.band(0.8));
		assertEquals(4, BootstrapCalibration.band(0.98));
		assertEquals(5, BootstrapCalibration.band(1));
	}

	/** A learner that always returns A -> B: A-B is "always", the other two pairs "never". */
	@Test
	public void tallyCountsPairsAndTrueConnections() {
		Dataset data = new Dataset(new String[] { "A", "B", "C" },
				new String[][] { { "0", "1" }, { "0", "1" }, { "0", "1" } }, new int[][] { { 0, 1, 0 }, { 1, 0, 1 } });
		StructureLearner fixed = new StructureLearner() {
			@Override
			public String getName() {
				return "fixed";
			}

			@Override
			public Dag learn(LearningTask task) {
				return new Dag(task.getData().getNames()).addArc(0, 1);
			}
		};
		ArcStrengths strengths = new BootstrapArcStrength(fixed, data).setReplicates(3).run();
		Dag truth = new Dag(data.getNames()).addArc(1, 0).addArc(1, 2);
		long[] pairs = new long[6];
		long[] connected = new long[6];
		BootstrapCalibration.tally(strengths, truth, pairs, connected);
		assertArrayEquals(new long[] { 2, 0, 0, 0, 0, 1 }, pairs);
		assertArrayEquals(new long[] { 1, 0, 0, 0, 0, 1 }, connected);
	}
}
